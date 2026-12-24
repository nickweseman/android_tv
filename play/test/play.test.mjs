import test from "node:test";
import assert from "node:assert/strict";
import * as G from "../public/engine.js";
import worker from "../public/_worker.js";
import { parseQuestions, parseRoster } from "../build.mjs";

const questions = parseQuestions();
const settings = (raw) => G.normalizeSettings(raw);

test("content matches the TV app and every question has a hint", () => {
  assert.equal(questions.length, 227);
  assert.ok(questions.every((q) => q.hint && q.funFact && q.choices.length === 4 && q.choices[q.correctIndex]));
  const official = parseRoster().filter((t) => t.name !== "Bonus");
  assert.equal(official.flatMap((t) => t.gonzos).length, 29);
});

test("daily challenge rotates through all 10 games and obeys a forced one", () => {
  const days = [
    "2026-12-21", "2026-12-22", "2026-12-23", "2026-12-24", "2026-12-25",
    "2026-12-26", "2026-12-27", "2026-12-28", "2026-12-29", "2026-12-30",
  ];
  assert.equal(new Set(days.map((d) => G.dailyChallenge(d, settings()).type)).size, 10);
  const forced = settings({ override: { mode: "force_challenge", date: days[0], forceType: "GONZO", forceQuestionId: "g01" } });
  assert.deepEqual(G.dailyChallenge(days[0], forced), { type: "GONZO", questionId: "g01" });
  assert.notEqual(G.dailyChallenge(days[1], forced).type, "GONZO");
});

test("quiz sessions hold exactly one 3-round Simon game; Gonzo sessions hold none", () => {
  const s = settings({ simonRoundLengths: [8, 10, 12] });
  for (let i = 0; i < 50; i++) {
    const session = G.buildSession("TRIVIA", questions, s, [], "t01");
    assert.equal(session.items.length, 5);
    assert.equal(session.items[0].question?.id, "t01");
    const simon = session.items.filter((x) => x.kind === "simon");
    assert.deepEqual(simon.map((x) => x.rounds.map((r) => r.length)), [[8, 10, 12]]);
  }
  const gonzo = G.buildSession("GONZO", questions, s, []);
  assert.ok(gonzo.items.length === 6 && gonzo.items.every((x) => x.kind === "question"));
  assert.ok(G.buildSession("RIDDLE", questions, settings({ enabledTypes: { simonSays: false } }), []).items.every((x) => x.question));
});

test("questions don't repeat until the pool is used up", () => {
  const pool = questions.slice(0, 7);
  const first = G.pickUnseen(pool, 5, []);
  const seen = first.picked.map((q) => q.id);
  const second = G.pickUnseen(pool, 5, seen);
  assert.equal(new Set(second.picked.map((q) => q.id)).size, 5);
  assert.ok(second.picked.slice(0, 2).every((q) => !seen.includes(q.id)));
  assert.deepEqual(second.seen, []);
});

test("streak grows on consecutive days, ignores repeats and resets after a gap", () => {
  let p = G.recordSolve({ lastSolved: "", streak: 0, total: 0 }, "2026-12-31");
  p = G.recordSolve(p, "2026-12-31");
  p = G.recordSolve(p, "2027-01-01");
  assert.deepEqual([p.streak, p.total], [2, 2]);
  assert.equal(G.streakOn(p, "2027-01-02"), 2);
  assert.equal(G.streakOn(p, "2027-01-03"), 0);
  assert.equal(G.recordSolve(p, "2027-01-05").streak, 1);
});

test("Memory Match: misses stay up until hidden, pairs win, too many misses lose", () => {
  assert.equal(new Set(G.dealCards(9, [..."abcdefghijkl"])).size, 9);
  const win = new G.MemoryMatch(["a", "b", "a", "b"]);
  assert.deepEqual([0, 0, 2, 1].map((i) => win.flip(i)), ["first", "ignored", "pair", "first"]);
  assert.equal(win.flip(3), "pair");
  assert.ok(win.isOver);
  const lose = new G.MemoryMatch(["a", "b", "a", "b"]);
  for (let i = 0; i < lose.maxMisses; i++) {
    lose.flip(0);
    assert.equal(lose.flip(1), "miss");
    assert.equal(lose.flip(2), "ignored");
    lose.hideMiss();
  }
  assert.ok(lose.isOver && lose.pairsFound === 0);
});

test("Gonzo Hunt: shows every Gonzo with art, finding all targets wins, 5 wrong picks lose", () => {
  const gonzos = parseRoster().flatMap((t) => t.gonzos).filter((g) => g.imageKey);
  assert.equal(gonzos.length, 29);
  const win = new G.GonzoHunt(gonzos);
  assert.deepEqual(new Set(win.board), new Set(gonzos));
  for (let n = 1; n <= 10; n++) {
    const i = win.board.indexOf(win.target);
    assert.deepEqual([win.pick(i), win.pick(i)], [n === 10 ? "won" : "found", "ignored"]);
  }
  const lose = new G.GonzoHunt(gonzos);
  const wrong = lose.board.indexOf(lose.targets[1]);
  assert.deepEqual(Array.from({ length: 6 }, () => lose.pick(wrong)), ["miss", "miss", "miss", "miss", "lost", "ignored"]);
});

test("worker serves only game settings, read-only", async () => {
  const kv = new Map([["config_v1", { matchPairs: 9, secret: "x" }], ["gonzo_img:gen_abc123", btoa("jpg")]]);
  const env = { TV_QUEST_CONFIG: { get: async (k) => kv.get(k) ?? null }, ASSETS: { fetch: async () => new Response("page") } };
  const call = (path, method = "GET") => worker.fetch(new Request(`https://example.test${path}`, { method }), env);
  assert.deepEqual(await (await call("/api/settings")).json(), { matchPairs: 9 });
  assert.equal((await call("/api/settings", "PUT")).status, 405);
  assert.equal((await call("/api/config")).status, 404);
  assert.equal(await (await call("/api/gonzo-image/gen_abc123")).text(), "jpg");
  assert.equal((await call("/api/gonzo-image/gen_missing1")).status, 404);
  assert.equal((await call("/")).headers.get("Cache-Control"), "no-cache");
});

test("all 5 Gonzo mini-games default ON in browser settings, can be disabled, and play cleanly", () => {
  const defaultTypes = settings().types;
  for (const t of ["GONZO_BATTLE", "GONZO_IMPOSTOR", "GONZO_LINEUP", "GONZO_FLASH", "GONZO_SCRAMBLE"]) {
    assert.ok(defaultTypes.includes(t), `${t} must default ON`);
  }
  const withTwoOff = settings({ enabledTypes: { gonzoBattle: false, gonzoFlash: false } }).types;
  assert.ok(!withTwoOff.includes("GONZO_BATTLE") && !withTwoOff.includes("GONZO_FLASH") && withTwoOff.includes("GONZO_LINEUP"));

  const tiers = parseRoster();
  const ranked = G.officialRankedGonzos(tiers);
  assert.equal(ranked.length, 28);
  const allArt = tiers.flatMap((t) => t.gonzos).filter((g) => g.imageKey);

  // 1. Gonzo Battle
  const battle = new G.GonzoBattle(ranked);
  for (let i = 1; i <= G.GonzoBattle.TARGET_WINS; i++) {
    assert.equal(battle.pick(battle.currentMatchup.rarerSide), i === G.GonzoBattle.TARGET_WINS ? "won" : "correct");
    if (i < G.GonzoBattle.TARGET_WINS) assert.equal(battle.advance(), true);
  }
  assert.ok(battle.isOver);

  // 2. Gonzo Impostor
  const imp = new G.GonzoImpostor(ranked);
  for (let i = 1; i <= G.GonzoImpostor.TARGET_WINS; i++) {
    assert.equal(imp.pick(imp.currentRound.impostorIndex), i === G.GonzoImpostor.TARGET_WINS ? "won" : "found");
    if (i < G.GonzoImpostor.TARGET_WINS) assert.equal(imp.advance(), true);
  }
  assert.ok(imp.isOver);

  // 3. Gonzo Lineup
  const lineup = new G.GonzoLineup(ranked);
  for (let i = 1; i <= G.GonzoLineup.TARGET_ROUNDS; i++) {
    const [a, b, c, d] = lineup.currentRound.sortedIndices;
    assert.equal(lineup.pick(a), "placed");
    assert.equal(lineup.pick(b), "placed");
    assert.equal(lineup.pick(c), i === G.GonzoLineup.TARGET_ROUNDS ? "won" : "round_cleared");
    assert.equal(lineup.placedRankOf(d), 4);
    if (i < G.GonzoLineup.TARGET_ROUNDS) assert.equal(lineup.advance(), true);
  }
  assert.ok(lineup.isOver);

  // 4. Gonzo Flash
  const flash = new G.GonzoFlash(allArt);
  assert.equal(flash.pick(0), "ignored"); // still studying
  for (let i = 1; i <= flash.rounds.length; i++) {
    flash.startGuessing();
    assert.equal(flash.pick(flash.currentRound.correctChoiceIndex), i === flash.rounds.length ? "won" : "found");
    if (i < flash.rounds.length) assert.equal(flash.advance(), true);
  }
  assert.ok(flash.isOver);

  // 5. Gonzo Scramble
  const scramble = new G.GonzoScramble(allArt);
  for (let w = 1; w <= scramble.words.length; w++) {
    const sw = scramble.currentWord;
    for (let pos = 0; pos < sw.word.length; pos++) {
      const needed = scramble.nextLetter;
      const idx = sw.tiles.findIndex((ch, k) => !scramble.usedTiles.has(k) && ch === needed);
      const res = scramble.pickTile(idx);
      const expected = pos < sw.word.length - 1 ? "correct_letter" : w === scramble.words.length ? "won" : "word_solved";
      assert.equal(res, expected);
    }
    if (w < scramble.words.length) assert.equal(scramble.advance(), true);
  }
  assert.ok(scramble.isOver);
});
