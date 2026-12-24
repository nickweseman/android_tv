const CONFIG_KEY = "config_v1";
const MAX_AI_QUESTIONS = 250;
const BATCH_SIZE = 10; // 5 riddles + 5 trivia per weekly run

function normalizePrompt(p) {
  return String(p || "")
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, " ")
    .trim();
}

function validateQuestion(raw, existingPrompts, index) {
  if (!raw || typeof raw !== "object") return null;
  const type = String(raw.type || "").toUpperCase() === "TRIVIA" ? "TRIVIA" : "RIDDLE";
  const prompt = String(raw.prompt || "").trim();
  const norm = normalizePrompt(prompt);
  if (prompt.length < 12 || prompt.length > 220 || existingPrompts.has(norm)) return null;

  const choices = Array.isArray(raw.choices)
    ? raw.choices.slice(0, 4).map((c) => String(c || "").trim())
    : [];
  if (choices.length !== 4 || choices.some((c) => !c || c.length > 60)) return null;
  if (new Set(choices.map((c) => c.toLowerCase())).size !== 4) return null;

  const correctIndex = Number(raw.correctIndex);
  if (!Number.isInteger(correctIndex) || correctIndex < 0 || correctIndex > 3) return null;

  const hint = String(raw.hint || "Think carefully!").trim().slice(0, 140) || "Think carefully!";
  const funFact =
    String(raw.funFact || "Great job solving this challenge!").trim().slice(0, 180) ||
    "Great job solving this challenge!";
  const category = String(raw.category || (type === "RIDDLE" ? "AI Riddle" : "AI Trivia"))
    .trim()
    .slice(0, 32);

  existingPrompts.add(norm);
  return {
    id: `ai_${Date.now().toString(36)}_${index}`,
    type,
    category,
    prompt,
    choices,
    correctIndex,
    hint,
    funFact,
    enabled: true,
  };
}

function extractJsonArray(text) {
  if (typeof text !== "string") return [];
  const start = text.indexOf("[");
  const end = text.lastIndexOf("]");
  if (start === -1 || end <= start) return [];
  try {
    const parsed = JSON.parse(text.slice(start, end + 1));
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

export async function generateAndAppendQuestions(env) {
  if (!env.TV_QUEST_CONFIG || !env.AI) {
    throw new Error("Missing TV_QUEST_CONFIG KV or AI binding");
  }

  const stored = (await env.TV_QUEST_CONFIG.get(CONFIG_KEY, "json")) || {};
  const customQuestions = Array.isArray(stored.customQuestions) ? stored.customQuestions : [];
  const existingAiCount = customQuestions.filter((q) => String(q.id || "").startsWith("ai_")).length;

  if (existingAiCount >= MAX_AI_QUESTIONS) {
    console.log(JSON.stringify({ event: "skip_cap_reached", existingAiCount, cap: MAX_AI_QUESTIONS }));
    return { added: 0, existingAiCount, skipped: true };
  }

  const existingPrompts = new Set(customQuestions.map((q) => normalizePrompt(q.prompt)));
  const recentSample = customQuestions
    .slice(0, 15)
    .map((q) => q.prompt)
    .join(" | ");

  const systemPrompt =
    "You create fun, family-safe multiple-choice riddles and trivia questions for kids ages 7 to 10. " +
    "Return ONLY a valid JSON array of objects with NO markdown fences and NO extra text. " +
    "Each object must have: type ('RIDDLE' or 'TRIVIA'), category (short 1-2 word topic), prompt, " +
    "choices (array of exactly 4 distinct short strings), correctIndex (integer 0-3), hint (short clue), funFact (1 short kid-friendly sentence).";

  const userPrompt =
    `Generate ${BATCH_SIZE} brand-new, clever questions (5 RIDDLE and 5 TRIVIA) for ages 7-10 covering animals, space, dinosaurs, science, sports, geography, and word play. ` +
    "Make sure every answer is 100% factually accurate and unambiguous. " +
    (recentSample ? `Do NOT repeat any of these recent topics/prompts: ${recentSample}` : "");

  const aiResult = await env.AI.run("@cf/meta/llama-3.1-8b-instruct", {
    messages: [
      { role: "system", content: systemPrompt },
      { role: "user", content: userPrompt },
    ],
    max_tokens: 2048,
    temperature: 0.85,
  });

  const rawText = typeof aiResult === "string" ? aiResult : aiResult?.response || "";
  const candidates = extractJsonArray(rawText);
  const validNew = [];
  for (let i = 0; i < candidates.length; i++) {
    const validated = validateQuestion(candidates[i], existingPrompts, i);
    if (validated) validNew.push(validated);
  }

  if (validNew.length > 0) {
    const nextConfig = {
      ...stored,
      version: 1,
      enabledTypes: stored.enabledTypes || { riddle: true, trivia: true, simonSays: true },
      simonRoundLengths: stored.simonRoundLengths || [3, 4, 5],
      questionsPerSession: stored.questionsPerSession || 5,
      requiredCorrect: stored.requiredCorrect || 4,
      soundEnabled: stored.soundEnabled !== false,
      disabledQuestionIds: stored.disabledQuestionIds || [],
      customQuestions: [...validNew, ...customQuestions],
      override: stored.override || { mode: "none", date: "", forceType: "", forceQuestionId: "", updatedAt: "" },
      updatedAt: new Date().toISOString(),
    };
    await env.TV_QUEST_CONFIG.put(CONFIG_KEY, JSON.stringify(nextConfig));
  }

  console.log(
    JSON.stringify({
      event: "questions_generated",
      candidates: candidates.length,
      added: validNew.length,
      totalCustom: customQuestions.length + validNew.length,
    })
  );
  return { added: validNew.length, totalCustom: customQuestions.length + validNew.length };
}

export default {
  async scheduled(controller, env, ctx) {
    ctx.waitUntil(generateAndAppendQuestions(env));
  },

  async fetch() {
    return new Response(JSON.stringify({ service: "tv-quest-question-generator", schedule: "0 9 * * 0" }), {
      headers: { "Content-Type": "application/json; charset=utf-8" },
    });
  },
};
