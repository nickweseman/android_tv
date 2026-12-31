import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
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

test("daily challenge rotates through all 15 games and obeys a forced one", () => {
  const days = [
    "2026-12-21", "2026-12-22", "2026-12-23", "2026-12-24", "2026-12-25",
    "2026-12-26", "2026-12-27", "2026-12-28", "2026-12-29", "2026-12-30",
    "2026-12-31", "2027-01-01", "2027-01-02", "2027-01-03", "2027-01-04",
  ];
  assert.equal(new Set(days.map((d) => G.dailyChallenge(d, settings()).type)).size, 15);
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

test("Zoom, Bop, Shuffle, Puzzle and Maze default ON, turn off one by one, and play cleanly", () => {
  const added = ["GONZO_ZOOM", "GONZO_BOP", "GONZO_SHUFFLE", "GONZO_PUZZLE", "GONZO_MAZE"];
  assert.deepEqual(settings().types.slice(-5), added);
  assert.deepEqual(settings({ enabledTypes: { gonzoBop: false, gonzoMaze: false } }).types.slice(-3), ["GONZO_ZOOM", "GONZO_SHUFFLE", "GONZO_PUZZLE"]);
  const allArt = parseRoster().flatMap((t) => t.gonzos).filter((g) => g.imageKey);

  // Random deals, so check many of each
  for (let n = 0; n < 50; n++) {
    const zoom = new G.GonzoZoom(allArt);
    const wrong = (zoom.currentRound.correctIndex + 1) % 4;
    assert.deepEqual([zoom.zoom, zoom.pick(wrong), zoom.pick(wrong), zoom.zoom], [3.6, "miss", "ignored", 2.4]);
    for (let i = 1; i <= 6; i++) {
      assert.equal(new Set(zoom.currentRound.choices).size, 4);
      assert.equal(zoom.pick(zoom.currentRound.correctIndex), i === 6 ? "won" : "found");
      assert.equal(zoom.zoom, 1);
      assert.equal(zoom.advance(), i < 6);
    }

    const bop = new G.GonzoBop(allArt);
    assert.equal(bop.press("UP"), "ignored"); // nobody is up yet
    let last;
    while (!bop.isOver) {
      const pop = bop.nextPop();
      assert.notEqual(pop.dir, last?.dir);
      assert.equal(pop.trap, pop.gonzo.imageKey === G.GonzoBop.TRAP_KEY);
      last = pop;
      if (pop.trap) assert.equal(bop.duck(), "dodged");
      else assert.equal(bop.press(pop.dir), bop.bops === 15 ? "won" : "bopped");
    }
    assert.deepEqual([bop.bops, bop.misses, bop.popMs], [15, 0, 1200]);
    const slow = new G.GonzoBop(allArt.filter((g) => g.imageKey !== G.GonzoBop.TRAP_KEY));
    const ducks = Array.from({ length: 6 }, () => (slow.nextPop(), slow.duck()));
    assert.deepEqual(ducks, ["escaped", "escaped", "escaped", "escaped", "lost", "ignored"]);

    const boxes = new G.GonzoShuffle(allArt);
    assert.equal(boxes.pick(boxes.currentRound.end), "ignored"); // still watching
    for (let i = 1; i <= 5; i++) {
      const r = boxes.currentRound;
      const slots = Array.from({ length: r.boxes }, (_, s) => s === r.start);
      for (const [a, b] of r.swaps) [slots[a], slots[b]] = [slots[b], slots[a]];
      assert.equal(slots.indexOf(true), r.end);
      boxes.startGuessing();
      assert.equal(boxes.pick(r.end), i === 5 ? "won" : "found");
      assert.equal(boxes.advance(), i < 5);
    }

    const puzzle = new G.GonzoPuzzle(allArt);
    for (let i = 1; i <= 2; i++) {
      assert.ok(puzzle.current.pieces.every((p, at) => p !== at));
      let res;
      while (!puzzle.isSolved) {
        const at = puzzle.current.pieces.findIndex((p, k) => p !== k);
        assert.equal(puzzle.pick(at), "selected");
        res = puzzle.pick(puzzle.current.pieces[at]); // send the piece home
      }
      assert.equal(res, i === 2 ? "won" : "solved");
      assert.equal(puzzle.pick(0), "ignored");
      assert.equal(puzzle.advance(), i < 2);
    }

    const maze = new G.GonzoMaze(allArt);
    for (let i = 1; i <= 3; i++) {
      const m = maze.current;
      assert.equal(m.open.reduce((sum, o) => sum + o.size, 0), 2 * (m.cols * m.rows - 1)); // every cell joined, no loops
      assert.equal(maze.move(G.DIRECTIONS.find((d) => !m.open[0].has(d))), "wall");
      let res;
      while (!maze.isSolved) {
        const next = maze.hint()[0];
        res = maze.move(G.DIRECTIONS.find((d) => G.GonzoMaze.neighbor(maze.at, d, m.cols, m.rows) === next));
      }
      assert.equal(res, i === 3 ? "won" : "solved");
      assert.equal(maze.advance(), i < 3);
    }
  }
});

test("Catch, Twin, Code, Trail and Spin default OFF, turn ON individually, and play cleanly", () => {
  const party = ["GONZO_CATCH", "GONZO_TWIN", "GONZO_CODE", "GONZO_TRAIL", "GONZO_SPIN"];
  for (const t of party) assert.ok(!settings().types.includes(t), `${t} must default OFF`);
  const withTwoOn = settings({ enabledTypes: { gonzoCatch: true, gonzoSpin: true } }).types;
  assert.ok(withTwoOn.includes("GONZO_CATCH") && withTwoOn.includes("GONZO_SPIN"));
  assert.ok(!withTwoOn.includes("GONZO_TWIN") && !withTwoOn.includes("GONZO_CODE") && !withTwoOn.includes("GONZO_TRAIL"));

  const allArt = parseRoster().flatMap((t) => t.gonzos).filter((g) => g.imageKey);

  for (let n = 0; n < 30; n++) {
    // 11. Gonzo Catch
    const catcher = new G.GonzoCatch(allArt);
    let guard = 0;
    while (!catcher.isOver && guard++ < 250) {
      const landing = catcher.items.find((it) => it.row === G.GonzoCatch.CATCH_ROW - 1);
      if (landing) {
        catcher.moveToLane(landing.trap ? (landing.lane + 1) % G.GonzoCatch.LANES : landing.lane);
      }
      catcher.step();
    }
    assert.deepEqual([catcher.isOver, catcher.catches, catcher.misses], [true, 12, 0]);

    // 12. Gonzo Twin
    const twin = new G.GonzoTwin(allArt);
    for (let i = 1; i <= 6; i++) {
      const r = twin.currentRound;
      const leftSet = new Set(r.left.map((g) => g.imageKey));
      const overlap = r.right.filter((g) => leftSet.has(g.imageKey));
      assert.deepEqual(overlap.map((g) => g.imageKey), [r.twin.imageKey]);
      assert.equal(twin.pickByKey(r.twin.imageKey), i === 6 ? "won" : "found");
      assert.equal(twin.advance(), i < 6);
    }

    // 13. Gonzo Code
    const code = new G.GonzoCode(allArt);
    for (let i = 1; i <= 2; i++) {
      const r = code.currentRound;
      const peek = code.peekHint();
      assert.deepEqual(peek, { slot: 0, poolIndex: r.secret[0] });
      assert.equal(code.peekHint(), null);
      const rot = [r.secret[1], r.secret[2], r.secret[0]];
      rot.forEach((p) => assert.equal(code.pickSuspect(p), true));
      assert.equal(code.submit(), "clue");
      assert.deepEqual([code.history.at(-1).exact, code.history.at(-1).misplaced], [0, 3]);
      r.secret.forEach((p) => assert.equal(code.pickSuspect(p), true));
      assert.equal(code.submit(), i === 2 ? "won" : "cracked");
      assert.equal(code.advance(), i < 2);
    }

    // 14. Gonzo Trail
    const trail = new G.GonzoTrail(allArt);
    assert.equal(trail.move("RIGHT"), "ignored");
    for (let i = 1; i <= 3; i++) {
      const b = trail.current;
      trail.startWalking();
      let res;
      for (let k = 1; k < b.path.length; k++) res = trail.stepTo(b.path[k]);
      assert.equal(res, i === 3 ? "won" : "cleared");
      assert.equal(trail.advance(), i < 3);
    }

    // 15. Gonzo Spin
    const spin = new G.GonzoSpin(allArt);
    for (let i = 1; i <= 8; i++) {
      while (spin.cursor !== spin.targetIndex) spin.tick();
      assert.equal(spin.stop(), i === 8 ? "won" : "hit");
      assert.equal(spin.nextRound(), i < 8);
    }
    assert.deepEqual([spin.hits, spin.misses], [8, 0]);
  }
});

test("browser footer includes Chungie Games and Noah's Snowcones links", () => {
  const htmlPath = path.join(path.dirname(fileURLToPath(import.meta.url)), "../public/index.html");
  const html = fs.readFileSync(htmlPath, "utf8");
  assert.match(html, /href="https:\/\/chungiegames\.com\/"[^>]*target="_blank"[^>]*rel="noopener noreferrer"/);
  assert.match(html, /href="https:\/\/snowcones\.nickweseman\.com\/"[^>]*target="_blank"[^>]*rel="noopener noreferrer"[^>]*>Noah's Snowcones<\/a>/);
});
