import test from "node:test";
import assert from "node:assert/strict";
import crypto from "node:crypto";
import worker from "../public/_worker.js";

const ORIGIN = "https://example.test";
const JWT_SECRET = "test_jwt_secret_0123456789abcdef0123456789abcdef";
const STATIC_BEARER = "tvq_test_static_bearer_token_1234567890";

function makePbkdf2Hash(token) {
  const salt = crypto.randomBytes(16);
  const derived = crypto.pbkdf2Sync(token, salt, 100000, 32, "sha256");
  return `pbkdf2$${salt.toString("hex")}$${derived.toString("hex")}`;
}

function makeMockKv() {
  const map = new Map();
  return {
    async get(key, type) {
      if (!map.has(key)) return null;
      const val = map.get(key);
      return type === "json" ? JSON.parse(val) : val;
    },
    async put(key, value) {
      map.set(key, String(value));
    },
    async delete(key) {
      map.delete(key);
    },
    _map: map,
  };
}

function makeEnv() {
  return {
    TV_QUEST_CONFIG: makeMockKv(),
    MCP_BEARER_HASH: makePbkdf2Hash(STATIC_BEARER),
    MCP_JWT_SECRET: JWT_SECRET,
    ASSETS: {
      async fetch(req) {
        if (new URL(req.url).pathname === "/catalog.json") {
          return new Response(
            JSON.stringify([
              { id: "r01", type: "RIDDLE", category: "Classic", prompt: "What has hands?", choices: ["Clock", "Rock", "Sock", "Lock"], correctIndex: 0 },
            ]),
            { status: 200, headers: { "Content-Type": "application/json" } }
          );
        }
        return new Response("Not found", { status: 404 });
      },
    },
  };
}

function b64url(buf) {
  return Buffer.from(buf).toString("base64").replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

function makeJwt(payload, secret = JWT_SECRET) {
  const h = b64url(JSON.stringify({ alg: "HS256", typ: "JWT" }));
  const p = b64url(JSON.stringify(payload));
  const sig = crypto.createHmac("sha256", secret).update(`${h}.${p}`).digest();
  return `${h}.${p}.${b64url(sig)}`;
}

async function callMcp(env, token, body) {
  const headers = { "Content-Type": "application/json" };
  if (token) headers.Authorization = `Bearer ${token}`;
  return worker.fetch(new Request(`${ORIGIN}/mcp`, { method: "POST", headers, body: JSON.stringify(body) }), env);
}

test("unauthenticated /mcp returns 401 with resource_metadata", async () => {
  const env = makeEnv();
  const res = await callMcp(env, null, { jsonrpc: "2.0", id: 1, method: "initialize" });
  assert.equal(res.status, 401);
  assert.equal(
    res.headers.get("WWW-Authenticate"),
    `Bearer resource_metadata="${ORIGIN}/.well-known/oauth-protected-resource"`
  );
});

test("static bearer token authenticates /mcp for read and write tools", async () => {
  const env = makeEnv();

  const bad = await callMcp(env, "wrong_token", { jsonrpc: "2.0", id: 1, method: "initialize" });
  assert.equal(bad.status, 401);

  const initRes = await callMcp(env, STATIC_BEARER, { jsonrpc: "2.0", id: 1, method: "initialize" });
  assert.equal(initRes.status, 200);
  const initJson = await initRes.json();
  assert.equal(initJson.result.serverInfo.name, "tv-quest-parent-mcp");

  const listRes = await callMcp(env, STATIC_BEARER, { jsonrpc: "2.0", id: 2, method: "tools/list" });
  const listJson = await listRes.json();
  assert.ok(listJson.result.tools.some((t) => t.name === "set_override"));

  const ovRes = await callMcp(env, STATIC_BEARER, {
    jsonrpc: "2.0",
    id: 3,
    method: "tools/call",
    params: { name: "set_override", arguments: { mode: "unlock_today", date: "2026-12-21" } },
  });
  assert.equal(ovRes.status, 200);
  const ovData = JSON.parse((await ovRes.json()).result.content[0].text);
  assert.equal(ovData.override.mode, "unlock_today");
});

test("OAuth 2.1 discovery, DCR, PKCE S256, scope enforcement, and refresh rotation with reuse revocation", async () => {
  const env = makeEnv();

  // 1. Discovery
  const pr = await (await worker.fetch(new Request(`${ORIGIN}/.well-known/oauth-protected-resource`), env)).json();
  assert.equal(pr.resource, `${ORIGIN}/mcp`);
  assert.deepEqual(pr.authorization_servers, [ORIGIN]);

  const asMeta = await (await worker.fetch(new Request(`${ORIGIN}/.well-known/oauth-authorization-server`), env)).json();
  assert.equal(asMeta.issuer, ORIGIN);
  assert.deepEqual(asMeta.code_challenge_methods_supported, ["S256"]);

  // 2. Dynamic Client Registration
  const regRes = await worker.fetch(
    new Request(`${ORIGIN}/oauth/register`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        client_name: "Test Client",
        redirect_uris: ["https://client.example/cb"],
        token_endpoint_auth_method: "none",
      }),
    }),
    env
  );
  assert.equal(regRes.status, 201);
  const client = await regRes.json();
  assert.ok(client.client_id.startsWith("tvq_dcr_"));

  // 3. Reject plain / missing PKCE
  const noPkce = await worker.fetch(
    new Request(
      `${ORIGIN}/oauth/authorize?response_type=code&client_id=${client.client_id}&redirect_uri=https://client.example/cb&code_challenge=abc&code_challenge_method=plain`
    ),
    env
  );
  assert.equal(noPkce.status, 400);

  // 4. Authorize GET (read-only consent) + POST with CSRF
  const verifier = "verifier_0123456789abcdefghijklmnopqrstuvwxyz0123456789";
  const challenge = b64url(crypto.createHash("sha256").update(verifier).digest());

  const authGet = await worker.fetch(
    new Request(
      `${ORIGIN}/oauth/authorize?response_type=code&client_id=${client.client_id}&redirect_uri=https://client.example/cb&state=st1&code_challenge=${challenge}&code_challenge_method=S256&scope=tvquest:read`
    ),
    env
  );
  assert.equal(authGet.status, 200);
  const cookie = authGet.headers.get("Set-Cookie");
  const csrfMatch = cookie.match(/tvq_oauth_csrf=([^;]+)/);
  assert.ok(csrfMatch);
  const csrf = csrfMatch[1];

  const form = new URLSearchParams({
    csrf,
    client_id: client.client_id,
    redirect_uri: "https://client.example/cb",
    state: "st1",
    code_challenge: challenge,
    code_challenge_method: "S256",
    decision: "approve",
    // Notice: scope_write NOT checked -> read-only token!
  });
  const authPost = await worker.fetch(
    new Request(`${ORIGIN}/oauth/authorize`, {
      method: "POST",
      headers: {
        "Content-Type": "application/x-www-form-urlencoded",
        Cookie: `tvq_oauth_csrf=${csrf}`,
      },
      body: form.toString(),
    }),
    env
  );
  assert.equal(authPost.status, 302);
  const redirUrl = new URL(authPost.headers.get("Location"));
  const code = redirUrl.searchParams.get("code");
  assert.ok(code);
  assert.equal(redirUrl.searchParams.get("state"), "st1");

  // 5. Exchange code for token
  const tokRes = await worker.fetch(
    new Request(`${ORIGIN}/oauth/token`, {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body: new URLSearchParams({
        grant_type: "authorization_code",
        code,
        client_id: client.client_id,
        redirect_uri: "https://client.example/cb",
        code_verifier: verifier,
      }).toString(),
    }),
    env
  );
  assert.equal(tokRes.status, 200);
  const tokens = await tokRes.json();
  assert.equal(tokens.scope, "tvquest:read");

  // 6. Read tool succeeds, write tool is REJECTED (403)
  const readCall = await callMcp(env, tokens.access_token, {
    jsonrpc: "2.0",
    id: 10,
    method: "tools/call",
    params: { name: "get_config", arguments: {} },
  });
  assert.equal(readCall.status, 200);

  const writeCall = await callMcp(env, tokens.access_token, {
    jsonrpc: "2.0",
    id: 11,
    method: "tools/call",
    params: { name: "set_override", arguments: { mode: "unlock_today" } },
  });
  assert.equal(writeCall.status, 403);

  // 7. Refresh token rotation
  const ref1 = await worker.fetch(
    new Request(`${ORIGIN}/oauth/token`, {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body: new URLSearchParams({
        grant_type: "refresh_token",
        refresh_token: tokens.refresh_token,
      }).toString(),
    }),
    env
  );
  assert.equal(ref1.status, 200);
  const rotated = await ref1.json();
  assert.notEqual(rotated.refresh_token, tokens.refresh_token);

  // 8. Reusing the OLD refresh token revokes the ENTIRE family (including newly issued access token!)
  const reuse = await worker.fetch(
    new Request(`${ORIGIN}/oauth/token`, {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body: new URLSearchParams({
        grant_type: "refresh_token",
        refresh_token: tokens.refresh_token,
      }).toString(),
    }),
    env
  );
  assert.equal(reuse.status, 400);

  const afterRevoke = await callMcp(env, rotated.access_token, {
    jsonrpc: "2.0",
    id: 12,
    method: "tools/call",
    params: { name: "get_config", arguments: {} },
  });
  assert.equal(afterRevoke.status, 401);
});

test("expired and wrong-audience JWTs are rejected on /mcp", async () => {
  const env = makeEnv();
  const now = Math.floor(Date.now() / 1000);

  const expiredJwt = makeJwt({
    iss: ORIGIN,
    sub: "parent",
    aud: `${ORIGIN}/mcp`,
    scope: "tvquest:read",
    iat: now - 7200,
    exp: now - 10,
  });
  assert.equal((await callMcp(env, expiredJwt, { jsonrpc: "2.0", id: 1, method: "initialize" })).status, 401);

  const wrongAudJwt = makeJwt({
    iss: ORIGIN,
    sub: "parent",
    aud: "https://other-service.test/mcp",
    scope: "tvquest:read",
    iat: now - 10,
    exp: now + 3600,
  });
  assert.equal((await callMcp(env, wrongAudJwt, { jsonrpc: "2.0", id: 2, method: "initialize" })).status, 401);
});

test("AI Gonzo generator saves image to KV and serves it to Parent Portal and Shield TV", async () => {
  const tvToken = "tv_sync_secret_token_12345";
  const tvHash = crypto.createHash("sha256").update(tvToken).digest("hex");
  const fakeJpeg = Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10]);
  const env = {
    ...makeEnv(),
    TV_SYNC_TOKEN_HASH: tvHash,
    AI: {
      async run(model, input) {
        assert.equal(model, "@cf/black-forest-labs/flux-1-schnell");
        assert.ok(input.prompt.includes("Pizza Gonzo"));
        return { image: fakeJpeg.toString("base64") };
      },
    },
  };

  // 1. Generate cartoon Gonzo
  const genRes = await worker.fetch(
    new Request(`${ORIGIN}/api/generate-gonzo`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ name: "Pizza Gonzo", details: "holding a pepperoni slice" }),
    }),
    env
  );
  assert.equal(genRes.status, 200);
  const genData = await genRes.json();
  assert.match(genData.imageKey, /^gen_[a-z0-9]{6,32}$/);
  assert.equal(genData.previewUrl, `/api/gonzo-image/${genData.imageKey}`);

  // 2. Parent Portal preview endpoint serves the JPEG
  const previewRes = await worker.fetch(new Request(`${ORIGIN}${genData.previewUrl}`), env);
  assert.equal(previewRes.status, 200);
  assert.equal(previewRes.headers.get("Content-Type"), "image/jpeg");
  assert.deepEqual(Buffer.from(await previewRes.arrayBuffer()), fakeJpeg);

  // 3. Shield TV endpoint requires bearer token, then serves the JPEG
  const unauthTv = await worker.fetch(new Request(`${ORIGIN}/api/tv-config?image=${genData.imageKey}`), env);
  assert.equal(unauthTv.status, 401);

  const authTv = await worker.fetch(
    new Request(`${ORIGIN}/api/tv-config?image=${genData.imageKey}`, {
      headers: { Authorization: `Bearer ${tvToken}` },
    }),
    env
  );
  assert.equal(authTv.status, 200);
  assert.equal(authTv.headers.get("Content-Type"), "image/jpeg");
  assert.deepEqual(Buffer.from(await authTv.arrayBuffer()), fakeJpeg);

  // 4. Saving a custom GONZO question preserves the generated imageKey
  const saveRes = await worker.fetch(
    new Request(`${ORIGIN}/api/config`, {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        customQuestions: [
          {
            id: "cg_pizza",
            type: "GONZO",
            category: "Epic Gonzos",
            prompt: "Which Gonzo is this?",
            choices: ["Pizza Gonzo", "Gunzo", "Lazy Gonzo", "67 Gonzo"],
            correctIndex: 0,
            imageKey: genData.imageKey,
            enabled: true,
          },
        ],
      }),
    }),
    env
  );
  assert.equal(saveRes.status, 200);
  const saved = await saveRes.json();
  assert.equal(saved.customQuestions[0].imageKey, genData.imageKey);
});

test("Simon Says lengths accept harder levels and always normalize to 3 rounds", async () => {
  const env = makeEnv();
  const save = async (simonRoundLengths) => {
    const res = await callMcp(env, STATIC_BEARER, {
      jsonrpc: "2.0",
      id: 1,
      method: "tools/call",
      params: { name: "update_settings", arguments: { simonRoundLengths } },
    });
    return JSON.parse((await res.json()).result.content[0].text).config.simonRoundLengths;
  };
  assert.deepEqual(await save([8, 10, 12]), [8, 10, 12]);
  assert.deepEqual(await save([6]), [6, 7, 8]);
  assert.deepEqual(await save([1, 13]), [3, 4, 5]);
});

test("Memory Match settings save and bad board sizes fall back to 6 pairs", async () => {
  const env = makeEnv();
  const save = async (args) => {
    const res = await callMcp(env, STATIC_BEARER, {
      jsonrpc: "2.0",
      id: 1,
      method: "tools/call",
      params: { name: "update_settings", arguments: args },
    });
    return JSON.parse((await res.json()).result.content[0].text).config;
  };
  const saved = await save({ memoryMatch: false, gonzoHunt: false, matchPairs: 12 });
  assert.equal(saved.enabledTypes.gonzoHunt, false);
  assert.equal(saved.enabledTypes.memoryMatch, false);
  assert.equal(saved.matchPairs, 12);
  assert.equal((await save({ matchPairs: 5 })).matchPairs, 6);
});

test("all 10 Gonzo mini-games default ON and can be toggled individually or forced via override", async () => {
  const env = makeEnv();
  const initialRes = await worker.fetch(new Request(`${ORIGIN}/api/config`), env);
  const initial = await initialRes.json();
  assert.equal(initial.enabledTypes.gonzoBattle, true);
  assert.equal(initial.enabledTypes.gonzoImpostor, true);
  assert.equal(initial.enabledTypes.gonzoLineup, true);
  assert.equal(initial.enabledTypes.gonzoFlash, true);
  assert.equal(initial.enabledTypes.gonzoScramble, true);

  const added = ["gonzoZoom", "gonzoBop", "gonzoShuffle", "gonzoPuzzle", "gonzoMaze"];
  for (const key of added) assert.equal(initial.enabledTypes[key], true);

  const toggleRes = await callMcp(env, STATIC_BEARER, {
    jsonrpc: "2.0",
    id: 1,
    method: "tools/call",
    params: { name: "update_settings", arguments: { gonzoBattle: false, gonzoScramble: false, gonzoBop: false } },
  });
  const updated = JSON.parse((await toggleRes.json()).result.content[0].text).config;
  assert.equal(updated.enabledTypes.gonzoBattle, false);
  assert.equal(updated.enabledTypes.gonzoImpostor, true);
  assert.equal(updated.enabledTypes.gonzoLineup, true);
  assert.equal(updated.enabledTypes.gonzoFlash, true);
  assert.equal(updated.enabledTypes.gonzoScramble, false);
  assert.deepEqual(added.filter((key) => !updated.enabledTypes[key]), ["gonzoBop"]);

  const forceRes = await callMcp(env, STATIC_BEARER, {
    jsonrpc: "2.0",
    id: 2,
    method: "tools/call",
    params: { name: "set_override", arguments: { mode: "force_challenge", date: "2026-12-24", forceType: "GONZO_FLASH" } },
  });
  const forced = JSON.parse((await forceRes.json()).result.content[0].text).override;
  assert.equal(forced.forceType, "GONZO_FLASH");
});

test("Catch, Twin, Code, Trail and Spin default OFF and can be enabled individually or forced via override", async () => {
  const env = makeEnv();
  const initialRes = await worker.fetch(new Request(`${ORIGIN}/api/config`), env);
  const initial = await initialRes.json();
  const party = ["gonzoCatch", "gonzoTwin", "gonzoCode", "gonzoTrail", "gonzoSpin"];
  for (const key of party) assert.equal(initial.enabledTypes[key], false);

  const toggleRes = await callMcp(env, STATIC_BEARER, {
    jsonrpc: "2.0",
    id: 1,
    method: "tools/call",
    params: { name: "update_settings", arguments: { gonzoCatch: true, gonzoTrail: true } },
  });
  const updated = JSON.parse((await toggleRes.json()).result.content[0].text).config;
  assert.deepEqual(party.filter((key) => updated.enabledTypes[key]), ["gonzoCatch", "gonzoTrail"]);

  const forceRes = await callMcp(env, STATIC_BEARER, {
    jsonrpc: "2.0",
    id: 2,
    method: "tools/call",
    params: { name: "set_override", arguments: { mode: "force_challenge", date: "2026-12-30", forceType: "GONZO_SPIN" } },
  });
  const forced = JSON.parse((await forceRes.json()).result.content[0].text).override;
  assert.equal(forced.forceType, "GONZO_SPIN");
});
