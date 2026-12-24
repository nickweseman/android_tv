import * as G from "./engine.js";

const app = document.getElementById("app");
const GAMES = {
  RIDDLE: { name: "Riddle Vault", icon: "🧩", color: "var(--cyan)" },
  TRIVIA: { name: "Brainy Trivia", icon: "🧠", color: "var(--purple)" },
  SIMON_SAYS: { name: "Simon Says", icon: "🎮", color: "var(--green)" },
  MEMORY_MATCH: { name: "Memory Match", icon: "🃏", color: "var(--green)" },
  GONZO_HUNT: { name: "Gonzo Hunt", icon: "🔍", color: "var(--pink)" },
  GONZO: { name: "Gonzo Quest", icon: "🌟", color: "var(--pink)" },
};
const ARROWS = { ArrowUp: "UP", ArrowRight: "RIGHT", ArrowDown: "DOWN", ArrowLeft: "LEFT" };

let content;
let settings;
let offlineSettings = false;
let play = null; // { type, daily, pinnedId }
let onArrow = null; // set while Simon Says owns the arrow keys
let screenId = 0; // bumped on every screen change so timers from an old screen do nothing

// --- Saved progress ----------------------------------------------------------
const SAVE_KEY = "tvquest";
let progress = { lastSolved: "", streak: 0, total: 0, seen: [], sound: true };
try {
  progress = { ...progress, ...JSON.parse(localStorage.getItem(SAVE_KEY) || "{}") };
} catch {
  // Unreadable save: start fresh
}
function save(next) {
  progress = { ...progress, ...next };
  try {
    localStorage.setItem(SAVE_KEY, JSON.stringify(progress));
  } catch {
    // Private browsing: progress lasts until the tab closes
  }
}

// --- Helpers -----------------------------------------------------------------
function el(tag, props = {}, ...children) {
  const node = Object.assign(document.createElement(tag), props);
  node.append(...children.filter((c) => c != null));
  return node;
}
function show(accent, ...nodes) {
  screenId++;
  onArrow = null;
  app.className = "";
  app.style.setProperty("--accent", accent);
  app.replaceChildren(...nodes.filter(Boolean));
}
function later(ms, fn) {
  const id = screenId;
  setTimeout(() => id === screenId && fn(), ms);
}
const imageUrl = (key) => content.images[key] || (key?.startsWith("gen_") ? `/api/gonzo-image/${key}` : "");

function header(title) {
  const streak = G.streakOn(progress, G.localIsoDate());
  return el("div", { className: "bar" },
    el("span", { className: "pill", textContent: title }),
    el("span", { className: "pill streak", textContent: streak ? `🔥 ${streak}-day streak` : "✨ Start your streak" }),
    el("button", { textContent: "✕ Quit", onclick: home })
  );
}

// --- Sound -------------------------------------------------------------------
let audio;
function tones(notes) {
  if (!progress.sound) return;
  audio ??= new AudioContext();
  let t = audio.currentTime;
  for (const [freq, ms] of notes) {
    const osc = audio.createOscillator();
    const gain = audio.createGain();
    osc.frequency.value = freq;
    gain.gain.setValueAtTime(0.0001, t);
    gain.gain.exponentialRampToValueAtTime(0.25, t + 0.015);
    gain.gain.exponentialRampToValueAtTime(0.0001, t + ms / 1000);
    osc.connect(gain).connect(audio.destination);
    osc.start(t);
    osc.stop(t + ms / 1000);
    t += ms / 1000;
  }
}
const DIRECTION_HZ = { UP: 659.25, RIGHT: 523.25, DOWN: 392, LEFT: 293.66 };
const sounds = {
  step: (dir) => tones([[DIRECTION_HZ[dir], 300]]),
  good: () => tones([[523.25, 100], [659.25, 100], [783.99, 180]]),
  wrong: () => tones([[233.08, 130], [196, 220]]),
  win: () => tones([[523.25, 110], [659.25, 110], [783.99, 110], [1046.5, 350]]),
};

// --- Home & gallery ----------------------------------------------------------
function home() {
  play = null;
  const today = G.localIsoDate();
  const daily = G.dailyChallenge(today, settings);
  const solved = progress.lastSolved === today;
  const streak = G.streakOn(progress, today);
  const game = (type) =>
    el("button", { textContent: `${GAMES[type].icon}  ${GAMES[type].name}`, onclick: () => start({ type }) });
  const first = el("button", {
    className: "big",
    textContent: solved ? "✓ Today's quest is done! Play it again" : `▶ Play Today's Quest: ${GAMES[daily.type].name}`,
    onclick: () => start({ type: daily.type, pinnedId: daily.questionId, daily: true }),
  });
  show("var(--green)",
    el("div", { className: "bar" }, el("h1", { textContent: "★ TV QUEST" }),
      el("span", { className: "pill streak", textContent: `🔥 ${streak}-day streak · ${progress.total} solved` })),
    offlineSettings ? el("p", { className: "banner", textContent: "Couldn't load the parent settings, so this is using the normal ones." }) : null,
    el("div", { className: "menu" },
      first,
      ...["RIDDLE", "TRIVIA", "SIMON_SAYS", "MEMORY_MATCH", "GONZO_HUNT", "GONZO"].map(game),
      el("button", { textContent: "🖼  All the Gonzos", onclick: gallery }),
      el("button", {
        textContent: progress.sound ? "🔊  Sound: On" : "🔇  Sound: Off",
        onclick: (e) => {
          save({ sound: !progress.sound });
          e.target.textContent = progress.sound ? "🔊  Sound: On" : "🔇  Sound: Off";
        },
      }))
  );
  first.focus();
}

function gallery() {
  const back = el("button", { textContent: "← Back", onclick: home });
  const tiers = content.tiers.map((tier) => {
    const box = el("section", { className: "tier" }, el("h3", { textContent: tier.name }),
      el("div", {}, ...tier.gonzos.map((g) => el("figure", {},
        g.imageKey
          ? el("img", { src: imageUrl(g.imageKey), alt: "", loading: "lazy" })
          : el("span", { className: "noart", textContent: "Coming soon" }),
        el("figcaption", { textContent: g.name })))));
    box.style.setProperty("--tier", tier.color);
    return box;
  });
  show("var(--pink)", el("div", { className: "bar" }, el("h1", { textContent: "🌟 All the Gonzos" }), back),
    el("div", { className: "tiers" }, ...tiers));
  app.className = "wide";
  back.focus();
}

// --- Starting & finishing ----------------------------------------------------
function start(next) {
  play = next;
  if (play.type === "SIMON_SAYS") return simon(G.simonRounds(settings.simonRoundLengths), null);
  if (play.type === "MEMORY_MATCH") return memoryMatch();
  if (play.type === "GONZO_HUNT") return gonzoHunt();
  const session = G.buildSession(play.type, content.questions, settings, progress.seen, play.pinnedId);
  save({ seen: session.seen });
  nextItem(session);
}

function nextItem(session) {
  const score = session.results.filter(Boolean).length;
  if (session.results.length < session.items.length) {
    const item = session.items[session.results.length];
    return item.kind === "simon" ? simon(item.rounds, session) : question(item.question, session);
  }
  if (score >= session.required) return won(`You scored ${score} out of ${session.items.length}!`);
  const again = el("button", { textContent: "▶ Try a fresh set", onclick: () => start({ ...play, pinnedId: "" }) });
  show("var(--gold)", header("So close!"),
    el("div", { className: "card center" }, el("h1", { textContent: `You got ${score} of ${session.items.length}` }),
      el("p", { textContent: `You need ${session.required} to win. Ready for another try?` })),
    el("div", { className: "row" },
      el("button", { textContent: "◀ Look back at your answers", onclick: () => startLookBack(session, session.items.length, () => again) }),
      again));
  again.focus();
}

// --- Looking back at finished challenges (view only) ---------------------------
// The current screen's own elements are kept and put back, so a hint or explanation is still there.
function startLookBack(session, end, focusOnReturn) {
  const nodes = [...app.children];
  const accent = app.style.getPropertyValue("--accent");
  lookBack(session, end - 1, end, true, () => {
    show(accent, ...nodes);
    focusOnReturn().focus();
  });
}

function lookBack(session, index, end, goingBack, restore) {
  const item = session.items[index];
  const last = index + 1 >= end;
  const previous = index > 0
    ? el("button", { className: "hint", textContent: "◀ Go back", onclick: () => lookBack(session, index - 1, end, true, restore) })
    : null;
  const next = el("button", {
    className: "hint",
    textContent: last ? "▶ Return to where you were" : "▶ Next",
    onclick: () => (last ? restore() : lookBack(session, index + 1, end, false, restore)),
  });
  const title = el("p", { className: "progress", textContent: `Looking back at ${index + 1} of ${session.items.length}` });
  const row = el("div", { className: "row" }, previous, next);
  if (item.kind === "simon") {
    const arrows = { UP: "▲", RIGHT: "▶", DOWN: "▼", LEFT: "◀" };
    show(GAMES.SIMON_SAYS.color, header("Simon Says"),
      el("div", { className: "card center" }, title,
        el("h2", { textContent: `${session.results[index] ? "✓" : "✗"} You cleared ${session.answers[index]} of ${item.rounds.length} rounds` }),
        ...item.rounds.map((r, i) => el("p", { textContent: `Round ${i + 1}: ${r.map((d) => arrows[d]).join(" ")}` }))),
      row);
  } else {
    const q = item.question;
    const banner = el("p", { className: "banner" });
    const buttons = q.choices.map((choice, i) => el("button", { textContent: `${"ABCD"[i]}.  ${choice}`, disabled: true }));
    markAnswers(q, session.answers[index], buttons, banner);
    show(GAMES[q.type].color, header(`${GAMES[q.type].name} · ${q.category}`), promptCard(q, title), banner,
      el("div", { className: "answers" }, ...buttons), row);
  }
  (goingBack && previous ? previous : next).focus();
}

function progressLine(session) {
  const n = session.results.length;
  const marks = session.items.map((_, i) => (i < n ? (session.results[i] ? "✓" : "✗") : i === n ? "●" : "○")).join(" ");
  const score = session.results.filter(Boolean).length;
  return el("p", {
    className: "progress",
    textContent: `Challenge ${n + 1} of ${session.items.length} · Score ${score} (need ${session.required}) · ${marks}`,
  });
}

function won(message) {
  if (play.daily) save(G.recordSolve(progress, G.localIsoDate()));
  sounds.win();
  const done = el("button", { textContent: "Done", onclick: home });
  show("var(--green)", header("You did it!"),
    el("div", { className: "card center" },
      el("h1", { textContent: play.daily ? "★ TODAY'S QUEST COMPLETE! ★" : "★ GREAT JOB! ★" }),
      el("p", { textContent: message })),
    el("div", { className: "menu" }, done,
      el("button", { textContent: "Play again", onclick: () => start({ type: play.type }) })));
  done.focus();
}

// --- Riddle / Trivia / Gonzo questions ---------------------------------------
function promptCard(q, topLine) {
  const art = imageUrl(q.imageKey);
  return el("div", { className: "card prompt" },
    art ? el("img", { src: art, alt: "Mystery Gonzo" }) : null,
    el("div", {}, topLine, el("h2", { textContent: q.prompt })));
}

function markAnswers(q, picked, buttons, banner) {
  const right = picked === q.correctIndex;
  buttons[q.correctIndex].classList.add("right");
  if (!right) buttons[picked].classList.add("wrong");
  banner.classList.toggle("good", right);
  banner.textContent = right ? `★ Correct! ${q.funFact || ""}` : `Good try! The answer was: ${q.choices[q.correctIndex]}`;
}

function question(q, session) {
  const index = session.results.length;
  const banner = el("p", { className: "banner" });
  let answered = false;
  const buttons = q.choices.map((choice, i) => el("button", {
    textContent: `${"ABCD"[i]}.  ${choice}`,
    onclick: () => {
      if (answered) return;
      answered = true;
      hint.style.visibility = "hidden";
      hint.disabled = true;
      if (back) back.disabled = true;
      const right = i === q.correctIndex;
      session.results.push(right);
      session.answers.push(i);
      save({ seen: [...new Set([...progress.seen, q.id])] });
      markAnswers(q, i, buttons, banner);
      right ? sounds.good() : sounds.wrong();
      // The hint button becomes OK: nothing moves on until it is pressed.
      // The short pause stops a double press from skipping the explanation.
      later(600, () => {
        hint.textContent = session.results.length < session.items.length ? "▶ OK, next question" : "▶ OK, see how you did";
        hint.onclick = () => nextItem(session);
        hint.disabled = false;
        if (back) back.disabled = false;
        hint.style.visibility = "";
        hint.focus();
      });
    },
  }));
  const hint = el("button", {
    className: "hint",
    textContent: "💡 Hint (free)",
    onclick: () => {
      banner.textContent = `💡 ${q.hint || "Think carefully!"}`;
      buttons[0].focus();
    },
  });
  // Looks back at earlier challenges. Nothing can be answered or played again there.
  const back = index
    ? el("button", { className: "hint", textContent: "◀ Go back", onclick: () => startLookBack(session, index, () => (answered ? hint : buttons[0])) })
    : null;
  show(GAMES[q.type].color, header(`${GAMES[q.type].name} · ${q.category}`),
    promptCard(q, progressLine(session)),
    banner,
    el("div", { className: "answers" }, ...buttons),
    el("div", { className: "row" }, back, hint));
  buttons[0].focus();
}

// --- Simon Says --------------------------------------------------------------
// On its own a missed round is replayed. Inside a quiz all 3 rounds play once and 2 clears earn the point.
function simon(rounds, session) {
  let round = 0;
  let step = 0;
  let cleared = 0;
  let listening = false;
  const status = el("h2", { className: "center" });
  const dots = el("p", { className: "center progress" });
  const orb = el("div", { className: "orb" });
  const pads = Object.fromEntries(G.DIRECTIONS.map((dir) => [dir, el("button", {
    className: dir,
    textContent: { UP: "▲ UP", RIGHT: "RIGHT ▶", DOWN: "▼ DOWN", LEFT: "◀ LEFT" }[dir],
    onclick: () => press(dir),
  })]));
  const drawDots = () => (dots.textContent = rounds[round].map((_, i) => (i < step ? "●" : "○")).join(" "));
  const flash = (dir, ms) => {
    sounds.step(dir);
    pads[dir].classList.add("lit");
    later(ms, () => pads[dir].classList.remove("lit"));
  };
  const say = (text, orbText) => {
    status.textContent = text;
    orb.textContent = orbText;
  };

  function showPattern() {
    step = 0;
    listening = false;
    drawDots();
    say(`Round ${round + 1} of ${rounds.length}: watch all ${rounds[round].length} steps!`, "WATCH");
    rounds[round].forEach((dir, i) => later(500 + i * 660, () => flash(dir, 400)));
    later(500 + rounds[round].length * 660, () => {
      listening = true;
      say(`Round ${round + 1} of ${rounds.length}: your turn!`, "GO!");
    });
  }
  function press(dir) {
    if (!listening) return;
    const right = dir === rounds[round][step];
    if (right) {
      flash(dir, 220);
      step++;
      drawDots();
      if (step < rounds[round].length) return;
      cleared++;
    } else {
      sounds.wrong();
    }
    listening = false;
    if (!right && !session) {
      say(`Almost! Watch round ${round + 1} again...`, "OOPS!");
      later(1200, showPattern);
    } else if (round < rounds.length - 1) {
      say(`${right ? `Round ${round + 1} clear!` : `Missed round ${round + 1}.`} Get ready for round ${round + 2}...`, right ? "NICE!" : "OOPS!");
      if (right) later(250, sounds.good);
      round++;
      later(1300, showPattern);
    } else {
      const passed = cleared >= G.SIMON_ROUNDS_TO_PASS;
      say(`You cleared ${cleared} of ${rounds.length} rounds!`, passed ? "★" : "OOPS!");
      later(1500, () => {
        if (!session) return won(`You nailed all ${rounds.length} rounds of Simon Says!`);
        session.results.push(passed);
        session.answers.push(cleared);
        nextItem(session);
      });
    }
  }

  show(GAMES.SIMON_SAYS.color, header("Simon Says"), session ? progressLine(session) : null, status, dots,
    el("div", { className: "pads" }, ...Object.values(pads), orb),
    el("p", { className: "center", textContent: "Use the arrow keys, or tap the pads, when it says GO!" }));
  onArrow = press;
  showPattern();
}

// --- Memory Match ------------------------------------------------------------
function memoryMatch() {
  const keys = content.tiers.flatMap((t) => t.gonzos.map((g) => g.imageKey)).filter(Boolean);
  const game = new G.MemoryMatch(G.dealCards(settings.matchPairs, keys));
  const status = el("h2", { className: "center" });
  const say = (text) =>
    (status.textContent = `${text} · Pairs ${game.pairsFound}/${game.totalPairs} · Misses left: ${game.maxMisses - game.misses}`);
  const cards = game.cards.map((key, i) => {
    const img = el("img", { src: imageUrl(key), alt: "", hidden: true });
    const star = el("span", { textContent: "★" });
    const card = el("button", { onclick: () => flip(i) }, star, img);
    return { card, img, star };
  });
  const draw = () => cards.forEach(({ card, img, star }, i) => {
    const up = game.isFaceUp(i);
    img.hidden = !up;
    star.hidden = up;
    card.setAttribute("aria-label", up ? game.cards[i].replace("gonzo_", "") : `Card ${i + 1}`);
  });
  function flip(i) {
    const result = game.flip(i);
    if (result === "ignored") return;
    draw();
    if (result === "first") {
      sounds.step("UP");
    } else if (result === "pair") {
      say(game.isOver ? "You found them all!" : "It's a match!");
      sounds.good();
      if (game.isOver) later(1100, () => won(`You matched all ${game.totalPairs} pairs with ${game.misses} ${game.misses === 1 ? "miss" : "misses"}!`));
    } else {
      sounds.wrong();
      const lost = game.isOver;
      say(lost ? "Out of misses! Here comes a fresh board" : "Not a match!");
      later(lost ? 2000 : 1000, () => {
        if (lost) return memoryMatch();
        game.hideMiss();
        draw();
      });
    }
  }
  const board = el("div", { className: "board" }, ...cards.map((c) => c.card));
  const cols = game.totalPairs === 4 ? 4 : (game.totalPairs * 2) / 3;
  board.style.setProperty("--cols", cols);
  board.style.setProperty("--cols-small", game.totalPairs === 9 ? 3 : 4);
  board.style.setProperty("--size", game.totalPairs === 4 ? "200px" : "150px");
  show(GAMES.MEMORY_MATCH.color, header("Memory Match"), status, board);
  say("Find the matching Gonzos!");
  draw();
  cards[0].card.focus();
}

// --- Gonzo Hunt --------------------------------------------------------------
function gonzoHunt() {
  const game = new G.GonzoHunt(content.tiers.flatMap((t) => t.gonzos).filter((g) => g.imageKey));
  const title = el("h1", { className: "center" });
  const status = el("p", { className: "center progress" });
  const say = (text) => {
    title.textContent = game.isOver ? text : `Find ${game.target.name}!`;
    status.textContent = `${game.isOver ? "" : `${text} · `}Found ${game.found}/${game.targets.length} · Misses left: ${G.GonzoHunt.MAX_MISSES - game.misses}`;
  };
  const cards = game.board.map((g, i) => el("button", { ariaLabel: `Picture ${i + 1}`, onclick: () => pick(i) },
    el("img", { src: imageUrl(g.imageKey), alt: "" })));
  function pick(i) {
    const result = game.pick(i);
    if (result === "found" || result === "won") {
      cards[i].classList.add("found");
      cards[i].ariaLabel = `${game.board[i].name}, found`;
      sounds.good();
      say(result === "won" ? "You found them all!" : `Yes, that's ${game.board[i].name}!`);
      if (result === "won") later(1100, () => won(`You found ${game.found} Gonzos with ${game.misses} ${game.misses === 1 ? "miss" : "misses"}!`));
    } else if (result !== "ignored") {
      sounds.wrong();
      say(result === "lost" ? "Out of misses! Here comes a fresh hunt" : `Oops, that's ${game.board[i].name}.`);
      if (result === "lost") later(2000, gonzoHunt);
    }
  }
  const board = el("div", { className: "board" }, ...cards);
  board.style.setProperty("--cols", 8);
  board.style.setProperty("--cols-small", 5);
  board.style.setProperty("--size", "104px");
  show(GAMES.GONZO_HUNT.color, header("Gonzo Hunt"), title, status, board);
  say("Pick the right picture");
  cards[0].focus();
}

// --- Keyboard: arrows move to the nearest button, like the TV remote ---------
function moveFocus(dir) {
  const buttons = [...app.querySelectorAll("button:not(:disabled)")];
  const from = document.activeElement;
  if (!buttons.includes(from)) return buttons[0]?.focus();
  const a = from.getBoundingClientRect();
  const vertical = dir === "UP" || dir === "DOWN";
  const sign = dir === "DOWN" || dir === "RIGHT" ? 1 : -1;
  let best = null;
  for (const b of buttons) {
    const r = b.getBoundingClientRect();
    const dx = r.x + r.width / 2 - (a.x + a.width / 2);
    const dy = r.y + r.height / 2 - (a.y + a.height / 2);
    const ahead = sign * (vertical ? dy : dx);
    if (b === from || ahead < 5) continue;
    const cost = ahead + 3 * Math.abs(vertical ? dx : dy);
    if (!best || cost < best.cost) best = { b, cost };
  }
  best?.b.focus();
}
document.addEventListener("keydown", (e) => {
  if (e.repeat && (e.key === "Enter" || e.key === " ")) return e.preventDefault(); // Holding the key is one press
  if (e.key === "Escape" && settings) return home();
  const dir = ARROWS[e.key];
  if (!dir) return;
  e.preventDefault();
  onArrow ? !e.repeat && onArrow(dir) : moveFocus(dir);
});

async function loadJson(url) {
  const res = await fetch(url);
  if (!res.ok) throw new Error(`${url}: HTTP ${res.status}`);
  return res.json();
}
try {
  const [loaded, raw] = await Promise.all([
    loadJson("/content.json"),
    loadJson("/api/settings").catch(() => {
      offlineSettings = true;
      return {};
    }),
  ]);
  content = loaded;
  settings = G.normalizeSettings(raw);
  home();
} catch {
  app.replaceChildren(el("p", { className: "banner", textContent: "TV Quest couldn't load. Check the internet connection and refresh the page." }));
}
