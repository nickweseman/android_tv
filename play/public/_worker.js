// Browser TV Quest. Reads the parent settings but can never change them.
const CONFIG_KEY = "config_v1";
const GAME_FIELDS = [
  "enabledTypes",
  "simonRoundLengths",
  "matchPairs",
  "questionsPerSession",
  "requiredCorrect",
  "disabledQuestionIds",
  "customQuestions",
  "override",
];

const json = (data, status = 200) =>
  new Response(JSON.stringify(data), {
    status,
    headers: { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store" },
  });

export default {
  async fetch(request, env) {
    const { pathname } = new URL(request.url);
    if (request.method !== "GET" && request.method !== "HEAD") return json({ error: "Method not allowed" }, 405);

    if (pathname === "/api/settings") {
      const cfg = (await env.TV_QUEST_CONFIG?.get(CONFIG_KEY, "json")) || {};
      return json(Object.fromEntries(GAME_FIELDS.filter((k) => k in cfg).map((k) => [k, cfg[k]])));
    }

    const image = /^\/api\/gonzo-image\/(gen_[a-z0-9]{6,32})$/.exec(pathname);
    if (image) {
      const b64 = await env.TV_QUEST_CONFIG?.get(`gonzo_img:${image[1]}`, "text");
      if (!b64) return json({ error: "Not found" }, 404);
      return new Response(Uint8Array.from(atob(b64), (c) => c.charCodeAt(0)), {
        headers: { "Content-Type": "image/jpeg", "Cache-Control": "private, max-age=31536000, immutable" },
      });
    }
    if (pathname.startsWith("/api/")) return json({ error: "Not found" }, 404);

    const res = await env.ASSETS.fetch(request);
    if (pathname.startsWith("/gonzo/")) return res;
    // Revalidate pages and scripts so a deploy never mixes old and new files
    const headers = new Headers(res.headers);
    headers.set("Cache-Control", "no-cache");
    return new Response(res.body, { status: res.status, statusText: res.statusText, headers });
  },
};
