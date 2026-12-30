import { maybeHandleMcpOrOAuth } from "./mcp.js";

const CONFIG_KEY = "config_v1";

const DEFAULT_CONFIG = {
  version: 1,
  enabledTypes: {
    riddle: true,
    trivia: true,
    simonSays: true,
    memoryMatch: true,
    gonzoHunt: true,
    gonzoBattle: true,
    gonzoImpostor: true,
    gonzoLineup: true,
    gonzoFlash: true,
    gonzoScramble: true,
    gonzoZoom: true,
    gonzoBop: true,
    gonzoShuffle: true,
    gonzoPuzzle: true,
    gonzoMaze: true,
    gonzoCatch: false,
    gonzoTwin: false,
    gonzoCode: false,
    gonzoTrail: false,
    gonzoSpin: false,
  },
  matchPairs: 6,
  simonRoundLengths: [3, 4, 5],
  questionsPerSession: 5,
  requiredCorrect: 4,
  soundEnabled: true,
  disabledQuestionIds: [],
  customQuestions: [],
  override: {
    mode: "none", // "none" | "unlock_today" | "lock_today" | "force_challenge"
    date: "",
    forceType: "",
    forceQuestionId: "",
    updatedAt: "",
  },
  updatedAt: "",
};

// Every Simon Says game is exactly 3 rounds of 2-12 steps (matches the TV app).
function normalizeSimonLengths(raw) {
  const out = (Array.isArray(raw) ? raw : [])
    .map((n) => Number(n))
    .filter((n) => Number.isInteger(n) && n >= 2 && n <= 12)
    .slice(0, 3);
  if (out.length === 0) return [3, 4, 5];
  while (out.length < 3) out.push(Math.min(out[out.length - 1] + 1, 12));
  return out;
}

function mergeConfig(raw) {
  const src = raw && typeof raw === "object" ? raw : {};
  const et = src.enabledTypes && typeof src.enabledTypes === "object" ? src.enabledTypes : {};
  const enabledTypes = {
    riddle: et.riddle !== false,
    trivia: et.trivia !== false,
    simonSays: et.simonSays !== false,
    memoryMatch: et.memoryMatch !== false,
    gonzoHunt: et.gonzoHunt !== false,
    gonzoBattle: et.gonzoBattle !== false,
    gonzoImpostor: et.gonzoImpostor !== false,
    gonzoLineup: et.gonzoLineup !== false,
    gonzoFlash: et.gonzoFlash !== false,
    gonzoScramble: et.gonzoScramble !== false,
    gonzoZoom: et.gonzoZoom !== false,
    gonzoBop: et.gonzoBop !== false,
    gonzoShuffle: et.gonzoShuffle !== false,
    gonzoPuzzle: et.gonzoPuzzle !== false,
    gonzoMaze: et.gonzoMaze !== false,
    gonzoCatch: et.gonzoCatch === true,
    gonzoTwin: et.gonzoTwin === true,
    gonzoCode: et.gonzoCode === true,
    gonzoTrail: et.gonzoTrail === true,
    gonzoSpin: et.gonzoSpin === true,
  };
  if (!Object.values(enabledTypes).some(Boolean)) {
    enabledTypes.riddle = true;
  }

  const simonRoundLengths = normalizeSimonLengths(src.simonRoundLengths);

  const disabledQuestionIds = Array.isArray(src.disabledQuestionIds)
    ? [...new Set(src.disabledQuestionIds.filter((x) => typeof x === "string" && x.trim().length > 0))]
    : [];

  const builtInImageKeys = new Set([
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
  ]);
  const isValidImageKey = (k) => builtInImageKeys.has(k) || /^gen_[a-z0-9]{6,32}$/.test(k);
  const normalizeType = (t) => {
    const up = String(t || "").toUpperCase();
    if (up === "TRIVIA") return "TRIVIA";
    if (up === "GONZO") return "GONZO";
    return "RIDDLE";
  };

  const customQuestions = Array.isArray(src.customQuestions)
    ? src.customQuestions
        .filter((q) => q && typeof q === "object")
        .map((q) => {
          const rawImg = String(q.imageKey || "").trim();
          return {
            id: String(q.id || "").trim(),
            type: normalizeType(q.type),
            category: String(q.category || "Parent Pick").trim() || "Parent Pick",
            prompt: String(q.prompt || "").trim(),
            choices: Array.isArray(q.choices) ? q.choices.slice(0, 4).map((c) => String(c || "").trim()) : [],
            correctIndex: Number.isInteger(Number(q.correctIndex)) ? Number(q.correctIndex) : 0,
            hint: String(q.hint || "Think carefully!").trim() || "Think carefully!",
            funFact: String(q.funFact || "Great job solving this custom quest!").trim() || "Great job solving this custom quest!",
            imageKey: isValidImageKey(rawImg) ? rawImg : "",
            enabled: q.enabled !== false,
          };
        })
        .filter(
          (q) =>
            q.id.length > 0 &&
            q.prompt.length > 0 &&
            q.choices.length === 4 &&
            q.choices.every((c) => c.length > 0) &&
            q.correctIndex >= 0 &&
            q.correctIndex <= 3
        )
    : [];

  const ov = src.override && typeof src.override === "object" ? src.override : {};
  const validModes = new Set(["none", "unlock_today", "lock_today", "force_challenge"]);
  const override = {
    mode: validModes.has(ov.mode) ? ov.mode : "none",
    date: typeof ov.date === "string" ? ov.date.trim() : "",
    forceType: typeof ov.forceType === "string" ? ov.forceType.trim() : "",
    forceQuestionId: typeof ov.forceQuestionId === "string" ? ov.forceQuestionId.trim() : "",
    updatedAt: typeof ov.updatedAt === "string" ? ov.updatedAt.trim() : "",
  };

  const qPerSessionRaw = Number(src.questionsPerSession);
  const questionsPerSession = Number.isInteger(qPerSessionRaw)
    ? Math.min(10, Math.max(1, qPerSessionRaw))
    : 5;
  const reqCorrectRaw = Number(src.requiredCorrect);
  const requiredCorrect = Number.isInteger(reqCorrectRaw)
    ? Math.min(questionsPerSession, Math.max(1, reqCorrectRaw))
    : Math.min(4, questionsPerSession);

  return {
    version: 1,
    enabledTypes,
    simonRoundLengths,
    matchPairs: [4, 6, 9, 12].includes(Number(src.matchPairs)) ? Number(src.matchPairs) : 6,
    questionsPerSession,
    requiredCorrect,
    soundEnabled: src.soundEnabled !== false,
    disabledQuestionIds,
    customQuestions,
    override,
    updatedAt: typeof src.updatedAt === "string" ? src.updatedAt : "",
  };
}

async function sha256Hex(input) {
  const data = new TextEncoder().encode(input);
  const digest = await crypto.subtle.digest("SHA-256", data);
  return [...new Uint8Array(digest)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

function timingSafeEqualHex(a, b) {
  if (typeof a !== "string" || typeof b !== "string" || a.length !== b.length || a.length === 0) {
    return false;
  }
  let diff = 0;
  for (let i = 0; i < a.length; i++) {
    diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return diff === 0;
}

function jsonResponse(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
    },
  });
}

function base64ToUint8Array(b64) {
  const bin = atob(b64);
  const bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
  return bytes;
}

function uint8ArrayToBase64(bytes) {
  let bin = "";
  const chunk = 0x8000;
  for (let i = 0; i < bytes.length; i += chunk) {
    bin += String.fromCharCode(...bytes.subarray(i, i + chunk));
  }
  return btoa(bin);
}

function isGeneratedImageKey(key) {
  return typeof key === "string" && /^gen_[a-z0-9]{6,32}$/.test(key);
}

async function serveGeneratedGonzoImage(env, imageKey, origin = "") {
  if (imageKey === "gen_mxxvxh2g0a76dc" && env.ASSETS && origin) {
    const fixedRes = await env.ASSETS.fetch(new Request(`${origin}/gonzo/gonzo_pizza.png`));
    if (fixedRes.ok) {
      const headers = new Headers(fixedRes.headers);
      headers.set("Cache-Control", "no-cache");
      return new Response(fixedRes.body, { status: 200, headers });
    }
  }
  if (!isGeneratedImageKey(imageKey) || !env.TV_QUEST_CONFIG) {
    return jsonResponse({ error: "Not found" }, 404);
  }
  const b64 = await env.TV_QUEST_CONFIG.get(`gonzo_img:${imageKey}`, "text");
  if (!b64) {
    return jsonResponse({ error: "Not found" }, 404);
  }
  const bytes = base64ToUint8Array(b64);
  return new Response(bytes, {
    status: 200,
    headers: {
      "Content-Type": "image/jpeg",
      "Cache-Control": "public, max-age=31536000, immutable",
    },
  });
}

async function handleGenerateGonzo(request, env) {
  try {
    if (request.method !== "POST") {
      return jsonResponse({ error: "Method not allowed" }, 405);
    }
    if (!env.AI || typeof env.AI.run !== "function") {
      return jsonResponse(
        { error: "Workers AI binding (AI) is not attached to this Cloudflare Pages project yet." },
        503
      );
    }
    if (!env.TV_QUEST_CONFIG) {
      return jsonResponse({ error: "KV storage (TV_QUEST_CONFIG) is not configured." }, 503);
    }

    let body;
    try {
      body = await request.json();
    } catch {
      return jsonResponse({ error: "Invalid JSON body" }, 400);
    }

    const name = String(body?.name || "").trim().slice(0, 60);
    const details = String(body?.details || "").trim().slice(0, 160);
    if (!name) {
      return jsonResponse({ error: "Character name is required" }, 400);
    }

    const prompt =
      `Bold 2D cel-shaded cartoon illustration of a white blocky inverted-L shaped character ` +
      `(like a Greek capital Gamma: a tall vertical rectangular white pillar on the left and a ` +
      `horizontal white rectangular bar extending to the right from the top-left corner), ` +
      `styled as "${name}"${details ? `, ${details}` : ""}. ` +
      `Thick clean black cartoon outlines, fun expressive cartoon face on the right end of the horizontal bar, ` +
      `vibrant colors, centered in a square frame on a dark midnight-blue studio spotlight backdrop (#131D38), ` +
      `kid-friendly Saturday-morning cartoon style, NO text, NO words, NO letters, NO name labels.`;

    let aiResult;
    try {
      aiResult = await env.AI.run("@cf/black-forest-labs/flux-1-schnell", {
        prompt,
        steps: 4,
      });
    } catch (err) {
      return jsonResponse({ error: "Workers AI error: " + String(err?.message || err) }, 502);
    }

    let b64 = "";
    if (aiResult && typeof aiResult.image === "string" && aiResult.image.length > 0) {
      b64 = aiResult.image;
    } else if (aiResult instanceof Uint8Array) {
      b64 = uint8ArrayToBase64(aiResult);
    } else if (aiResult instanceof ArrayBuffer) {
      b64 = uint8ArrayToBase64(new Uint8Array(aiResult));
    } else if (aiResult && typeof aiResult.getReader === "function") {
      const ab = await new Response(aiResult).arrayBuffer();
      b64 = uint8ArrayToBase64(new Uint8Array(ab));
    }

    if (!b64) {
      return jsonResponse({ error: "Image generator returned an empty response." }, 502);
    }

    const randBytes = new Uint8Array(3);
    crypto.getRandomValues(randBytes);
    const randHex = [...randBytes].map((b) => b.toString(16).padStart(2, "0")).join("");
    const imageKey = `gen_${Date.now().toString(36)}${randHex}`;
    await env.TV_QUEST_CONFIG.put(`gonzo_img:${imageKey}`, b64);

    return jsonResponse({
      ok: true,
      imageKey,
      previewUrl: `/api/gonzo-image/${imageKey}`,
    });
  } catch (err) {
    return jsonResponse({ error: "Server error: " + String(err?.message || err) }, 500);
  }
}

async function loadConfig(env) {
  if (!env.TV_QUEST_CONFIG) {
    return mergeConfig(DEFAULT_CONFIG);
  }
  const raw = await env.TV_QUEST_CONFIG.get(CONFIG_KEY, "json");
  return mergeConfig(raw || DEFAULT_CONFIG);
}

async function saveConfig(env, body) {
  const merged = mergeConfig(body);
  merged.updatedAt = new Date().toISOString();
  if (env.TV_QUEST_CONFIG) {
    await env.TV_QUEST_CONFIG.put(CONFIG_KEY, JSON.stringify(merged));
  }
  return merged;
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    // Dual-auth MCP (/mcp) & OAuth 2.1 endpoints
    const mcpResponse = await maybeHandleMcpOrOAuth(request, env, {
      loadConfig: () => loadConfig(env),
      saveConfig: (next) => saveConfig(env, next),
      loadCatalog: async () => {
        if (!env.ASSETS) return [];
        const res = await env.ASSETS.fetch(new Request(`${url.origin}/catalog.json`));
        return res.ok ? await res.json() : [];
      },
    });
    if (mcpResponse) {
      return mcpResponse;
    }

    // Device sync endpoint (protected by TV_SYNC_TOKEN_HASH bearer check)
    if (url.pathname === "/api/tv-config") {
      if (request.method !== "GET") {
        return jsonResponse({ error: "Method not allowed" }, 405);
      }
      const expectedHash = (env.TV_SYNC_TOKEN_HASH || "").trim().toLowerCase();
      const auth = request.headers.get("Authorization") || "";
      if (!expectedHash || !auth.startsWith("Bearer ")) {
        return jsonResponse({ error: "Unauthorized" }, 401);
      }
      const token = auth.slice("Bearer ".length).trim();
      const actualHash = await sha256Hex(token);
      if (!timingSafeEqualHex(actualHash, expectedHash)) {
        return jsonResponse({ error: "Unauthorized" }, 401);
      }
      const imageParam = url.searchParams.get("image");
      if (imageParam) {
        return serveGeneratedGonzoImage(env, imageParam.trim(), url.origin);
      }
      const cfg = await loadConfig(env);
      return jsonResponse(cfg, 200);
    }

    // Parent Admin AI Gonzo Generator & Image Serving (protected by Cloudflare Access on whole host)
    if (url.pathname === "/api/generate-gonzo") {
      return handleGenerateGonzo(request, env);
    }
    if (url.pathname.startsWith("/api/gonzo-image/")) {
      if (request.method !== "GET") {
        return jsonResponse({ error: "Method not allowed" }, 405);
      }
      const imageKey = url.pathname.slice("/api/gonzo-image/".length).trim();
      return serveGeneratedGonzoImage(env, imageKey, url.origin);
    }

    // Parent Admin API (protected by Cloudflare Access on whole host)
    if (url.pathname === "/api/config") {
      if (request.method === "GET") {
        const cfg = await loadConfig(env);
        return jsonResponse(cfg, 200);
      }
      if (request.method === "PUT") {
        let body;
        try {
          body = await request.json();
        } catch {
          return jsonResponse({ error: "Invalid JSON body" }, 400);
        }
        const merged = await saveConfig(env, body);
        return jsonResponse(merged, 200);
      }
      return jsonResponse({ error: "Method not allowed" }, 405);
    }

    // Static assets (serve HTML with no-cache so deploys never serve stale index.html)
    const assetResponse = await env.ASSETS.fetch(request);
    const contentType = assetResponse.headers.get("Content-Type") || "";
    if (contentType.includes("text/html")) {
      const headers = new Headers(assetResponse.headers);
      headers.set("Cache-Control", "no-cache");
      return new Response(assetResponse.body, {
        status: assetResponse.status,
        statusText: assetResponse.statusText,
        headers,
      });
    }
    return assetResponse;
  },
};
