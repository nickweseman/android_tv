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
  const coreTypes = [
    ["RIDDLE", et.riddle],
    ["TRIVIA", et.trivia],
    ["SIMON_SAYS", et.simonSays],
    ["MEMORY_MATCH", et.memoryMatch],
    ["GONZO_HUNT", et.gonzoHunt],
  ].filter(([, on]) => on !== false).map(([type]) => type);
  const queueTypes = [
    ["GONZO_BATTLE", et.gonzoBattle],
    ["GONZO_IMPOSTOR", et.gonzoImpostor],
    ["GONZO_LINEUP", et.gonzoLineup],
    ["GONZO_FLASH", et.gonzoFlash],
    ["GONZO_SCRAMBLE", et.gonzoScramble],
  ].filter(([, on]) => on === true).map(([type]) => type);
  const types = [...coreTypes, ...queueTypes];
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

/** Official Gonzos with art, paired with their rarity tier (excludes Bonus). Lower tierRank = rarer. */
export function officialRankedGonzos(tiers) {
  return tiers
    .filter((t) => t.name !== "Bonus")
    .flatMap((t, tierRank) =>
      t.gonzos
        .filter((g) => g.imageKey)
        .map((g) => ({ ...g, tierName: t.name, tierColor: t.color, tierRank }))
    );
}

function groupBy(list, keyFn) {
  const map = new Map();
  for (const item of list) {
    const k = keyFn(item);
    if (!map.has(k)) map.set(k, []);
    map.get(k).push(item);
  }
  return map;
}

/** 1. Gonzo Battle: 2 Gonzos from different rarity tiers face off — pick who is rarer. */
export class GonzoBattle {
  static TARGET_WINS = 8;
  static MAX_MISSES = 3;
  constructor(ranked, rng = Math.random) {
    const byTier = [...groupBy(ranked, (g) => g.tierRank).values()];
    const total = GonzoBattle.TARGET_WINS + GonzoBattle.MAX_MISSES - 1;
    this.matchups = [];
    const seen = new Set();
    let tries = 0;
    while (this.matchups.length < total && tries < 200) {
      tries++;
      const [gA, gB] = shuffle(byTier, rng);
      const a = gA[Math.floor(rng() * gA.length)];
      const b = gB[Math.floor(rng() * gB.length)];
      const key = [a.name, b.name].sort().join("|");
      if (seen.has(key)) continue;
      seen.add(key);
      const [left, right] = rng() < 0.5 ? [a, b] : [b, a];
      const rarerSide = left.tierRank < right.tierRank ? 0 : 1;
      this.matchups.push({ left, right, rarerSide, winner: rarerSide === 0 ? left : right, loser: rarerSide === 0 ? right : left });
    }
    this.wins = 0;
    this.misses = 0;
    this.roundIndex = 0;
    this.roundResolved = false;
  }
  get isOver() {
    return this.wins >= GonzoBattle.TARGET_WINS || this.misses >= GonzoBattle.MAX_MISSES || (this.roundResolved && this.roundIndex >= this.matchups.length - 1);
  }
  get currentMatchup() {
    return this.matchups[Math.min(this.roundIndex, this.matchups.length - 1)];
  }
  pick(side) {
    if ((side !== 0 && side !== 1) || this.isOver || this.roundResolved) return "ignored";
    this.roundResolved = true;
    if (side === this.currentMatchup.rarerSide) {
      this.wins++;
      return this.wins >= GonzoBattle.TARGET_WINS ? "won" : "correct";
    }
    this.misses++;
    return this.misses >= GonzoBattle.MAX_MISSES ? "lost" : "miss";
  }
  advance() {
    if (this.isOver || !this.roundResolved || this.roundIndex >= this.matchups.length - 1) return false;
    this.roundIndex++;
    this.roundResolved = false;
    return true;
  }
}

/** 2. Gonzo Impostor: 3 Gonzos share a rarity tier; spot the 1 odd one out. */
export class GonzoImpostor {
  static TARGET_WINS = 6;
  static MAX_MISSES = 3;
  constructor(ranked, rng = Math.random) {
    const byTier = groupBy(ranked, (g) => g.tierRank);
    const majorityTiers = [...byTier.entries()].filter(([, list]) => list.length >= 3).map(([rank]) => rank);
    this.rounds = [];
    let lastRank = null;
    for (let r = 0; r < GonzoImpostor.TARGET_WINS; r++) {
      const choices = majorityTiers.filter((x) => x !== lastRank);
      const pool = choices.length ? choices : majorityTiers;
      const majRank = pool[Math.floor(rng() * pool.length)];
      lastRank = majRank;
      const majGroup = shuffle(byTier.get(majRank), rng).slice(0, 3);
      const others = ranked.filter((g) => g.tierRank !== majRank);
      const impostor = others[Math.floor(rng() * others.length)];
      const cards = shuffle([...majGroup, impostor], rng);
      this.rounds.push({ cards, impostor, impostorIndex: cards.indexOf(impostor), majorityTierName: majGroup[0].tierName });
    }
    this.wins = 0;
    this.misses = 0;
    this.roundIndex = 0;
    this.roundResolved = false;
    this.eliminated = new Set();
  }
  get isOver() {
    return this.wins >= this.rounds.length || this.misses >= GonzoImpostor.MAX_MISSES;
  }
  get currentRound() {
    return this.rounds[Math.min(this.roundIndex, this.rounds.length - 1)];
  }
  pick(i) {
    if (i < 0 || i > 3 || this.isOver || this.roundResolved || this.eliminated.has(i)) return "ignored";
    if (i === this.currentRound.impostorIndex) {
      this.wins++;
      this.roundResolved = true;
      return this.isOver ? "won" : "found";
    }
    this.eliminated.add(i);
    this.misses++;
    if (this.isOver) {
      this.roundResolved = true;
      return "lost";
    }
    return "miss";
  }
  advance() {
    if (this.isOver || !this.roundResolved || this.roundIndex >= this.rounds.length - 1) return false;
    this.roundIndex++;
    this.roundResolved = false;
    this.eliminated.clear();
    return true;
  }
}

/** 3. Gonzo Lineup: Pick 4 Gonzos from 4 distinct tiers in order from RAREST to MOST COMMON. */
export class GonzoLineup {
  static TARGET_ROUNDS = 4;
  static MAX_MISSES = 4;
  constructor(ranked, rng = Math.random) {
    const byTier = [...groupBy(ranked, (g) => g.tierRank).values()];
    this.rounds = Array.from({ length: GonzoLineup.TARGET_ROUNDS }, () => {
      const cards = shuffle(
        shuffle(byTier, rng).slice(0, 4).map((group) => group[Math.floor(rng() * group.length)]),
        rng
      );
      const sortedIndices = [0, 1, 2, 3].sort((a, b) => cards[a].tierRank - cards[b].tierRank);
      return { cards, sortedIndices };
    });
    this.roundsCleared = 0;
    this.misses = 0;
    this.roundIndex = 0;
    this.roundResolved = false;
    this.placed = [];
  }
  get isOver() {
    return this.roundsCleared >= this.rounds.length || this.misses >= GonzoLineup.MAX_MISSES;
  }
  get currentRound() {
    return this.rounds[Math.min(this.roundIndex, this.rounds.length - 1)];
  }
  placedRankOf(i) {
    const pos = this.placed.indexOf(i);
    return pos >= 0 ? pos + 1 : null;
  }
  pick(i) {
    if (i < 0 || i > 3 || this.isOver || this.roundResolved || this.placed.includes(i)) return "ignored";
    const expected = this.currentRound.sortedIndices[this.placed.length];
    if (i === expected) {
      this.placed.push(i);
      if (this.placed.length === 3) this.placed.push(this.currentRound.sortedIndices[3]);
      if (this.placed.length === 4) {
        this.roundsCleared++;
        this.roundResolved = true;
        return this.isOver ? "won" : "round_cleared";
      }
      return "placed";
    }
    this.misses++;
    if (this.isOver) {
      this.roundResolved = true;
      return "lost";
    }
    return "miss";
  }
  advance() {
    if (this.isOver || !this.roundResolved || this.roundIndex >= this.rounds.length - 1) return false;
    this.roundIndex++;
    this.roundResolved = false;
    this.placed = [];
    return true;
  }
}

/** 4. Gonzo Flash: Study the squad, then catch which Gonzo vanished! */
export class GonzoFlash {
  static SQUAD_SIZES = [4, 5, 5, 6, 6];
  static MAX_MISSES = 3;
  constructor(gonzos, rng = Math.random) {
    const usedVanished = new Set();
    this.rounds = GonzoFlash.SQUAD_SIZES.map((size) => {
      const squad = shuffle(gonzos, rng).slice(0, size);
      const vanished = squad.find((g) => !usedVanished.has(g.name)) || squad[0];
      usedVanished.add(vanished.name);
      const remaining = shuffle(squad.filter((g) => g !== vanished), rng);
      const decoys = shuffle(gonzos.filter((g) => !squad.includes(g)), rng).slice(0, 3);
      const choices = shuffle([vanished, ...decoys], rng);
      return { squad, vanished, remaining, choices, correctChoiceIndex: choices.indexOf(vanished) };
    });
    this.roundsCleared = 0;
    this.misses = 0;
    this.roundIndex = 0;
    this.studying = true;
    this.roundResolved = false;
    this.eliminated = new Set();
  }
  get isOver() {
    return this.roundsCleared >= this.rounds.length || this.misses >= GonzoFlash.MAX_MISSES;
  }
  get currentRound() {
    return this.rounds[Math.min(this.roundIndex, this.rounds.length - 1)];
  }
  startGuessing() {
    if (!this.isOver) this.studying = false;
  }
  pick(i) {
    if (this.studying || this.isOver || this.roundResolved || i < 0 || i > 3 || this.eliminated.has(i)) return "ignored";
    if (i === this.currentRound.correctChoiceIndex) {
      this.roundsCleared++;
      this.roundResolved = true;
      return this.isOver ? "won" : "found";
    }
    this.eliminated.add(i);
    this.misses++;
    if (this.isOver) {
      this.roundResolved = true;
      return "lost";
    }
    return "miss";
  }
  advance() {
    if (this.isOver || !this.roundResolved || this.roundIndex >= this.rounds.length - 1) return false;
    this.roundIndex++;
    this.roundResolved = false;
    this.studying = true;
    this.eliminated.clear();
    return true;
  }
}

/** 5. Gonzo Scramble: Pick scrambled letter tiles in order to spell the Gonzo's name! */
export class GonzoScramble {
  static TARGET_WORDS = 5;
  static MAX_MISSES = 6;
  static extractTarget(gonzo) {
    const suffix = gonzo.name.endsWith(" Gonzo") ? " GONZO" : "";
    const raw = (suffix ? gonzo.name.slice(0, -" Gonzo".length) : gonzo.name).toUpperCase();
    if (raw.length < 3 || !/^[A-Z]+$/.test(raw)) return null;
    return { word: raw, suffix };
  }
  static scrambleLetters(word, rng = Math.random) {
    const letters = [...word];
    if (new Set(letters).size <= 1) return letters;
    let out = shuffle(letters, rng);
    for (let t = 0; t < 20 && out.join("") === word; t++) out = shuffle(letters, rng);
    return out;
  }
  constructor(gonzos, rng = Math.random) {
    const eligible = gonzos
      .map((gonzo) => {
        const target = GonzoScramble.extractTarget(gonzo);
        return target ? { gonzo, ...target } : null;
      })
      .filter(Boolean);
    this.words = shuffle(eligible, rng)
      .slice(0, GonzoScramble.TARGET_WORDS)
      .map((item) => ({ ...item, tiles: GonzoScramble.scrambleLetters(item.word, rng) }));
    this.wordsSolved = 0;
    this.misses = 0;
    this.roundIndex = 0;
    this.progress = 0;
    this.roundResolved = false;
    this.usedTiles = new Set();
  }
  get isOver() {
    return this.wordsSolved >= this.words.length || this.misses >= GonzoScramble.MAX_MISSES;
  }
  get currentWord() {
    return this.words[Math.min(this.roundIndex, this.words.length - 1)];
  }
  get nextLetter() {
    const w = this.currentWord.word;
    return w[Math.min(this.progress, w.length - 1)];
  }
  displayTemplate() {
    const w = this.currentWord.word;
    return [...w].map((ch, idx) => (idx < this.progress ? ch : "_")).join(" ") + this.currentWord.suffix;
  }
  pickTile(i) {
    if (this.isOver || this.roundResolved || i < 0 || i >= this.currentWord.tiles.length || this.usedTiles.has(i)) return "ignored";
    if (this.currentWord.tiles[i] === this.currentWord.word[this.progress]) {
      this.usedTiles.add(i);
      this.progress++;
      if (this.progress === this.currentWord.word.length) {
        this.wordsSolved++;
        this.roundResolved = true;
        return this.isOver ? "won" : "word_solved";
      }
      return "correct_letter";
    }
    this.misses++;
    if (this.isOver) {
      this.roundResolved = true;
      return "lost";
    }
    return "miss";
  }
  advance() {
    if (this.isOver || !this.roundResolved || this.roundIndex >= this.words.length - 1) return false;
    this.roundIndex++;
    this.roundResolved = false;
    this.progress = 0;
    this.usedTiles.clear();
    return true;
  }
}
