// Game rules for the browser version. Mirrors the Kotlin engine in the TV app.
export const DIRECTIONS = ["UP", "RIGHT", "DOWN", "LEFT"];
export const SIMON_ROUNDS = 3;
export const SIMON_ROUNDS_TO_PASS = 2;

const intIn = (v, min, max, fallback) => (Number.isInteger(v) ? Math.min(max, Math.max(min, v)) : fallback);

export function normalizeSimonLengths(raw) {
  const out = (Array.isArray(raw) ? raw : []).filter((n) => Number.isInteger(n) && n >= 2 && n <= 12).slice(0, SIMON_ROUNDS);
  if (!out.length) return [3, 4, 5];
  while (out.length < SIMON_ROUNDS) out.push(Math.min(out.at(-1) + 1, 12));
  return out;
}

export function normalizeSettings(raw = {}) {
  const et = raw.enabledTypes || {};
  const types = [
    ["RIDDLE", et.riddle],
    ["TRIVIA", et.trivia],
    ["SIMON_SAYS", et.simonSays],
    ["MEMORY_MATCH", et.memoryMatch],
    ["GONZO_HUNT", et.gonzoHunt],
  ].filter(([, on]) => on !== false).map(([type]) => type);
  const questionsPerSession = intIn(raw.questionsPerSession, 1, 10, 5);
  return {
    types: types.length ? types : ["RIDDLE"],
    simonRoundLengths: normalizeSimonLengths(raw.simonRoundLengths),
    matchPairs: [4, 6, 9, 12].includes(raw.matchPairs) ? raw.matchPairs : 6,
    questionsPerSession,
    requiredCorrect: intIn(raw.requiredCorrect, 1, questionsPerSession, Math.min(4, questionsPerSession)),
    disabledQuestionIds: new Set(raw.disabledQuestionIds || []),
    customQuestions: (raw.customQuestions || []).filter(
      (q) => q.enabled !== false && q.id && q.prompt && q.choices?.length === 4 && q.choices[q.correctIndex]
    ),
    override: raw.override || {},
  };
}

export function localIsoDate(d = new Date()) {
  const pad = (n) => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}
const epochDay = (iso) => Date.parse(`${iso}T00:00:00Z`) / 86_400_000;

export function dailyChallenge(iso, settings) {
  const ov = settings.override;
  if (ov.mode === "force_challenge" && ov.date === iso && ov.forceType) {
    return { type: ov.forceType, questionId: ov.forceQuestionId || "" };
  }
  return { type: settings.types[epochDay(iso) % settings.types.length], questionId: "" };
}

/** Streak after solving on `iso`. A second solve on the same day changes nothing. */
export function recordSolve(progress, iso) {
  if (progress.lastSolved === iso) return progress;
  const consecutive = progress.lastSolved && epochDay(iso) - epochDay(progress.lastSolved) === 1;
  return { ...progress, lastSolved: iso, streak: consecutive ? progress.streak + 1 : 1, total: (progress.total || 0) + 1 };
}

export function streakOn(progress, iso) {
  return progress.lastSolved && epochDay(iso) - epochDay(progress.lastSolved) <= 1 ? progress.streak : 0;
}

export function shuffle(list, rng = Math.random) {
  const out = [...list];
  for (let i = out.length - 1; i > 0; i--) {
    const j = Math.floor(rng() * (i + 1));
    [out[i], out[j]] = [out[j], out[i]];
  }
  return out;
}

export function questionPool(type, questions, settings) {
  const builtIn = questions.filter((q) => q.type === type);
  const pool = [
    ...builtIn.filter((q) => !settings.disabledQuestionIds.has(q.id)),
    ...settings.customQuestions.filter((q) => q.type === type),
  ];
  return pool.length ? pool : builtIn;
}

/** Unseen questions first. Once a pool runs dry its history resets. Returns the updated seen list too. */
export function pickUnseen(pool, count, seen, pinnedId = "", rng = Math.random) {
  const pinned = pool.filter((q) => q.id === pinnedId);
  const rest = pool.filter((q) => q.id !== pinnedId);
  const seenSet = new Set(seen);
  const fresh = shuffle(rest.filter((q) => !seenSet.has(q.id)), rng);
  let picked = [...pinned, ...fresh].slice(0, count);
  let nextSeen = seen;
  if (picked.length < count) {
    const poolIds = new Set(pool.map((q) => q.id));
    nextSeen = seen.filter((id) => !poolIds.has(id));
    picked = [...picked, ...shuffle(rest.filter((q) => seenSet.has(q.id)), rng)].slice(0, count);
  }
  return { picked, seen: nextSeen };
}

export function simonRounds(lengths, rng = Math.random) {
  return normalizeSimonLengths(lengths).map((length) => {
    const steps = [];
    while (steps.length < length) {
      const next = DIRECTIONS[Math.floor(rng() * 4)];
      if (steps.at(-1) === next && steps.at(-2) === next) continue;
      steps.push(next);
    }
    return steps;
  });
}

/** Riddle/trivia sessions swap one question for a full 3-round Simon Says game. Gonzo stays pure quiz. */
export function buildSession(type, questions, settings, seen, pinnedId = "", rng = Math.random) {
  const pool = questionPool(type, questions, settings);
  const gonzo = type === "GONZO";
  const size = Math.min(gonzo ? 6 : settings.questionsPerSession, pool.length);
  const withSimon = !gonzo && size > 1 && settings.types.includes("SIMON_SAYS");
  const { picked, seen: nextSeen } = pickUnseen(pool, withSimon ? size - 1 : size, seen, pinnedId, rng);
  const items = picked.map((question) => ({ kind: "question", question }));
  if (withSimon) {
    const first = pinnedId ? 1 : 0;
    const slot = first + Math.floor(rng() * (items.length + 1 - first));
    items.splice(slot, 0, { kind: "simon", rounds: simonRounds(settings.simonRoundLengths, rng) });
  }
  return { type, items, required: Math.min(gonzo ? 4 : settings.requiredCorrect, items.length), results: [], answers: [], seen: nextSeen };
}

/** Gonzo Hunt: every Gonzo picture is on the board. Find the named ones before running out of misses. */
export class GonzoHunt {
  static MAX_MISSES = 5;
  constructor(gonzos, rng = Math.random) {
    this.board = shuffle(gonzos, rng);
    this.targets = shuffle(gonzos, rng).slice(0, 10);
    this.found = 0;
    this.misses = 0;
  }
  get isOver() {
    return this.found === this.targets.length || this.misses >= GonzoHunt.MAX_MISSES;
  }
  get target() {
    return this.targets[Math.min(this.found, this.targets.length - 1)];
  }
  /** Returns "ignored" | "found" | "won" | "miss" | "lost". */
  pick(i) {
    const gonzo = this.board[i];
    if (this.isOver || this.targets.slice(0, this.found).includes(gonzo)) return "ignored";
    if (gonzo === this.target) {
      this.found++;
      return this.isOver ? "won" : "found";
    }
    this.misses++;
    return this.isOver ? "lost" : "miss";
  }
}

export function dealCards(pairs, keys, rng = Math.random) {
  const picked = shuffle(keys, rng).slice(0, pairs);
  return shuffle([...picked, ...picked], rng);
}

export class MemoryMatch {
  constructor(cards) {
    this.cards = cards;
    this.totalPairs = cards.length / 2;
    this.maxMisses = this.totalPairs * 2;
    this.pairsFound = 0;
    this.misses = 0;
    this.matched = new Set();
    this.first = null;
    this.shownMiss = [];
  }
  get isOver() {
    return this.pairsFound === this.totalPairs || this.misses >= this.maxMisses;
  }
  isFaceUp(i) {
    return this.matched.has(i) || this.first === i || this.shownMiss.includes(i);
  }
  /** Returns "ignored" | "first" | "pair" | "miss". A miss stays up until hideMiss(). */
  flip(i) {
    if (this.isOver || this.shownMiss.length || this.isFaceUp(i)) return "ignored";
    if (this.first === null) {
      this.first = i;
      return "first";
    }
    const first = this.first;
    this.first = null;
    if (this.cards[first] === this.cards[i]) {
      this.matched.add(first).add(i);
      this.pairsFound++;
      return "pair";
    }
    this.misses++;
    this.shownMiss = [first, i];
    return "miss";
  }
  hideMiss() {
    this.shownMiss = [];
  }
}
