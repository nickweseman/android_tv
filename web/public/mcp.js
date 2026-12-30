const MCP_PROTOCOL_VERSION = "2025-03-26";
const ACCESS_TOKEN_TTL_SEC = 3600; // 1 hour
const REFRESH_TOKEN_TTL_SEC = 60 * 60 * 24 * 30; // 30 days
const AUTH_CODE_TTL_SEC = 300; // 5 minutes
const MAX_DCR_CLIENTS = 50;
const DCR_RATE_LIMIT_MAX = 15;
const DCR_RATE_WINDOW_SEC = 3600;

const SUPPORTED_SCOPES = ["tvquest:read", "tvquest:write"];

const READ_TOOLS = new Set(["get_config", "list_questions"]);
const WRITE_TOOLS = new Set([
  "set_override",
  "update_settings",
  "toggle_question",
  "add_custom_question",
  "delete_custom_question",
]);

const TOOL_DEFINITIONS = [
  {
    name: "get_config",
    description:
      "Get current TV Quest parent settings, enabled challenge types, 4-of-5 unlock rule, Simon Says difficulty, and active today's override.",
    inputSchema: { type: "object", properties: {}, additionalProperties: false },
  },
  {
    name: "list_questions",
    description:
      "Search or list built-in and custom TV Quest riddles and trivia questions with enabled/disabled status.",
    inputSchema: {
      type: "object",
      properties: {
        type: { type: "string", enum: ["ALL", "RIDDLE", "TRIVIA", "GONZO", "CUSTOM"] },
        query: { type: "string", description: "Optional search substring" },
        limit: { type: "integer", minimum: 1, maximum: 200, default: 25 },
      },
      additionalProperties: false,
    },
  },
  {
    name: "set_override",
    description:
      "Set or clear today's Shield TV screensaver override (unlock_today, lock_today, force_challenge, or none). Auto-expires at midnight.",
    inputSchema: {
      type: "object",
      properties: {
        mode: { type: "string", enum: ["none", "unlock_today", "lock_today", "force_challenge"] },
        date: { type: "string", description: "Local YYYY-MM-DD date (defaults to America/Chicago today)" },
        forceType: {
          type: "string",
          enum: [
            "",
            "RIDDLE",
            "TRIVIA",
            "SIMON_SAYS",
            "MEMORY_MATCH",
            "GONZO_HUNT",
            "GONZO_BATTLE",
            "GONZO_IMPOSTOR",
            "GONZO_LINEUP",
            "GONZO_FLASH",
            "GONZO_SCRAMBLE",
            "GONZO_ZOOM",
            "GONZO_BOP",
            "GONZO_SHUFFLE",
            "GONZO_PUZZLE",
            "GONZO_MAZE",
            "GONZO_CATCH",
            "GONZO_TWIN",
            "GONZO_CODE",
            "GONZO_TRAIL",
            "GONZO_SPIN",
            "GONZO",
          ],
        },
        forceQuestionId: { type: "string", description: "Optional specific question ID when forcing a riddle/trivia" },
      },
      required: ["mode"],
      additionalProperties: false,
    },
  },
  {
    name: "update_settings",
    description:
      "Update TV Quest game settings (enabled challenge types, questionsPerSession, requiredCorrect, simonRoundLengths, matchPairs, soundEnabled).",
    inputSchema: {
      type: "object",
      properties: {
        riddle: { type: "boolean" },
        trivia: { type: "boolean" },
        simonSays: { type: "boolean" },
        memoryMatch: { type: "boolean" },
        gonzoHunt: { type: "boolean" },
        gonzoBattle: { type: "boolean" },
        gonzoImpostor: { type: "boolean" },
        gonzoLineup: { type: "boolean" },
        gonzoFlash: { type: "boolean" },
        gonzoScramble: { type: "boolean" },
        gonzoZoom: { type: "boolean" },
        gonzoBop: { type: "boolean" },
        gonzoShuffle: { type: "boolean" },
        gonzoPuzzle: { type: "boolean" },
        gonzoMaze: { type: "boolean" },
        gonzoCatch: { type: "boolean" },
        gonzoTwin: { type: "boolean" },
        gonzoCode: { type: "boolean" },
        gonzoTrail: { type: "boolean" },
        gonzoSpin: { type: "boolean" },
        matchPairs: { type: "integer", enum: [4, 6, 9, 12] },
        questionsPerSession: { type: "integer", minimum: 1, maximum: 10 },
        requiredCorrect: { type: "integer", minimum: 1, maximum: 10 },
        simonRoundLengths: { type: "array", description: "Steps in each of the 3 rounds, e.g. [7, 8, 9]", items: { type: "integer", minimum: 2, maximum: 12 }, minItems: 3, maxItems: 3 },
        soundEnabled: { type: "boolean" },
      },
      additionalProperties: false,
    },
  },
  {
    name: "toggle_question",
    description: "Enable or disable a built-in or custom riddle/trivia question by ID.",
    inputSchema: {
      type: "object",
      properties: {
        id: { type: "string" },
        enabled: { type: "boolean" },
      },
      required: ["id", "enabled"],
      additionalProperties: false,
    },
  },
  {
    name: "add_custom_question",
    description: "Add a custom parent-authored riddle, trivia, or Gonzo Special question with 4 choices.",
    inputSchema: {
      type: "object",
      properties: {
        type: { type: "string", enum: ["RIDDLE", "TRIVIA", "GONZO"] },
        category: { type: "string" },
        prompt: { type: "string" },
        choices: { type: "array", items: { type: "string" }, minItems: 4, maxItems: 4 },
        correctIndex: { type: "integer", minimum: 0, maximum: 3 },
        hint: { type: "string" },
        funFact: { type: "string" },
        imageKey: {
          type: "string",
          enum: [
            "",
            "gonzo_super",
            "gonzo_omega",
            "gonzo_crimson",
            "gonzo_minecraft",
            "gonzo_pensal",
            "gonzo_origami",
            "gonzo_gorilla",
            "gonzo_no",
            "gonzo_gunzo",
            "gonzo_balls",
            "gonzo_butt",
            "gonzo_lazy",
            "gonzo_gaming",
            "gonzo_mrbeast",
            "gonzo_67",
            "gonzo_prismarine",
            "gonzo_muscular",
            "gonzo_chef",
            "gonzo_snacking",
            "gonzo_og",
            "gonzo_og_gonzo",
            "gonzo_fake",
            "gonzo_basic",
            "gonzo_baby",
            "gonzo_rocky",
            "gonzo_evil",
            "gonzo_oznog",
            "gonzo_origonzo",
            "gonzo_pizza",
          ],
        },
      },
      required: ["type", "prompt", "choices", "correctIndex"],
      additionalProperties: false,
    },
  },
  {
    name: "delete_custom_question",
    description: "Delete a custom parent-authored question by ID.",
    inputSchema: {
      type: "object",
      properties: { id: { type: "string" } },
      required: ["id"],
      additionalProperties: false,
    },
  },
];

// ---------------------------------------------------------------------------
// Crypto & Encoding Helpers
// ---------------------------------------------------------------------------
function toHex(bytes) {
  return [...new Uint8Array(bytes)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

function fromHex(hex) {
  if (typeof hex !== "string" || hex.length % 2 !== 0) return null;
  const out = new Uint8Array(hex.length / 2);
  for (let i = 0; i < out.length; i++) {
    const byte = Number.parseInt(hex.slice(i * 2, i * 2 + 2), 16);
    if (Number.isNaN(byte)) return null;
    out[i] = byte;
  }
  return out;
}

function base64UrlEncode(bytes) {
  let binary = "";
  const arr = new Uint8Array(bytes);
  for (let i = 0; i < arr.length; i++) binary += String.fromCharCode(arr[i]);
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

function base64UrlEncodeJson(obj) {
  return base64UrlEncode(new TextEncoder().encode(JSON.stringify(obj)));
}

function base64UrlDecodeString(str) {
  const padded = str.replace(/-/g, "+").replace(/_/g, "/") + "=".repeat((4 - (str.length % 4)) % 4);
  const bin = atob(padded);
  const bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
  return new TextDecoder().decode(bytes);
}

function randomHex(byteCount = 32) {
  const bytes = new Uint8Array(byteCount);
  crypto.getRandomValues(bytes);
  return toHex(bytes);
}

function timingSafeEqualStr(a, b) {
  if (typeof a !== "string" || typeof b !== "string" || a.length !== b.length || a.length === 0) {
    return false;
  }
  let diff = 0;
  for (let i = 0; i < a.length; i++) {
    diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return diff === 0;
}

async function sha256Bytes(input) {
  const data = new TextEncoder().encode(input);
  return new Uint8Array(await crypto.subtle.digest("SHA-256", data));
}

async function sha256Hex(input) {
  return toHex(await sha256Bytes(input));
}

async function verifyPbkdf2Hash(token, storedHash) {
  if (typeof storedHash !== "string" || !storedHash.startsWith("pbkdf2$")) return false;
  const parts = storedHash.split("$");
  if (parts.length !== 3) return false;
  const salt = fromHex(parts[1]);
  const expectedHex = parts[2].toLowerCase();
  if (!salt || expectedHex.length !== 64) return false;

  const key = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(token),
    { name: "PBKDF2" },
    false,
    ["deriveBits"]
  );
  const bits = await crypto.subtle.deriveBits(
    { name: "PBKDF2", salt, iterations: 100000, hash: "SHA-256" },
    key,
    256
  );
  return timingSafeEqualStr(toHex(bits), expectedHex);
}

async function signJwt(payload, secret) {
  const headerB64 = base64UrlEncodeJson({ alg: "HS256", typ: "JWT" });
  const payloadB64 = base64UrlEncodeJson(payload);
  const signingInput = `${headerB64}.${payloadB64}`;
  const key = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const sig = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(signingInput));
  return `${signingInput}.${base64UrlEncode(sig)}`;
}

async function verifyJwt(token, secret, expectedAud, expectedIss) {
  const parts = token.split(".");
  if (parts.length !== 3) return null;
  const [headerB64, payloadB64, sigB64] = parts;
  const signingInput = `${headerB64}.${payloadB64}`;
  const key = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const expectedSig = base64UrlEncode(
    await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(signingInput))
  );
  if (!timingSafeEqualStr(sigB64, expectedSig)) return null;

  let payload;
  try {
    payload = JSON.parse(base64UrlDecodeString(payloadB64));
  } catch {
    return null;
  }
  const nowSec = Math.floor(Date.now() / 1000);
  if (typeof payload.exp !== "number" || payload.exp <= nowSec) return null;
  if (payload.aud !== expectedAud) return null;
  if (payload.iss !== expectedIss) return null;
  return payload;
}

function json(data, status = 200, extraHeaders = {}) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
      ...extraHeaders,
    },
  });
}

function escapeHtml(str) {
  return String(str || "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function parseCookies(cookieHeader) {
  const out = {};
  if (!cookieHeader) return out;
  for (const part of cookieHeader.split(";")) {
    const idx = part.indexOf("=");
    if (idx > 0) {
      out[part.slice(0, idx).trim()] = decodeURIComponent(part.slice(idx + 1).trim());
    }
  }
  return out;
}

function chicagoTodayIso() {
  return new Intl.DateTimeFormat("en-CA", {
    timeZone: "America/Chicago",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).format(new Date());
}

// ---------------------------------------------------------------------------
// OAuth 2.1 Discovery, DCR, Authorize, Token
// ---------------------------------------------------------------------------
function handleProtectedResourceMetadata(origin) {
  return json({
    resource: `${origin}/mcp`,
    authorization_servers: [origin],
    bearer_methods_supported: ["header"],
    scopes_supported: SUPPORTED_SCOPES,
  });
}

function handleAuthorizationServerMetadata(origin) {
  return json({
    issuer: origin,
    authorization_endpoint: `${origin}/oauth/authorize`,
    token_endpoint: `${origin}/oauth/token`,
    registration_endpoint: `${origin}/oauth/register`,
    response_types_supported: ["code"],
    grant_types_supported: ["authorization_code", "refresh_token"],
    code_challenge_methods_supported: ["S256"],
    token_endpoint_auth_methods_supported: ["none", "client_secret_post", "client_secret_basic"],
    scopes_supported: SUPPORTED_SCOPES,
  });
}

async function handleOAuthRegister(request, env) {
  if (request.method !== "POST") {
    return json({ error: "invalid_request", error_description: "POST required" }, 405);
  }
  if (!env.TV_QUEST_CONFIG) {
    return json({ error: "server_error", error_description: "KV unavailable" }, 500);
  }

  // Rate limit DCR per IP
  const ip = request.headers.get("CF-Connecting-IP") || "unknown";
  const rateKey = `oauth:dcr_rate:${await sha256Hex(ip)}`;
  const rateRaw = await env.TV_QUEST_CONFIG.get(rateKey);
  const count = Number(rateRaw || "0");
  if (count >= DCR_RATE_LIMIT_MAX) {
    return json({ error: "too_many_requests", error_description: "DCR rate limit exceeded" }, 429);
  }
  await env.TV_QUEST_CONFIG.put(rateKey, String(count + 1), { expirationTtl: DCR_RATE_WINDOW_SEC });

  // Cap total registered clients
  const registryRaw = await env.TV_QUEST_CONFIG.get("oauth:clients_index", "json");
  const index = Array.isArray(registryRaw) ? registryRaw : [];
  if (index.length >= MAX_DCR_CLIENTS) {
    return json({ error: "invalid_client_metadata", error_description: "Registered client cap reached" }, 400);
  }

  let body;
  try {
    body = await request.json();
  } catch {
    return json({ error: "invalid_client_metadata", error_description: "Invalid JSON" }, 400);
  }

  const redirectUris = Array.isArray(body.redirect_uris)
    ? body.redirect_uris.filter((u) => typeof u === "string" && /^https:\/\/|^http:\/\/localhost(:|\/)|^http:\/\/127\.0\.0\.1(:|\/)/.test(u))
    : [];
  if (redirectUris.length === 0) {
    return json({ error: "invalid_redirect_uri", error_description: "At least one valid https or localhost redirect_uri is required" }, 400);
  }

  const clientId = "tvq_dcr_" + randomHex(12);
  const clientName = String(body.client_name || "MCP Client").slice(0, 80);
  const authMethod = body.token_endpoint_auth_method || "none";
  const clientRecord = {
    client_id: clientId,
    client_name: clientName,
    redirect_uris: redirectUris,
    token_endpoint_auth_method: authMethod,
    created_at: Math.floor(Date.now() / 1000),
  };

  let plainSecret = null;
  if (authMethod === "client_secret_post" || authMethod === "client_secret_basic") {
    plainSecret = "tvq_cs_" + randomHex(24);
    clientRecord.client_secret_hash = await sha256Hex(plainSecret);
  }

  await env.TV_QUEST_CONFIG.put(`oauth:client:${clientId}`, JSON.stringify(clientRecord));
  index.push(clientId);
  await env.TV_QUEST_CONFIG.put("oauth:clients_index", JSON.stringify(index));

  const responseBody = {
    client_id: clientId,
    client_name: clientName,
    redirect_uris: redirectUris,
    grant_types: ["authorization_code", "refresh_token"],
    response_types: ["code"],
    token_endpoint_auth_method: authMethod,
  };
  if (plainSecret) {
    responseBody.client_secret = plainSecret;
    responseBody.client_secret_expires_at = 0;
  }
  return json(responseBody, 201);
}

async function lookupClient(clientId, env) {
  if (!clientId) return null;
  // Optional static fallback client_id / client_secret
  if (env.MCP_STATIC_CLIENT_ID && timingSafeEqualStr(clientId, env.MCP_STATIC_CLIENT_ID)) {
    return {
      client_id: env.MCP_STATIC_CLIENT_ID,
      client_name: "Static MCP Client",
      redirect_uris: (env.MCP_STATIC_REDIRECT_URIS || "").split(",").map((s) => s.trim()).filter(Boolean),
      client_secret_hash: env.MCP_STATIC_CLIENT_SECRET_HASH || "",
      is_static: true,
    };
  }
  if (!env.TV_QUEST_CONFIG) return null;
  return await env.TV_QUEST_CONFIG.get(`oauth:client:${clientId}`, "json");
}

async function handleOAuthAuthorize(request, env, origin) {
  if (request.method === "GET") {
    const url = new URL(request.url);
    const clientId = url.searchParams.get("client_id") || "";
    const redirectUri = url.searchParams.get("redirect_uri") || "";
    const responseType = url.searchParams.get("response_type") || "";
    const state = url.searchParams.get("state") || "";
    const codeChallenge = url.searchParams.get("code_challenge") || "";
    const codeChallengeMethod = url.searchParams.get("code_challenge_method") || "";
    const requestedScope = (url.searchParams.get("scope") || "tvquest:read").trim();

    if (responseType !== "code") {
      return new Response("Unsupported response_type (must be code)", { status: 400 });
    }
    if (codeChallengeMethod !== "S256" || codeChallenge.length < 32) {
      return new Response("PKCE S256 code_challenge is required", { status: 400 });
    }
    const client = await lookupClient(clientId, env);
    if (!client) {
      return new Response("Unknown client_id", { status: 400 });
    }
    if (client.redirect_uris.length > 0 && !client.redirect_uris.includes(redirectUri)) {
      return new Response("Invalid redirect_uri", { status: 400 });
    }

    const reqScopes = requestedScope.split(/\s+/).filter((s) => SUPPORTED_SCOPES.includes(s));
    const askWrite = reqScopes.includes("tvquest:write");
    const csrf = randomHex(16);

    const html = `<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Approve TV Quest Parent MCP</title>
  <style>
    body { margin:0; font-family:system-ui,sans-serif; background:#080d1a; color:#f8fafc; display:flex; min-height:100vh; align-items:center; justify-content:center; padding:20px; }
    .card { max-width:460px; width:100%; background:#121b33; border:1px solid #273a69; border-radius:18px; padding:26px; }
    h1 { margin:0 0 8px; font-size:1.35rem; color:#38bdf8; }
    p { color:#cbd5e1; font-size:0.95rem; }
    .scope { display:flex; gap:10px; align-items:flex-start; padding:10px 12px; border-radius:10px; background:#0b1224; border:1px solid #273a69; margin:10px 0; }
    .btns { display:flex; gap:10px; margin-top:18px; }
    button { flex:1; padding:11px; border-radius:10px; font:inherit; font-weight:700; cursor:pointer; border:1px solid #273a69; }
    .approve { background:#10b981; color:#052017; border-color:#34d399; }
    .deny { background:#1e293b; color:#f8fafc; }
  </style>
</head>
<body>
  <form class="card" method="POST" action="${escapeHtml(origin)}/oauth/authorize">
    <h1>Approve TV Quest Parent MCP</h1>
    <p><strong>${escapeHtml(client.client_name)}</strong> is requesting access to your TV Quest Parent settings.</p>
    <input type="hidden" name="csrf" value="${escapeHtml(csrf)}" />
    <input type="hidden" name="client_id" value="${escapeHtml(clientId)}" />
    <input type="hidden" name="redirect_uri" value="${escapeHtml(redirectUri)}" />
    <input type="hidden" name="state" value="${escapeHtml(state)}" />
    <input type="hidden" name="code_challenge" value="${escapeHtml(codeChallenge)}" />
    <input type="hidden" name="code_challenge_method" value="S256" />

    <label class="scope">
      <input type="checkbox" name="scope_read" value="1" checked disabled />
      <span><strong>tvquest:read</strong> (default)<br/><small>Read game settings, riddle/trivia bank, and current override.</small></span>
    </label>
    <label class="scope">
      <input type="checkbox" name="scope_write" value="1" ${askWrite ? "" : ""} />
      <span><strong>tvquest:write</strong> (explicit approval)<br/><small>Modify game settings, add/toggle riddles, and unlock/re-lock TV.</small></span>
    </label>
    <div class="btns">
      <button type="submit" name="decision" value="deny" class="deny">Deny</button>
      <button type="submit" name="decision" value="approve" class="approve">Approve</button>
    </div>
  </form>
</body>
</html>`;

    return new Response(html, {
      status: 200,
      headers: {
        "Content-Type": "text/html; charset=utf-8",
        "Cache-Control": "no-store",
        "Set-Cookie": `tvq_oauth_csrf=${csrf}; HttpOnly; Secure; SameSite=Lax; Path=/oauth/authorize; Max-Age=600`,
      },
    });
  }

  if (request.method === "POST") {
    const form = await request.formData();
    const cookies = parseCookies(request.headers.get("Cookie") || "");
    const csrfCookie = cookies.tvq_oauth_csrf || "";
    const csrfForm = String(form.get("csrf") || "");
    if (!csrfCookie || !timingSafeEqualStr(csrfCookie, csrfForm)) {
      return new Response("CSRF verification failed", { status: 403 });
    }

    const clientId = String(form.get("client_id") || "");
    const redirectUri = String(form.get("redirect_uri") || "");
    const state = String(form.get("state") || "");
    const codeChallenge = String(form.get("code_challenge") || "");
    const codeChallengeMethod = String(form.get("code_challenge_method") || "");
    const decision = String(form.get("decision") || "deny");

    const client = await lookupClient(clientId, env);
    if (!client || (client.redirect_uris.length > 0 && !client.redirect_uris.includes(redirectUri))) {
      return new Response("Invalid client or redirect_uri", { status: 400 });
    }
    if (codeChallengeMethod !== "S256" || codeChallenge.length < 32) {
      return new Response("PKCE S256 required", { status: 400 });
    }

    const target = new URL(redirectUri);
    if (decision !== "approve") {
      target.searchParams.set("error", "access_denied");
      if (state) target.searchParams.set("state", state);
      return Response.redirect(target.toString(), 302);
    }

    const scopes = ["tvquest:read"];
    if (form.get("scope_write") === "1") {
      scopes.push("tvquest:write");
    }

    const code = "tvq_code_" + randomHex(24);
    const codeHash = await sha256Hex(code);
    await env.TV_QUEST_CONFIG.put(
      `oauth:code:${codeHash}`,
      JSON.stringify({
        client_id: clientId,
        redirect_uri: redirectUri,
        code_challenge: codeChallenge,
        scope: scopes.join(" "),
        created_at: Math.floor(Date.now() / 1000),
      }),
      { expirationTtl: AUTH_CODE_TTL_SEC }
    );

    target.searchParams.set("code", code);
    if (state) target.searchParams.set("state", state);
    return Response.redirect(target.toString(), 302);
  }

  return new Response("Method not allowed", { status: 405 });
}

async function handleOAuthToken(request, env, origin) {
  if (request.method !== "POST") {
    return json({ error: "invalid_request" }, 405);
  }
  const jwtSecret = (env.MCP_JWT_SECRET || "").trim();
  if (!jwtSecret || !env.TV_QUEST_CONFIG) {
    return json({ error: "server_error", error_description: "OAuth not configured" }, 500);
  }

  let params;
  const ct = request.headers.get("Content-Type") || "";
  if (ct.includes("application/json")) {
    const obj = await request.json().catch(() => ({}));
    params = new URLSearchParams(obj);
  } else {
    params = new URLSearchParams(await request.text());
  }

  // Extract client credentials from Basic auth or form body
  let clientId = params.get("client_id") || "";
  let clientSecret = params.get("client_secret") || "";
  const authHeader = request.headers.get("Authorization") || "";
  if (authHeader.startsWith("Basic ")) {
    try {
      const decoded = atob(authHeader.slice(6).trim());
      const sep = decoded.indexOf(":");
      if (sep > 0) {
        clientId = clientId || decoded.slice(0, sep);
        clientSecret = clientSecret || decoded.slice(sep + 1);
      }
    } catch {
      return json({ error: "invalid_client" }, 401);
    }
  }

  const grantType = params.get("grant_type") || "";
  const resourceAud = `${origin}/mcp`;

  if (grantType === "authorization_code") {
    const code = params.get("code") || "";
    const redirectUri = params.get("redirect_uri") || "";
    const codeVerifier = params.get("code_verifier") || "";
    if (!code || !codeVerifier) {
      return json({ error: "invalid_request", error_description: "code and code_verifier required" }, 400);
    }

    const codeKey = `oauth:code:${await sha256Hex(code)}`;
    const record = await env.TV_QUEST_CONFIG.get(codeKey, "json");
    if (!record) {
      return json({ error: "invalid_grant", error_description: "Invalid or expired authorization code" }, 400);
    }
    // Single-use code
    await env.TV_QUEST_CONFIG.delete(codeKey);

    if (clientId && record.client_id !== clientId) {
      return json({ error: "invalid_grant", error_description: "client_id mismatch" }, 400);
    }
    if (redirectUri && record.redirect_uri !== redirectUri) {
      return json({ error: "invalid_grant", error_description: "redirect_uri mismatch" }, 400);
    }

    // Verify client secret if registered client requires one
    const client = await lookupClient(record.client_id, env);
    if (client?.client_secret_hash) {
      const providedHash = await sha256Hex(clientSecret);
      if (!clientSecret || !timingSafeEqualStr(providedHash, client.client_secret_hash)) {
        return json({ error: "invalid_client" }, 401);
      }
    }

    // Verify PKCE S256
    const computedChallenge = base64UrlEncode(await sha256Bytes(codeVerifier));
    if (!timingSafeEqualStr(computedChallenge, record.code_challenge)) {
      return json({ error: "invalid_grant", error_description: "PKCE verification failed" }, 400);
    }

    return await issueTokenPair(env, origin, resourceAud, record.client_id, record.scope, randomHex(16));
  }

  if (grantType === "refresh_token") {
    const refreshToken = params.get("refresh_token") || "";
    if (!refreshToken) {
      return json({ error: "invalid_request", error_description: "refresh_token required" }, 400);
    }
    const rtHash = await sha256Hex(refreshToken);
    const rtKey = `oauth:rt:${rtHash}`;
    const rtRecord = await env.TV_QUEST_CONFIG.get(rtKey, "json");
    if (!rtRecord) {
      return json({ error: "invalid_grant", error_description: "Invalid refresh token" }, 400);
    }

    const familyKey = `oauth:family:${rtRecord.family_id}`;
    const family = await env.TV_QUEST_CONFIG.get(familyKey, "json");
    if (!family || family.revoked) {
      return json({ error: "invalid_grant", error_description: "Token family revoked" }, 400);
    }

    // Reuse detection: if an already-used refresh token is presented again, revoke the entire family!
    if (rtRecord.used) {
      await env.TV_QUEST_CONFIG.put(familyKey, JSON.stringify({ ...family, revoked: true }), {
        expirationTtl: REFRESH_TOKEN_TTL_SEC,
      });
      return json({ error: "invalid_grant", error_description: "Refresh token reuse detected; family revoked" }, 400);
    }

    // Mark current refresh token used (rotated)
    await env.TV_QUEST_CONFIG.put(rtKey, JSON.stringify({ ...rtRecord, used: true }), {
      expirationTtl: REFRESH_TOKEN_TTL_SEC,
    });

    return await issueTokenPair(env, origin, resourceAud, rtRecord.client_id, rtRecord.scope, rtRecord.family_id);
  }

  return json({ error: "unsupported_grant_type" }, 400);
}

async function issueTokenPair(env, origin, resourceAud, clientId, scope, familyId) {
  const nowSec = Math.floor(Date.now() / 1000);
  const accessToken = await signJwt(
    {
      iss: origin,
      sub: "parent",
      aud: resourceAud,
      client_id: clientId,
      scope,
      fid: familyId,
      jti: randomHex(12),
      iat: nowSec,
      exp: nowSec + ACCESS_TOKEN_TTL_SEC,
    },
    env.MCP_JWT_SECRET.trim()
  );

  const newRefresh = "tvq_rt_" + randomHex(32);
  const newRefreshHash = await sha256Hex(newRefresh);

  await env.TV_QUEST_CONFIG.put(
    `oauth:family:${familyId}`,
    JSON.stringify({ client_id: clientId, scope, revoked: false, updated_at: nowSec }),
    { expirationTtl: REFRESH_TOKEN_TTL_SEC }
  );
  await env.TV_QUEST_CONFIG.put(
    `oauth:rt:${newRefreshHash}`,
    JSON.stringify({ client_id: clientId, scope, family_id: familyId, used: false, created_at: nowSec }),
    { expirationTtl: REFRESH_TOKEN_TTL_SEC }
  );

  return json({
    access_token: accessToken,
    token_type: "Bearer",
    expires_in: ACCESS_TOKEN_TTL_SEC,
    refresh_token: newRefresh,
    scope,
  });
}

// ---------------------------------------------------------------------------
// Dual Auth Gate for /mcp (Static Bearer Token OR OAuth 2.1 JWT)
// ---------------------------------------------------------------------------
async function authenticateMcpRequest(request, env, origin) {
  const auth = request.headers.get("Authorization") || "";
  if (!auth.startsWith("Bearer ")) return null;
  const token = auth.slice("Bearer ".length).trim();
  if (!token) return null;

  // 1. Static Bearer Token (constant-time PBKDF2-SHA256 verification)
  const bearerHash = (env.MCP_BEARER_HASH || "").trim();
  if (bearerHash && (await verifyPbkdf2Hash(token, bearerHash))) {
    return {
      authType: "static_bearer",
      scopes: new Set(SUPPORTED_SCOPES),
    };
  }

  // 2. OAuth 2.1 JWT (strict audience, issuer, expiry, and family revocation check)
  const jwtSecret = (env.MCP_JWT_SECRET || "").trim();
  if (jwtSecret && token.includes(".")) {
    const payload = await verifyJwt(token, jwtSecret, `${origin}/mcp`, origin);
    if (!payload) return null;
    if (payload.fid && env.TV_QUEST_CONFIG) {
      const family = await env.TV_QUEST_CONFIG.get(`oauth:family:${payload.fid}`, "json");
      if (!family || family.revoked) return null;
    }
    const scopes = new Set(String(payload.scope || "").split(/\s+/).filter(Boolean));
    return {
      authType: "oauth",
      clientId: payload.client_id,
      scopes,
    };
  }

  return null;
}

// ---------------------------------------------------------------------------
// MCP JSON-RPC 2.0 Handler (/mcp)
// ---------------------------------------------------------------------------
async function executeMcpTool(name, args, auth, deps) {
  const isWrite = WRITE_TOOLS.has(name);
  const isRead = READ_TOOLS.has(name);
  if (!isRead && !isWrite) {
    return { isError: true, content: [{ type: "text", text: `Unknown tool: ${name}` }] };
  }
  if (isRead && !auth.scopes.has("tvquest:read") && !auth.scopes.has("tvquest:write")) {
    return { isError: true, status: 403, content: [{ type: "text", text: "Insufficient scope: requires tvquest:read" }] };
  }
  if (isWrite && !auth.scopes.has("tvquest:write")) {
    return { isError: true, status: 403, content: [{ type: "text", text: "Insufficient scope: requires tvquest:write" }] };
  }

  const cfg = await deps.loadConfig();

  if (name === "get_config") {
    return {
      content: [{ type: "text", text: JSON.stringify(cfg, null, 2) }],
    };
  }

  if (name === "list_questions") {
    const catalog = await deps.loadCatalog();
    const filterType = (args?.type || "ALL").toUpperCase();
    const query = String(args?.query || "").trim().toLowerCase();
    const limit = Math.min(200, Math.max(1, Number(args?.limit || 25)));
    const disabledSet = new Set(cfg.disabledQuestionIds || []);

    const combined = [
      ...(cfg.customQuestions || []).map((q) => ({ ...q, isCustom: true })),
      ...catalog.map((q) => ({ ...q, enabled: !disabledSet.has(q.id), isCustom: false })),
    ].filter((q) => {
      if (filterType === "RIDDLE" && q.type !== "RIDDLE") return false;
      if (filterType === "TRIVIA" && q.type !== "TRIVIA") return false;
      if (filterType === "GONZO" && q.type !== "GONZO") return false;
      if (filterType === "CUSTOM" && !q.isCustom) return false;
      if (query) {
        const hay = `${q.id} ${q.category} ${q.prompt} ${(q.choices || []).join(" ")}`.toLowerCase();
        if (!hay.includes(query)) return false;
      }
      return true;
    });

    return {
      content: [
        {
          type: "text",
          text: JSON.stringify({ totalMatches: combined.length, returned: Math.min(limit, combined.length), items: combined.slice(0, limit) }, null, 2),
        },
      ],
    };
  }

  if (name === "set_override") {
    const next = structuredClone(cfg);
    const mode = args?.mode || "none";
    const date = mode === "none" ? "" : (args?.date || chicagoTodayIso());
    next.override = {
      mode,
      date,
      forceType: mode === "force_challenge" ? (args?.forceType || "RIDDLE") : "",
      forceQuestionId: mode === "force_challenge" ? (args?.forceQuestionId || "") : "",
      updatedAt: new Date().toISOString(),
    };
    const saved = await deps.saveConfig(next);
    return { content: [{ type: "text", text: JSON.stringify({ ok: true, override: saved.override }, null, 2) }] };
  }

  if (name === "update_settings") {
    const next = structuredClone(cfg);
    if (typeof args?.riddle === "boolean") next.enabledTypes.riddle = args.riddle;
    if (typeof args?.trivia === "boolean") next.enabledTypes.trivia = args.trivia;
    if (typeof args?.simonSays === "boolean") next.enabledTypes.simonSays = args.simonSays;
    if (typeof args?.memoryMatch === "boolean") next.enabledTypes.memoryMatch = args.memoryMatch;
    if (typeof args?.gonzoHunt === "boolean") next.enabledTypes.gonzoHunt = args.gonzoHunt;
    if (typeof args?.gonzoBattle === "boolean") next.enabledTypes.gonzoBattle = args.gonzoBattle;
    if (typeof args?.gonzoImpostor === "boolean") next.enabledTypes.gonzoImpostor = args.gonzoImpostor;
    if (typeof args?.gonzoLineup === "boolean") next.enabledTypes.gonzoLineup = args.gonzoLineup;
    if (typeof args?.gonzoFlash === "boolean") next.enabledTypes.gonzoFlash = args.gonzoFlash;
    if (typeof args?.gonzoScramble === "boolean") next.enabledTypes.gonzoScramble = args.gonzoScramble;
    if (typeof args?.gonzoZoom === "boolean") next.enabledTypes.gonzoZoom = args.gonzoZoom;
    if (typeof args?.gonzoBop === "boolean") next.enabledTypes.gonzoBop = args.gonzoBop;
    if (typeof args?.gonzoShuffle === "boolean") next.enabledTypes.gonzoShuffle = args.gonzoShuffle;
    if (typeof args?.gonzoPuzzle === "boolean") next.enabledTypes.gonzoPuzzle = args.gonzoPuzzle;
    if (typeof args?.gonzoMaze === "boolean") next.enabledTypes.gonzoMaze = args.gonzoMaze;
    if (typeof args?.gonzoCatch === "boolean") next.enabledTypes.gonzoCatch = args.gonzoCatch;
    if (typeof args?.gonzoTwin === "boolean") next.enabledTypes.gonzoTwin = args.gonzoTwin;
    if (typeof args?.gonzoCode === "boolean") next.enabledTypes.gonzoCode = args.gonzoCode;
    if (typeof args?.gonzoTrail === "boolean") next.enabledTypes.gonzoTrail = args.gonzoTrail;
    if (typeof args?.gonzoSpin === "boolean") next.enabledTypes.gonzoSpin = args.gonzoSpin;
    if (typeof args?.matchPairs === "number") next.matchPairs = args.matchPairs;
    if (typeof args?.questionsPerSession === "number") next.questionsPerSession = args.questionsPerSession;
    if (typeof args?.requiredCorrect === "number") next.requiredCorrect = args.requiredCorrect;
    if (Array.isArray(args?.simonRoundLengths)) next.simonRoundLengths = args.simonRoundLengths;
    if (typeof args?.soundEnabled === "boolean") next.soundEnabled = args.soundEnabled;
    const saved = await deps.saveConfig(next);
    return { content: [{ type: "text", text: JSON.stringify({ ok: true, config: saved }, null, 2) }] };
  }

  if (name === "toggle_question") {
    const id = String(args?.id || "").trim();
    const enabled = Boolean(args?.enabled);
    if (!id) return { isError: true, content: [{ type: "text", text: "id is required" }] };
    const next = structuredClone(cfg);
    const customTarget = (next.customQuestions || []).find((q) => q.id === id);
    if (customTarget) {
      customTarget.enabled = enabled;
    } else {
      const set = new Set(next.disabledQuestionIds || []);
      if (enabled) set.delete(id);
      else set.add(id);
      next.disabledQuestionIds = [...set];
    }
    const saved = await deps.saveConfig(next);
    return { content: [{ type: "text", text: JSON.stringify({ ok: true, id, enabled, disabledCount: saved.disabledQuestionIds.length }) }] };
  }

  if (name === "add_custom_question") {
    const next = structuredClone(cfg);
    const id = "c" + Date.now().toString(36);
    const rawType = String(args?.type || "RIDDLE").toUpperCase();
    const qType = rawType === "TRIVIA" ? "TRIVIA" : rawType === "GONZO" ? "GONZO" : "RIDDLE";
    const q = {
      id,
      type: qType,
      category: String(args?.category || (qType === "GONZO" ? "Epic Gonzos" : "Parent Pick")),
      prompt: String(args?.prompt || "").trim(),
      choices: Array.isArray(args?.choices) ? args.choices.map((c) => String(c).trim()) : [],
      correctIndex: Number(args?.correctIndex ?? 0),
      hint: String(args?.hint || "Think carefully!"),
      funFact: String(args?.funFact || "Great job solving this custom quest!"),
      imageKey: String(args?.imageKey || "").trim(),
      enabled: true,
    };
    if (!q.prompt || q.choices.length !== 4 || q.choices.some((c) => !c) || q.correctIndex < 0 || q.correctIndex > 3) {
      return { isError: true, content: [{ type: "text", text: "Invalid custom question fields" }] };
    }
    next.customQuestions.unshift(q);
    await deps.saveConfig(next);
    return { content: [{ type: "text", text: JSON.stringify({ ok: true, added: q }, null, 2) }] };
  }

  if (name === "delete_custom_question") {
    const id = String(args?.id || "").trim();
    const next = structuredClone(cfg);
    const before = next.customQuestions.length;
    next.customQuestions = next.customQuestions.filter((q) => q.id !== id);
    if (next.customQuestions.length === before) {
      return { isError: true, content: [{ type: "text", text: `Custom question ${id} not found` }] };
    }
    await deps.saveConfig(next);
    return { content: [{ type: "text", text: JSON.stringify({ ok: true, deletedId: id }) }] };
  }

  return { isError: true, content: [{ type: "text", text: "Unhandled tool" }] };
}

async function handleMcpEndpoint(request, env, origin, deps) {
  const auth = await authenticateMcpRequest(request, env, origin);
  if (!auth) {
    return json(
      { error: "unauthorized", error_description: "Valid Bearer token or OAuth 2.1 access token required" },
      401,
      {
        "WWW-Authenticate": `Bearer resource_metadata="${origin}/.well-known/oauth-protected-resource"`,
      }
    );
  }

  if (request.method === "GET") {
    return json({ server: "tv-quest-parent-mcp", protocolVersion: MCP_PROTOCOL_VERSION, authType: auth.authType, scopes: [...auth.scopes] });
  }
  if (request.method !== "POST") {
    return json({ error: "method_not_allowed" }, 405);
  }

  let body;
  try {
    body = await request.json();
  } catch {
    return json({ jsonrpc: "2.0", id: null, error: { code: -32700, message: "Parse error" } }, 400);
  }

  const { id = null, method, params = {} } = body;

  if (method === "notifications/initialized") {
    return new Response(null, { status: 202 });
  }

  if (method === "initialize") {
    return json({
      jsonrpc: "2.0",
      id,
      result: {
        protocolVersion: MCP_PROTOCOL_VERSION,
        capabilities: { tools: {} },
        serverInfo: { name: "tv-quest-parent-mcp", version: "1.0.0" },
      },
    });
  }

  if (method === "tools/list") {
    return json({
      jsonrpc: "2.0",
      id,
      result: { tools: TOOL_DEFINITIONS },
    });
  }

  if (method === "tools/call") {
    const toolName = params?.name;
    const toolArgs = params?.arguments || {};
    const outcome = await executeMcpTool(toolName, toolArgs, auth, deps);
    if (outcome.status === 403) {
      return json(
        {
          jsonrpc: "2.0",
          id,
          error: { code: -32003, message: outcome.content[0].text },
        },
        403
      );
    }
    return json({
      jsonrpc: "2.0",
      id,
      result: {
        content: outcome.content,
        isError: Boolean(outcome.isError),
      },
    });
  }

  return json({
    jsonrpc: "2.0",
    id,
    error: { code: -32601, message: `Method not found: ${method}` },
  });
}

// ---------------------------------------------------------------------------
// Router Entry Point
// ---------------------------------------------------------------------------
export async function maybeHandleMcpOrOAuth(request, env, deps) {
  const url = new URL(request.url);
  const origin = url.origin;

  if (url.pathname === "/.well-known/oauth-protected-resource") {
    return handleProtectedResourceMetadata(origin);
  }
  if (url.pathname === "/.well-known/oauth-authorization-server") {
    return handleAuthorizationServerMetadata(origin);
  }
  if (url.pathname === "/oauth/register") {
    return handleOAuthRegister(request, env);
  }
  if (url.pathname === "/oauth/authorize") {
    return handleOAuthAuthorize(request, env, origin);
  }
  if (url.pathname === "/oauth/token") {
    return handleOAuthToken(request, env, origin);
  }
  if (url.pathname === "/mcp") {
    return handleMcpEndpoint(request, env, origin, deps);
  }
  return null;
}
