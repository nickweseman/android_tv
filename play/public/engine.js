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
    ["RIDDLE", et.riddle, true],
    ["TRIVIA", et.trivia, true],
    ["SIMON_SAYS", et.simonSays, true],
    ["MEMORY_MATCH", et.memoryMatch, true],
    ["GONZO_HUNT", et.gonzoHunt, true],
    ["GONZO_BATTLE", et.gonzoBattle, true],
    ["GONZO_IMPOSTOR", et.gonzoImpostor, true],
    ["GONZO_LINEUP", et.gonzoLineup, true],
    ["GONZO_FLASH", et.gonzoFlash, true],
    ["GONZO_SCRAMBLE", et.gonzoScramble, true],
    ["GONZO_ZOOM", et.gonzoZoom, true],
    ["GONZO_BOP", et.gonzoBop, true],
    ["GONZO_SHUFFLE", et.gonzoShuffle, true],
    ["GONZO_PUZZLE", et.gonzoPuzzle, true],
    ["GONZO_MAZE", et.gonzoMaze, true],
    ["GONZO_CATCH", et.gonzoCatch, false],
    ["GONZO_TWIN", et.gonzoTwin, false],
    ["GONZO_CODE", et.gonzoCode, false],
    ["GONZO_TRAIL", et.gonzoTrail, false],
    ["GONZO_SPIN", et.gonzoSpin, false],
  ].filter(([, on, def]) => (def ? on !== false : on === true)).map(([type]) => type);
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

/** Shared round flow for Zoom and Shuffle: right answers clear a round, wrong ones cross a choice out. */
class RoundGame {
  constructor(rounds, maxMisses) {
    this.rounds = rounds;
    this.maxMisses = maxMisses;
    this.roundsCleared = 0;
    this.misses = 0;
    this.roundIndex = 0;
    this.roundResolved = false;
    this.eliminated = new Set();
  }
  get isOver() {
    return this.roundsCleared >= this.rounds.length || this.misses >= this.maxMisses;
  }
  get currentRound() {
    return this.rounds[this.roundIndex];
  }
  /** Returns "ignored" | "found" | "won" | "miss" | "lost". */
  answer(i, correct, count) {
    if (this.isOver || this.roundResolved || !(i >= 0 && i < count) || this.eliminated.has(i)) return "ignored";
    if (i === correct) {
      this.roundsCleared++;
      this.roundResolved = true;
      return this.isOver ? "won" : "found";
    }
    this.eliminated.add(i);
    this.misses++;
    this.roundResolved = this.isOver;
    return this.isOver ? "lost" : "miss";
  }
  advance() {
    if (this.isOver || !this.roundResolved) return false;
    this.roundIndex++;
    this.roundResolved = false;
    this.eliminated.clear();
    return true;
  }
}

/** 6. Gonzo Zoom: name the Gonzo from a super close-up. Wrong picks (and the free button) zoom out. */
export class GonzoZoom extends RoundGame {
  static TARGET_ROUNDS = 6;
  static MAX_MISSES = 4;
  static ZOOMS = [3.6, 2.4, 1.6];
  constructor(gonzos, rng = Math.random) {
    const rounds = shuffle(gonzos, rng).slice(0, GonzoZoom.TARGET_ROUNDS).map((gonzo) => {
      const decoys = shuffle(gonzos.filter((g) => g !== gonzo), rng).slice(0, 3);
      const choices = shuffle([gonzo, ...decoys], rng);
      // Aim near the middle of the picture, where the Gonzo is
      return { gonzo, choices, correctIndex: choices.indexOf(gonzo), focusX: 0.42 + rng() * 0.16, focusY: 0.42 + rng() * 0.16 };
    });
    super(rounds, GonzoZoom.MAX_MISSES);
    this.zoomLevel = 0;
  }
  get zoom() {
    return this.roundResolved ? 1 : GonzoZoom.ZOOMS[this.zoomLevel];
  }
  zoomOut() {
    if (this.roundResolved || this.zoomLevel >= GonzoZoom.ZOOMS.length - 1) return false;
    this.zoomLevel++;
    return true;
  }
  pick(i) {
    const result = this.answer(i, this.currentRound.correctIndex, 4);
    if (result === "miss") this.zoomOut();
    return result;
  }
  advance() {
    if (!super.advance()) return false;
    this.zoomLevel = 0;
    return true;
  }
}

/** 7. Gonzo Bop: press the arrow a Gonzo pops up at before he ducks. Leave Evil Gonzo alone! */
export class GonzoBop {
  static TARGET_BOPS = 15;
  static MAX_MISSES = 5;
  static TRAP_KEY = "gonzo_evil";
  constructor(gonzos, rng = Math.random) {
    this.rng = rng;
    this.trap = gonzos.find((g) => g.imageKey === GonzoBop.TRAP_KEY);
    this.friends = gonzos.filter((g) => g !== this.trap);
    this.bops = 0;
    this.misses = 0;
    this.pop = null; // { dir, gonzo, trap } while someone is up
    this.last = null;
  }
  get isOver() {
    return this.bops >= GonzoBop.TARGET_BOPS || this.misses >= GonzoBop.MAX_MISSES;
  }
  /** How long the next Gonzo stays up. Speeds up with every bop. */
  get popMs() {
    return Math.max(1200, 2200 - this.bops * 75);
  }
  nextPop() {
    if (this.isOver || this.pop) return this.pop;
    const dirs = DIRECTIONS.filter((d) => d !== this.last?.dir);
    const dir = dirs[Math.floor(this.rng() * dirs.length)];
    const trap = Boolean(this.trap && this.last && !this.last.trap && this.rng() < 0.25);
    const gonzo = trap ? this.trap : this.friends[Math.floor(this.rng() * this.friends.length)];
    this.pop = this.last = { dir, gonzo, trap };
    return this.pop;
  }
  miss(result) {
    this.misses++;
    return this.isOver ? "lost" : result;
  }
  /** Returns "ignored" | "bopped" | "won" | "wrong_way" | "trapped" | "lost". */
  press(dir) {
    const pop = this.pop;
    if (!pop) return "ignored";
    this.pop = null;
    if (pop.dir !== dir) return this.miss("wrong_way");
    if (pop.trap) return this.miss("trapped");
    this.bops++;
    return this.isOver ? "won" : "bopped";
  }
  /** Time ran out. Returns "ignored" | "dodged" (Evil Gonzo left alone) | "escaped" | "lost". */
  duck() {
    const pop = this.pop;
    if (!pop) return "ignored";
    this.pop = null;
    return pop.trap ? "dodged" : this.miss("escaped");
  }
}

/** 8. Gonzo Shuffle: a Gonzo hides in a box, the boxes swap around, then pick his box. */
export class GonzoShuffle extends RoundGame {
  static MAX_MISSES = 3;
  static LEVELS = [
    { boxes: 3, swaps: 4, swapMs: 700 },
    { boxes: 3, swaps: 5, swapMs: 600 },
    { boxes: 4, swaps: 5, swapMs: 560 },
    { boxes: 4, swaps: 6, swapMs: 500 },
    { boxes: 5, swaps: 7, swapMs: 460 },
  ];
  constructor(gonzos, rng = Math.random) {
    const hiders = shuffle(gonzos, rng);
    super(GonzoShuffle.LEVELS.map(({ boxes, swaps: count, swapMs }, r) => {
      const slots = Array.from({ length: boxes }, (_, i) => i);
      const start = Math.floor(rng() * boxes);
      const swaps = [];
      let at = start;
      for (let s = 0; s < count; s++) {
        // Every other swap moves the hidden Gonzo, so watching always matters
        let pair;
        do {
          pair = s % 2 === 0 ? [at, shuffle(slots.filter((x) => x !== at), rng)[0]] : shuffle(slots, rng).slice(0, 2);
          pair.sort((a, b) => a - b);
        } while (s > 0 && pair.join() === swaps[s - 1].join());
        swaps.push(pair);
        if (pair.includes(at)) at = pair[0] === at ? pair[1] : pair[0];
      }
      return { gonzo: hiders[r], boxes, start, swaps, end: at, swapMs };
    }), GonzoShuffle.MAX_MISSES);
    this.watching = true;
  }
  startGuessing() {
    this.watching = false;
  }
  pick(slot) {
    return this.watching ? "ignored" : this.answer(slot, this.currentRound.end, this.currentRound.boxes);
  }
  advance() {
    if (!super.advance()) return false;
    this.watching = true;
    return true;
  }
}

/** 9. Gonzo Puzzle: swap picture pieces until the Gonzo is whole. Pieces in the right place lock. No way to lose. */
export class GonzoPuzzle {
  static PUZZLES = 2;
  static SIZE = 3;
  constructor(gonzos, rng = Math.random) {
    const count = GonzoPuzzle.SIZE ** 2;
    const solved = Array.from({ length: count }, (_, i) => i);
    this.puzzles = shuffle(gonzos, rng).slice(0, GonzoPuzzle.PUZZLES).map((gonzo) => {
      // Start with every piece out of place
      let pieces = shuffle(solved, rng);
      for (let t = 0; t < 50 && pieces.some((p, i) => p === i); t++) pieces = shuffle(solved, rng);
      if (pieces.some((p, i) => p === i)) pieces = solved.map((i) => (i + 1) % count);
      return { gonzo, pieces };
    });
    this.puzzleIndex = 0;
    this.swaps = 0;
    this.selected = null;
  }
  get current() {
    return this.puzzles[this.puzzleIndex];
  }
  isLocked(i) {
    return this.current.pieces[i] === i;
  }
  get isSolved() {
    return this.current.pieces.every((p, i) => p === i);
  }
  get isOver() {
    return this.isSolved && this.puzzleIndex === this.puzzles.length - 1;
  }
  /** Returns "ignored" | "selected" | "unselected" | "swapped" | "locked" | "solved" | "won". */
  pick(i) {
    const { pieces } = this.current;
    if (!(i >= 0 && i < pieces.length) || this.isLocked(i)) return "ignored";
    if (this.selected === null) {
      this.selected = i;
      return "selected";
    }
    const first = this.selected;
    this.selected = null;
    if (first === i) return "unselected";
    [pieces[first], pieces[i]] = [pieces[i], pieces[first]];
    this.swaps++;
    if (this.isSolved) return this.isOver ? "won" : "solved";
    return this.isLocked(first) || this.isLocked(i) ? "locked" : "swapped";
  }
  advance() {
    if (!this.isSolved || this.isOver) return false;
    this.puzzleIndex++;
    return true;
  }
}

/** 10. Gonzo Maze: steer a hungry Gonzo to the pizza through 3 growing mazes. No way to lose. */
export class GonzoMaze {
  static SIZES = [[7, 4], [9, 5], [11, 6]];
  static HINT_STEPS = 5;
  static GOAL_KEY = "gonzo_pizza";
  constructor(gonzos, rng = Math.random) {
    const heroes = shuffle(gonzos.filter((g) => g.imageKey !== GonzoMaze.GOAL_KEY), rng);
    this.mazes = GonzoMaze.SIZES.map(([cols, rows], i) => GonzoMaze.carve(heroes[i], cols, rows, rng));
    this.mazeIndex = 0;
    this.at = 0;
    this.steps = 0;
  }
  static neighbor(cell, dir, cols, rows) {
    const x = (cell % cols) + (dir === "RIGHT") - (dir === "LEFT");
    const y = Math.floor(cell / cols) + (dir === "DOWN") - (dir === "UP");
    return x >= 0 && x < cols && y >= 0 && y < rows ? y * cols + x : -1;
  }
  static carve(hero, cols, rows, rng) {
    const open = Array.from({ length: cols * rows }, () => new Set());
    const depth = new Map([[0, 0]]);
    const stack = [0];
    while (stack.length) {
      const cell = stack.at(-1);
      const dir = shuffle(DIRECTIONS, rng).find((d) => {
        const n = GonzoMaze.neighbor(cell, d, cols, rows);
        return n >= 0 && !depth.has(n);
      });
      if (!dir) {
        stack.pop();
        continue;
      }
      const next = GonzoMaze.neighbor(cell, dir, cols, rows);
      open[cell].add(dir);
      open[next].add(DIRECTIONS[(DIRECTIONS.indexOf(dir) + 2) % 4]);
      depth.set(next, depth.get(cell) + 1);
      stack.push(next);
    }
    // The pizza goes in the cell with the longest walk
    const goal = [...depth.keys()].reduce((a, b) => (depth.get(b) > depth.get(a) ? b : a));
    return { hero, cols, rows, open, goal };
  }
  get current() {
    return this.mazes[this.mazeIndex];
  }
  get isSolved() {
    return this.at === this.current.goal;
  }
  get isOver() {
    return this.isSolved && this.mazeIndex === this.mazes.length - 1;
  }
  /** Returns "ignored" | "moved" | "wall" | "solved" | "won". */
  move(dir) {
    if (this.isSolved) return "ignored";
    const { open, cols, rows } = this.current;
    if (!open[this.at].has(dir)) return "wall";
    this.at = GonzoMaze.neighbor(this.at, dir, cols, rows);
    this.steps++;
    if (!this.isSolved) return "moved";
    return this.isOver ? "won" : "solved";
  }
  /** The next few cells on the way to the pizza. */
  hint() {
    const { open, cols, rows, goal } = this.current;
    const cameFrom = new Map([[this.at, -1]]);
    const queue = [this.at];
    for (const cell of queue) {
      for (const dir of open[cell]) {
        const n = GonzoMaze.neighbor(cell, dir, cols, rows);
        if (!cameFrom.has(n)) {
          cameFrom.set(n, cell);
          queue.push(n);
        }
      }
    }
    const path = [];
    for (let c = goal; c !== this.at; c = cameFrom.get(c)) path.unshift(c);
    return path.slice(0, GonzoMaze.HINT_STEPS);
  }
  advance() {
    if (!this.isSolved || this.isOver) return false;
    this.mazeIndex++;
    this.at = 0;
    return true;
  }
}

/** 11. Gonzo Catch: slide across 5 lanes to catch friendly Gonzos, dodge Evil Gonzo. */
export class GonzoCatch {
  static LANES = 5;
  static CATCH_ROW = 4;
  static TARGET_CATCHES = 12;
  static MAX_MISSES = 5;
  static SPAWN_EVERY = 2;
  static MAX_ACTIVE = 3;
  static TRAP_KEY = "gonzo_evil";
  constructor(gonzos, rng = Math.random) {
    this.rng = rng;
    this.trap = gonzos.find((g) => g.imageKey === GonzoCatch.TRAP_KEY);
    this.friends = gonzos.filter((g) => g !== this.trap);
    this.catcherLane = Math.floor(GonzoCatch.LANES / 2);
    this.catches = 0;
    this.misses = 0;
    this.items = [];
    this.nextId = 1;
    this.tickCount = 0;
    this.lastSpawnLane = -1;
    this.lastWasTrap = false;
  }
  get isOver() {
    return this.catches >= GonzoCatch.TARGET_CATCHES || this.misses >= GonzoCatch.MAX_MISSES;
  }
  get tickMs() {
    return Math.max(440, 640 - this.catches * 16);
  }
  move(dir) {
    if (this.isOver) return false;
    if (dir === "LEFT") return this.moveToLane(Math.max(0, this.catcherLane - 1));
    if (dir === "RIGHT") return this.moveToLane(Math.min(GonzoCatch.LANES - 1, this.catcherLane + 1));
    return false;
  }
  moveToLane(lane) {
    if (this.isOver || lane < 0 || lane >= GonzoCatch.LANES || lane === this.catcherLane) return false;
    this.catcherLane = lane;
    return true;
  }
  step() {
    if (this.isOver) return { events: [], spawned: null };
    const events = [];
    const remaining = [];
    for (const item of this.items) {
      const nextRow = item.row + 1;
      if (nextRow >= GonzoCatch.CATCH_ROW) {
        const landed = { ...item, row: GonzoCatch.CATCH_ROW };
        const hit = landed.lane === this.catcherLane;
        let kind;
        if (hit && landed.trap) {
          this.misses++;
          kind = this.isOver ? "lost" : "trapped";
        } else if (hit) {
          this.catches++;
          kind = this.isOver ? "won" : "caught";
        } else if (landed.trap) {
          kind = "dodged";
        } else {
          this.misses++;
          kind = this.isOver ? "lost" : "dropped";
        }
        events.push({ item: landed, kind });
      } else {
        remaining.push({ ...item, row: nextRow });
      }
    }
    this.items = this.isOver ? [] : remaining;
    if (this.isOver) return { events, spawned: null };

    let spawned = null;
    if (this.tickCount % GonzoCatch.SPAWN_EVERY === 0 && this.items.length < GonzoCatch.MAX_ACTIVE) {
      const lanes = Array.from({ length: GonzoCatch.LANES }, (_, i) => i).filter((l) => l !== this.lastSpawnLane);
      const lane = lanes[Math.floor(this.rng() * lanes.length)];
      const trap = Boolean(this.trap && this.tickCount > 0 && !this.lastWasTrap && this.rng() < 0.25);
      const gonzo = trap ? this.trap : this.friends[Math.floor(this.rng() * this.friends.length)];
      spawned = { id: this.nextId++, lane, row: 0, gonzo, trap };
      this.items.push(spawned);
      this.lastSpawnLane = lane;
      this.lastWasTrap = trap;
    }
    this.tickCount++;
    return { events, spawned };
  }
}

/** 12. Gonzo Twin: Spot-It style — find the 1 Gonzo that appears on BOTH boards. */
export class GonzoTwin {
  static MAX_MISSES = 3;
  static CARD_SIZES = [6, 6, 8, 8, 9, 9];
  constructor(gonzos, rng = Math.random) {
    this.rounds = GonzoTwin.CARD_SIZES.map((size) => {
      const bag = shuffle(gonzos, rng);
      const twin = bag[0];
      const left = shuffle([twin, ...bag.slice(1, size)], rng);
      const right = shuffle([twin, ...bag.slice(size, 2 * size - 1)], rng);
      return { twin, left, right, leftTwinIndex: left.indexOf(twin), rightTwinIndex: right.indexOf(twin) };
    });
    this.roundsCleared = 0;
    this.misses = 0;
    this.roundIndex = 0;
    this.roundResolved = false;
    this.eliminated = new Set();
  }
  get maxMisses() {
    return GonzoTwin.MAX_MISSES;
  }
  get isOver() {
    return this.roundsCleared >= this.rounds.length || this.misses >= GonzoTwin.MAX_MISSES;
  }
  get currentRound() {
    return this.rounds[this.roundIndex];
  }
  pickByKey(imageKey) {
    if (this.isOver || this.roundResolved || this.eliminated.has(imageKey)) return "ignored";
    const r = this.currentRound;
    if (!r.left.some((g) => g.imageKey === imageKey) && !r.right.some((g) => g.imageKey === imageKey)) return "ignored";
    if (imageKey === r.twin.imageKey) {
      this.roundsCleared++;
      this.roundResolved = true;
      return this.isOver ? "won" : "found";
    }
    this.eliminated.add(imageKey);
    this.misses++;
    this.roundResolved = this.isOver;
    return this.isOver ? "lost" : "miss";
  }
  advance() {
    if (this.isOver || !this.roundResolved) return false;
    this.roundIndex++;
    this.roundResolved = false;
    this.eliminated.clear();
    return true;
  }
}

/** 13. Gonzo Code: Mastermind deduction with 3-Gonzo secret lineup. */
export class GonzoCode {
  static CODE_LENGTH = 3;
  static MAX_GUESSES = 6;
  static POOL_SIZES = [5, 6];
  constructor(gonzos, rng = Math.random) {
    this.rounds = GonzoCode.POOL_SIZES.map((poolSize) => {
      const pool = shuffle(gonzos, rng).slice(0, poolSize);
      const secret = shuffle(Array.from({ length: poolSize }, (_, i) => i), rng).slice(0, GonzoCode.CODE_LENGTH);
      return { pool, secret };
    });
    this.roundIndex = 0;
    this.roundsCracked = 0;
    this.roundResolved = false;
    this.draft = [];
    this.history = [];
    this.revealed = new Map();
  }
  get currentRound() {
    return this.rounds[this.roundIndex];
  }
  get guessesLeft() {
    return Math.max(0, GonzoCode.MAX_GUESSES - this.history.length);
  }
  get canSubmit() {
    return !this.isOver && !this.roundResolved && this.draft.length === GonzoCode.CODE_LENGTH;
  }
  get isLost() {
    return this.roundResolved && this.history.at(-1)?.exact !== GonzoCode.CODE_LENGTH;
  }
  get isOver() {
    return this.roundsCracked >= this.rounds.length || this.isLost;
  }
  canPeek() {
    return !this.isOver && !this.roundResolved && this.revealed.size < 1;
  }
  peekHint() {
    if (!this.canPeek()) return null;
    for (let slot = 0; slot < GonzoCode.CODE_LENGTH; slot++) {
      if (!this.revealed.has(slot)) {
        const poolIndex = this.currentRound.secret[slot];
        this.revealed.set(slot, poolIndex);
        return { slot, poolIndex };
      }
    }
    return null;
  }
  pickSuspect(poolIndex) {
    if (this.isOver || this.roundResolved) return false;
    if (poolIndex < 0 || poolIndex >= this.currentRound.pool.length) return false;
    if (this.draft.length >= GonzoCode.CODE_LENGTH || this.draft.includes(poolIndex)) return false;
    this.draft.push(poolIndex);
    return true;
  }
  undo() {
    if (this.isOver || this.roundResolved || !this.draft.length) return false;
    this.draft.pop();
    return true;
  }
  submit() {
    if (!this.canSubmit) return "ignored";
    const picks = [...this.draft];
    this.draft = [];
    const { secret } = this.currentRound;
    let exact = 0;
    let misplaced = 0;
    picks.forEach((p, i) => {
      if (p === secret[i]) exact++;
      else if (secret.includes(p)) misplaced++;
    });
    this.history.push({ picks, exact, misplaced, misses: picks.length - exact - misplaced });
    if (exact === GonzoCode.CODE_LENGTH) {
      this.roundsCracked++;
      this.roundResolved = true;
      return this.roundsCracked >= this.rounds.length ? "won" : "cracked";
    }
    if (this.history.length >= GonzoCode.MAX_GUESSES) {
      this.roundResolved = true;
      return "lost";
    }
    return "clue";
  }
  advance() {
    if (this.isOver || !this.roundResolved || this.isLost) return false;
    this.roundIndex++;
    this.roundResolved = false;
    this.draft = [];
    this.history = [];
    this.revealed.clear();
    return true;
  }
}

/** 14. Gonzo Trail: remember the glowing stepping-stone path and walk to the pizza. */
export class GonzoTrail {
  static MAX_MISSES = 4;
  static GOAL_KEY = "gonzo_pizza";
  static LEVELS = [
    { cols: 4, rows: 3, previewMs: 3200 },
    { cols: 5, rows: 4, previewMs: 3800 },
    { cols: 5, rows: 5, previewMs: 4400 },
  ];
  static generatePath(cols, rows, rng = Math.random) {
    const path = [];
    let y = Math.floor(rng() * rows);
    path.push(y * cols);
    for (let x = 0; x < cols - 1; x++) {
      const nx = x + 1;
      path.push(y * cols + nx);
      const maxWiggle = nx === cols - 1 ? 1 : 2;
      const targetY = Math.floor(rng() * rows);
      const delta = Math.max(-maxWiggle, Math.min(maxWiggle, targetY - y));
      const dir = delta >= 0 ? 1 : -1;
      for (let s = 0; s < Math.abs(delta); s++) {
        y += dir;
        path.push(y * cols + nx);
      }
    }
    return path;
  }
  constructor(gonzos, rng = Math.random) {
    const heroes = shuffle(gonzos.filter((g) => g.imageKey !== GonzoTrail.GOAL_KEY), rng);
    this.bridges = GonzoTrail.LEVELS.map(({ cols, rows, previewMs }, i) => {
      const path = GonzoTrail.generatePath(cols, rows, rng);
      return { hero: heroes[i], cols, rows, path, start: path[0], goal: path.at(-1), previewMs };
    });
    this.bridgeIndex = 0;
    this.stepIndex = 0;
    this.misses = 0;
    this.watching = true;
  }
  get current() {
    return this.bridges[this.bridgeIndex];
  }
  get position() {
    return this.current.path[this.stepIndex];
  }
  get visited() {
    return new Set(this.current.path.slice(0, this.stepIndex + 1));
  }
  get isBridgeCleared() {
    return this.stepIndex === this.current.path.length - 1;
  }
  get isOver() {
    return (this.isBridgeCleared && this.bridgeIndex === this.bridges.length - 1) || this.misses >= GonzoTrail.MAX_MISSES;
  }
  startWalking() {
    this.watching = false;
  }
  move(dir) {
    if (this.watching || this.isOver || this.isBridgeCleared) return "ignored";
    const next = GonzoMaze.neighbor(this.position, dir, this.current.cols, this.current.rows);
    return next < 0 ? "ignored" : this.stepTo(next);
  }
  stepTo(cell) {
    if (this.watching || this.isOver || this.isBridgeCleared) return "ignored";
    const { cols, rows, path } = this.current;
    if (cell < 0 || cell >= cols * rows) return "ignored";
    const cx = this.position % cols;
    const cy = Math.floor(this.position / cols);
    const nx = cell % cols;
    const ny = Math.floor(cell / cols);
    if (Math.abs(cx - nx) + Math.abs(cy - ny) !== 1) return "ignored";
    if (this.visited.has(cell)) return "ignored";
    if (cell === path[this.stepIndex + 1]) {
      this.stepIndex++;
      if (this.isBridgeCleared) return this.bridgeIndex === this.bridges.length - 1 ? "won" : "cleared";
      return "safe";
    }
    this.misses++;
    return this.misses >= GonzoTrail.MAX_MISSES ? "lost" : "wrong";
  }
  advance() {
    if (!this.isBridgeCleared || this.isOver) return false;
    this.bridgeIndex++;
    this.stepIndex = 0;
    this.watching = true;
    return true;
  }
}

/** 15. Gonzo Spin: stop the spotlight ring right on the target Gonzo. */
export class GonzoSpin {
  static RING_SIZE = 8;
  static TARGET_HITS = 8;
  static MAX_MISSES = 4;
  constructor(gonzos, rng = Math.random) {
    this.roster = gonzos;
    this.rng = rng;
    this.hits = 0;
    this.misses = 0;
    this.paused = false;
    this.dealRing();
  }
  dealRing() {
    this.ring = shuffle(this.roster, this.rng).slice(0, GonzoSpin.RING_SIZE);
    this.targetIndex = Math.floor(this.rng() * GonzoSpin.RING_SIZE);
    this.cursor = (this.targetIndex + GonzoSpin.RING_SIZE / 2) % GonzoSpin.RING_SIZE;
  }
  get target() {
    return this.ring[this.targetIndex];
  }
  get isOver() {
    return this.hits >= GonzoSpin.TARGET_HITS || this.misses >= GonzoSpin.MAX_MISSES;
  }
  get stepMs() {
    return Math.max(250, 460 - this.hits * 28);
  }
  tick() {
    if (this.isOver || this.paused) return this.cursor;
    this.cursor = (this.cursor + 1) % GonzoSpin.RING_SIZE;
    return this.cursor;
  }
  stop() {
    if (this.isOver || this.paused) return "ignored";
    this.paused = true;
    if (this.cursor === this.targetIndex) {
      this.hits++;
      return this.hits >= GonzoSpin.TARGET_HITS ? "won" : "hit";
    }
    this.misses++;
    return this.misses >= GonzoSpin.MAX_MISSES ? "lost" : "miss";
  }
  nextRound() {
    if (this.isOver) return false;
    this.dealRing();
    this.paused = false;
    return true;
  }
  resume() {
    if (this.isOver) return false;
    this.paused = false;
    return true;
  }
}
