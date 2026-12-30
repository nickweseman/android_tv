import * as G from "./engine.js";

const app = document.getElementById("app");
const GAMES = {
  RIDDLE: { name: "Riddle Vault", icon: "🧩", color: "var(--cyan)", desc: "Clever riddles with free hints" },
  TRIVIA: { name: "Brainy Trivia", icon: "🧠", color: "var(--purple)", desc: "Fun facts, science & wonder" },
  SIMON_SAYS: { name: "Simon Says", icon: "🎮", color: "var(--green)", desc: "Watch & repeat the arrow pattern" },
  MEMORY_MATCH: { name: "Gonzo Match", icon: "🃏", color: "var(--pink)", desc: "Flip cards to match Gonzo pairs" },
  GONZO_HUNT: { name: "Gonzo Hunt", icon: "🔍", color: "var(--pink)", desc: "Spot 10 named Gonzos on the board" },
  GONZO_BATTLE: { name: "Gonzo Battle", icon: "⚔️", color: "var(--gold)", desc: "2 face off — pick who is rarer" },
  GONZO_IMPOSTOR: { name: "Gonzo Impostor", icon: "🕵️", color: "var(--pink)", desc: "3 share a tier — find the odd one" },
  GONZO_LINEUP: { name: "Gonzo Lineup", icon: "📶", color: "var(--cyan)", desc: "Sort 4 Gonzos from rarest to common" },
  GONZO_FLASH: { name: "Gonzo Flash", icon: "⚡", color: "var(--gold)", desc: "Memorize the squad, catch who left" },
  GONZO_SCRAMBLE: { name: "Gonzo Scramble", icon: "🔤", color: "var(--purple)", desc: "Unscramble letters to spell the name" },
  GONZO_ZOOM: { name: "Gonzo Zoom", icon: "🔬", color: "var(--cyan)", desc: "Name the Gonzo from a close-up" },
  GONZO_BOP: { name: "Gonzo Bop", icon: "🔨", color: "var(--green)", desc: "Bop Gonzos fast, but not Evil Gonzo" },
  GONZO_SHUFFLE: { name: "Gonzo Shuffle", icon: "🎁", color: "var(--gold)", desc: "Follow the box where Gonzo hides" },
  GONZO_PUZZLE: { name: "Gonzo Puzzle", icon: "🧱", color: "var(--purple)", desc: "Swap the pieces to fix the picture" },
  GONZO_MAZE: { name: "Gonzo Maze", icon: "🍕", color: "var(--pink)", desc: "Steer a hungry Gonzo to the pizza" },
  GONZO_CATCH: { name: "Gonzo Catch", icon: "🧺", color: "var(--green)", desc: "Catch falling Gonzos, dodge Evil Gonzo" },
  GONZO_TWIN: { name: "Gonzo Twin", icon: "👯", color: "var(--cyan)", desc: "Spot the 1 Gonzo on both boards" },
  GONZO_CODE: { name: "Gonzo Code", icon: "🔐", color: "var(--purple)", desc: "Crack the secret 3-Gonzo lineup" },
  GONZO_TRAIL: { name: "Gonzo Trail", icon: "🌉", color: "var(--gold)", desc: "Remember the glowing path to the pizza" },
  GONZO_SPIN: { name: "Gonzo Spin", icon: "🎯", color: "var(--pink)", desc: "Stop the light on the target Gonzo" },
  GONZO: { name: "Gonzo Quest", icon: "🌟", color: "var(--pink)", desc: "6-question special Gonzo quiz" },
};
const CLASSIC_GAMES = ["RIDDLE", "TRIVIA", "SIMON_SAYS"];
const GONZO_MINI_GAMES = ["MEMORY_MATCH", "GONZO_HUNT", "GONZO_BATTLE", "GONZO_IMPOSTOR", "GONZO_LINEUP", "GONZO_FLASH", "GONZO_SCRAMBLE",
  "GONZO_ZOOM", "GONZO_BOP", "GONZO_SHUFFLE", "GONZO_PUZZLE", "GONZO_MAZE",
  "GONZO_CATCH", "GONZO_TWIN", "GONZO_CODE", "GONZO_TRAIL", "GONZO_SPIN"];
const ARROWS = { ArrowUp: "UP", ArrowRight: "RIGHT", ArrowDown: "DOWN", ArrowLeft: "LEFT" };

// --- Subtle Starfield & Victory Confetti -------------------------------------
const sky = document.getElementById("sky");
const skyCtx = sky?.getContext?.("2d");
const reducedMotion = window.matchMedia?.("(prefers-reduced-motion: reduce)").matches;
const stars = Array.from({ length: 72 }, () => ({
  x: Math.random(),
  y: Math.random(),
  r: 0.7 + Math.random() * 1.5,
  phase: Math.random() * Math.PI * 2,
  speed: 0.008 + Math.random() * 0.018,
}));
let confetti = [];
function resizeSky() {
  if (!sky) return;
  const dpr = Math.min(window.devicePixelRatio || 1, 2);
  sky.width = Math.floor(window.innerWidth * dpr);
  sky.height = Math.floor(window.innerHeight * dpr);
  skyCtx?.setTransform(dpr, 0, 0, dpr, 0, 0);
}
function burstConfetti() {
  if (reducedMotion || !skyCtx) return;
  const colors = ["#38bdf8", "#34d399", "#fbbf24", "#f472b6", "#a78bfa", "#fde68a"];
  confetti = Array.from({ length: 90 }, () => ({
    x: window.innerWidth * (0.2 + Math.random() * 0.6),
    y: window.innerHeight * 0.25,
    vx: (Math.random() - 0.5) * 11,
    vy: -4 - Math.random() * 9,
    size: 5 + Math.random() * 6,
    rot: Math.random() * Math.PI * 2,
    vr: (Math.random() - 0.5) * 0.25,
    color: colors[Math.floor(Math.random() * colors.length)],
    life: 1,
  }));
}
function drawSky() {
  if (!skyCtx) return;
  const w = window.innerWidth;
  const h = window.innerHeight;
  skyCtx.clearRect(0, 0, w, h);
  for (const s of stars) {
    if (!reducedMotion) s.phase += s.speed;
    const alpha = 0.22 + 0.48 * (0.5 + 0.5 * Math.sin(s.phase));
    skyCtx.fillStyle = `rgba(226, 232, 240, ${alpha.toFixed(2)})`;
    skyCtx.beginPath();
    skyCtx.arc(s.x * w, s.y * h, s.r, 0, Math.PI * 2);
    skyCtx.fill();
  }
  if (confetti.length) {
    for (const c of confetti) {
      c.x += c.vx;
      c.y += c.vy;
      c.vy += 0.24;
      c.rot += c.vr;
      c.life -= 0.0085;
      skyCtx.save();
      skyCtx.translate(c.x, c.y);
      skyCtx.rotate(c.rot);
      skyCtx.globalAlpha = Math.max(0, c.life);
      skyCtx.fillStyle = c.color;
      skyCtx.fillRect(-c.size / 2, -c.size / 3, c.size, c.size * 0.65);
      skyCtx.restore();
    }
    confetti = confetti.filter((c) => c.life > 0 && c.y < h + 40);
  }
  if (!reducedMotion) requestAnimationFrame(drawSky);
}
resizeSky();
window.addEventListener("resize", resizeSky);
drawSky();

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
  return el("div", { className: "bar game-bar" },
    el("span", { className: "pill", textContent: title }),
    el("span", { className: "pill streak", textContent: streak ? `🔥 ${streak}-day streak` : "✨ Start your streak" }),
    el("button", { className: "quit-btn", textContent: "✕ Home", onclick: home })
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
  const dailyMeta = GAMES[daily.type];
  const solved = progress.lastSolved === today;
  const streak = G.streakOn(progress, today);

  const tile = (icon, name, desc, color, onclick) => {
    const btn = el("button", { className: "game-tile", onclick },
      el("span", { className: "tile-icon", textContent: icon }),
      el("span", { className: "tile-text" },
        el("span", { className: "tile-name", textContent: name }),
        el("span", { className: "tile-desc", textContent: desc })));
    btn.style.setProperty("--tile-accent", color);
    return btn;
  };
  const game = (type) => tile(GAMES[type].icon, GAMES[type].name, GAMES[type].desc, GAMES[type].color, () => start({ type }));

  const first = el("button", {
    className: `hero-btn${solved ? " done" : ""}`,
    onclick: () => start({ type: daily.type, pinnedId: daily.questionId, daily: true }),
  },
    el("div", { className: "hero-left" },
      el("span", { className: "hero-icon", textContent: solved ? "🏆" : dailyMeta.icon }),
      el("div", {},
        el("div", { className: "hero-eyebrow", textContent: solved ? "✓ Today's Quest Complete" : "★ Today's Daily Quest" }),
        el("div", { className: "hero-title", textContent: dailyMeta.name }),
        el("div", { className: "hero-sub", textContent: solved ? "Awesome job! Play it again anytime for fun." : dailyMeta.desc }))),
    el("span", { className: "hero-cta", textContent: solved ? "Play Again ▶" : "Play Now ▶" }));

  const soundBtn = el("button", {
    className: "sound-btn",
    textContent: progress.sound ? "🔊  Sound: On" : "🔇  Sound: Off",
    onclick: (e) => {
      save({ sound: !progress.sound });
      e.target.textContent = progress.sound ? "🔊  Sound: On" : "🔇  Sound: Off";
    },
  });

  const avatarKeys = ["gonzo_super", "gonzo_crimson", "gonzo_origami", "gonzo_pizza", "gonzo_basic"]
    .filter((k) => imageUrl(k));
  const avatarStrip = avatarKeys.length
    ? el("div", { className: "avatar-strip", ariaHidden: "true" },
        ...avatarKeys.map((k) => el("img", { src: imageUrl(k), alt: "" })))
    : null;

  const enabledGonzoGames = GONZO_MINI_GAMES.filter((t) => settings.types.includes(t));
  show("var(--green)",
    el("div", { className: "bar" },
      el("h1", { className: "brand-title", textContent: "★ TV QUEST" }),
      el("div", { className: "bar" },
        el("span", { className: "pill streak", textContent: `🔥 ${streak}-day streak · ${progress.total} solved` }),
        soundBtn)),
    offlineSettings ? el("p", { className: "banner", textContent: "Couldn't load the parent settings, so this is using the normal ones." }) : null,
    first,
    el("section", { className: "section" },
      el("div", { className: "section-head" },
        el("div", {},
          el("h2", { textContent: "★ Classic Quests" }),
          el("span", { className: "sub", textContent: "Riddles, trivia & arrow memory" }))),
      el("div", { className: "menu" }, ...CLASSIC_GAMES.map(game))),
    el("section", { className: "section gonzo-section" },
      el("div", { className: "section-head" },
        el("div", {},
          el("h2", { textContent: "🌟 Gonzo World" }),
          el("span", { className: "sub", textContent: "Mini-games, trivia & collection starring the 29 Gonzos" })),
        avatarStrip),
      el("div", { className: "menu" },
        ...enabledGonzoGames.map(game),
        game("GONZO"),
        tile("🖼", "All the Gonzos", "Browse every Gonzo by rarity tier", "var(--pink)", gallery)))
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
  if (play.type === "GONZO_BATTLE") return gonzoBattle();
  if (play.type === "GONZO_IMPOSTOR") return gonzoImpostor();
  if (play.type === "GONZO_LINEUP") return gonzoLineup();
  if (play.type === "GONZO_FLASH") return gonzoFlash();
  if (play.type === "GONZO_SCRAMBLE") return gonzoScramble();
  if (play.type === "GONZO_ZOOM") return gonzoZoom();
  if (play.type === "GONZO_BOP") return gonzoBop();
  if (play.type === "GONZO_SHUFFLE") return gonzoShuffle();
  if (play.type === "GONZO_PUZZLE") return gonzoPuzzle();
  if (play.type === "GONZO_MAZE") return gonzoMaze();
  if (play.type === "GONZO_CATCH") return gonzoCatch();
  if (play.type === "GONZO_TWIN") return gonzoTwin();
  if (play.type === "GONZO_CODE") return gonzoCode();
  if (play.type === "GONZO_TRAIL") return gonzoTrail();
  if (play.type === "GONZO_SPIN") return gonzoSpin();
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
    const buttons = q.choices.map((choice, i) =>
      el("button", { disabled: true },
        el("span", { className: "choice-key", textContent: "ABCD"[i] }),
        el("span", { textContent: choice })));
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
  burstConfetti();
  const done = el("button", { className: "hint primary-next", textContent: "★ Back to Home", onclick: home });
  const again = el("button", { className: "hint", textContent: "↻ Play Again", onclick: () => start({ type: play.type }) });
  show("var(--green)", header("You did it!"),
    el("div", { className: "card center win-card" },
      el("div", { className: "win-trophy", textContent: "🏆" }),
      el("h1", { textContent: play.daily ? "TODAY'S QUEST COMPLETE!" : "GREAT JOB!" }),
      el("p", { textContent: message })),
    el("div", { className: "row" }, done, again));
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
        hint.classList.add("primary-next");
        hint.onclick = () => nextItem(session);
        hint.disabled = false;
        if (back) back.disabled = false;
        hint.style.visibility = "";
        hint.focus();
      });
    },
  },
    el("span", { className: "choice-key", textContent: "ABCD"[i] }),
    el("span", { textContent: choice })));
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
  show(GAMES.MEMORY_MATCH.color, header("🃏 Gonzo Match"), status, board);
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

// --- 1. Gonzo Battle ---------------------------------------------------------
function gonzoBattle() {
  const game = new G.GonzoBattle(G.officialRankedGonzos(content.tiers));
  function render() {
    const m = game.currentMatchup;
    const sides = [m.left, m.right];
    const status = el("p", {
      className: "center progress",
      textContent: `Wins ${game.wins}/${G.GonzoBattle.TARGET_WINS} · Misses left: ${G.GonzoBattle.MAX_MISSES - game.misses}`,
    });
    const banner = el("p", { className: "banner", textContent: "Pick the rarer Gonzo!" });
    const badges = sides.map(() => el("span", { className: "tier-tag", textContent: "??? TIER" }));
    const buttons = sides.map((rg, side) => el("button", {
      className: "vs-card",
      onclick: () => {
        const res = game.pick(side);
        if (res === "ignored") return;
        sides.forEach((item, idx) => {
          badges[idx].textContent = item.tierName;
          badges[idx].style.background = item.tierColor;
          badges[idx].style.color = "#070b16";
          if (idx === m.rarerSide) buttons[idx].classList.add("right");
          else if (idx === side) buttons[idx].classList.add("wrong");
        });
        status.textContent = `Wins ${game.wins}/${G.GonzoBattle.TARGET_WINS} · Misses left: ${G.GonzoBattle.MAX_MISSES - game.misses}`;
        if (res === "correct" || res === "won") {
          sounds.good();
          banner.classList.add("good");
          banner.textContent = `★ Right! ${m.winner.name} (${m.winner.tierName}) beats ${m.loser.name} (${m.loser.tierName})!`;
          if (res === "won") later(1200, () => won(`You won ${game.wins} Gonzo rarity battles with ${game.misses} ${game.misses === 1 ? "miss" : "misses"}!`));
          else later(1600, () => game.advance() && render());
        } else {
          sounds.wrong();
          banner.textContent = res === "lost"
            ? "Out of misses! Here comes a fresh Gonzo Battle..."
            : `Oops! ${m.winner.name} (${m.winner.tierName}) is rarer than ${m.loser.name} (${m.loser.tierName}).`;
          if (res === "lost") later(2000, gonzoBattle);
          else later(1900, () => game.advance() && render());
        }
      },
    }, el("img", { src: imageUrl(rg.imageKey), alt: "" }), el("strong", { textContent: rg.name }), badges[side]));

    show(GAMES.GONZO_BATTLE.color, header("⚔️ Gonzo Battle"),
      el("h1", { className: "center", textContent: "Which Gonzo is RARER?" }),
      status,
      el("div", { className: "vs-row" }, buttons[0], el("span", { className: "vs-badge", textContent: "VS" }), buttons[1]),
      banner);
    buttons[0].focus();
  }
  render();
}

// --- 2. Gonzo Impostor -------------------------------------------------------
function gonzoImpostor() {
  const game = new G.GonzoImpostor(G.officialRankedGonzos(content.tiers));
  function render() {
    const r = game.currentRound;
    const status = el("p", {
      className: "center progress",
      textContent: `Round ${game.roundIndex + 1}/${game.rounds.length} · Misses left: ${G.GonzoImpostor.MAX_MISSES - game.misses}`,
    });
    const banner = el("p", { className: "banner", textContent: "3 share a rarity tier — pick the 1 odd one out!" });
    const badges = r.cards.map(() => el("span", { className: "tier-tag", textContent: "??? TIER" }));
    const reveal = (i) => {
      badges[i].textContent = r.cards[i].tierName;
      badges[i].style.background = r.cards[i].tierColor;
      badges[i].style.color = "#070b16";
    };
    const buttons = r.cards.map((rg, i) => el("button", {
      className: "pick-card",
      onclick: () => {
        const res = game.pick(i);
        if (res === "ignored") return;
        status.textContent = `Round ${game.roundIndex + 1}/${game.rounds.length} · Misses left: ${G.GonzoImpostor.MAX_MISSES - game.misses}`;
        if (res === "found" || res === "won") {
          r.cards.forEach((_, idx) => reveal(idx));
          buttons[i].classList.add("right");
          sounds.good();
          banner.classList.add("good");
          banner.textContent = `★ Caught! ${r.impostor.name} is ${r.impostor.tierName} — the other 3 are ${r.majorityTierName}!`;
          if (res === "won") later(1300, () => won(`You caught all ${game.wins} Gonzo impostors with ${game.misses} ${game.misses === 1 ? "miss" : "misses"}!`));
          else later(1800, () => game.advance() && render());
        } else {
          reveal(i);
          buttons[i].classList.add("wrong");
          sounds.wrong();
          if (res === "lost") {
            r.cards.forEach((_, idx) => reveal(idx));
            banner.textContent = `Out of misses! ${r.impostor.name} (${r.impostor.tierName}) was the impostor. Fresh game coming...`;
            later(2200, gonzoImpostor);
          } else {
            banner.textContent = `Nope! ${rg.name} is ${rg.tierName} — keep looking!`;
          }
        }
      },
    }, el("img", { src: imageUrl(rg.imageKey), alt: "" }), el("div", {}, el("strong", { textContent: rg.name }), badges[i])));

    show(GAMES.GONZO_IMPOSTOR.color, header("🕵️ Gonzo Impostor"),
      el("h1", { className: "center", textContent: "Spot the 1 Impostor!" }),
      status,
      el("div", { className: "answers" }, ...buttons),
      banner);
    buttons[0].focus();
  }
  render();
}

// --- 3. Gonzo Lineup ---------------------------------------------------------
function gonzoLineup() {
  const game = new G.GonzoLineup(G.officialRankedGonzos(content.tiers));
  function render() {
    const r = game.currentRound;
    const status = el("p", { className: "center progress" });
    const updateStatus = () => {
      const n = Math.min(game.placed.length + 1, 4);
      const step = game.placed.length >= 4 ? "Lineup complete!" : `Pick #${n} Rarest`;
      status.textContent = `Round ${game.roundIndex + 1}/${game.rounds.length} · ${step} · Misses left: ${G.GonzoLineup.MAX_MISSES - game.misses}`;
    };
    updateStatus();
    const banner = el("p", { className: "banner", textContent: "Angel → Mythic → Legendary → Epic → Rare → Common → Origonzo" });
    const rankTags = r.cards.map(() => el("span", { className: "tier-tag", textContent: "?" }));
    const tierTags = r.cards.map(() => el("span", { className: "tier-tag", textContent: "???" }));
    const sync = () => r.cards.forEach((rg, idx) => {
      const rk = game.placedRankOf(idx);
      if (!rk) return;
      rankTags[idx].textContent = `#${rk}`;
      rankTags[idx].style.background = "var(--gold)";
      rankTags[idx].style.color = "#070b16";
      tierTags[idx].textContent = rg.tierName;
      tierTags[idx].style.background = rg.tierColor;
      tierTags[idx].style.color = "#070b16";
      buttons[idx].classList.add("right");
    });
    const buttons = r.cards.map((rg, i) => el("button", {
      className: "lineup-card",
      onclick: () => {
        const res = game.pick(i);
        if (res === "ignored") return;
        updateStatus();
        if (res === "placed") {
          sync();
          sounds.step("UP");
          banner.classList.add("good");
          banner.textContent = `Nice! ${rg.name} is ${rg.tierName} (#${game.placedRankOf(i)})!`;
          const nextOpen = buttons.find((_, idx) => !game.placedRankOf(idx));
          nextOpen?.focus();
        } else if (res === "round_cleared" || res === "won") {
          sync();
          sounds.good();
          banner.classList.add("good");
          banner.textContent = res === "won" ? "★ You sorted every Gonzo lineup!" : "★ Perfect lineup! Next squad coming up...";
          if (res === "won") later(1200, () => won(`You sorted all ${game.roundsCleared} Gonzo lineups with ${game.misses} ${game.misses === 1 ? "miss" : "misses"}!`));
          else later(1700, () => game.advance() && render());
        } else {
          sounds.wrong();
          banner.classList.remove("good");
          banner.textContent = res === "lost"
            ? "Out of misses! Here comes a fresh Gonzo Lineup..."
            : "Not yet! There is a rarer Gonzo still left to pick first.";
          if (res === "lost") later(2000, gonzoLineup);
        }
      },
    }, rankTags[i], el("img", { src: imageUrl(rg.imageKey), alt: "" }), el("strong", { textContent: rg.name }), tierTags[i]));

    show(GAMES.GONZO_LINEUP.color, header("📶 Gonzo Lineup"),
      el("h1", { className: "center", textContent: "Pick Rarest (#1) to Most Common (#4)" }),
      status,
      el("div", { className: "lineup-row" }, ...buttons),
      banner);
    buttons[0].focus();
  }
  render();
}

// --- 4. Gonzo Flash ----------------------------------------------------------
function gonzoFlash() {
  const gonzos = content.tiers.flatMap((t) => t.gonzos).filter((g) => g.imageKey);
  const game = new G.GonzoFlash(gonzos);

  function renderGuess() {
    const r = game.currentRound;
    const status = el("p", {
      className: "center progress",
      textContent: `Round ${game.roundIndex + 1}/${game.rounds.length} · Misses left: ${G.GonzoFlash.MAX_MISSES - game.misses}`,
    });
    const strip = el("div", { className: "flash-strip" },
      ...r.remaining.map((g) => el("img", { src: imageUrl(g.imageKey), alt: "" })),
      el("span", { className: "mystery-tile", textContent: "?" }));
    const banner = el("p", { className: "banner", textContent: "Pick the Gonzo that vanished!" });
    const buttons = r.choices.map((g, i) => el("button", {
      className: "pick-card",
      onclick: () => {
        const res = game.pick(i);
        if (res === "ignored") return;
        status.textContent = `Round ${game.roundIndex + 1}/${game.rounds.length} · Misses left: ${G.GonzoFlash.MAX_MISSES - game.misses}`;
        if (res === "found" || res === "won") {
          buttons[i].classList.add("right");
          sounds.good();
          banner.classList.add("good");
          banner.textContent = `★ Eagle eyes! ${r.vanished.name} vanished!`;
          if (res === "won") later(1200, () => won(`Super memory! You caught all ${game.roundsCleared} vanished Gonzos with ${game.misses} ${game.misses === 1 ? "miss" : "misses"}!`));
          else later(1400, () => game.advance() && renderStudy());
        } else {
          buttons[i].classList.add("wrong");
          sounds.wrong();
          banner.textContent = res === "lost"
            ? `Out of misses! It was ${r.vanished.name}. Fresh squad coming...`
            : `Nope! ${g.name} wasn't in the squad. Try again!`;
          if (res === "lost") later(2000, gonzoFlash);
        }
      },
    }, el("img", { src: imageUrl(g.imageKey), alt: "" }), el("strong", { textContent: g.name })));

    show(GAMES.GONZO_FLASH.color, header("⚡ Gonzo Flash"),
      el("h1", { className: "center", textContent: "FLASH! Which Gonzo VANISHED?" }),
      status, strip,
      el("div", { className: "answers" }, ...buttons),
      banner);
    buttons[0].focus();
  }

  function renderStudy() {
    const r = game.currentRound;
    let secs = 6;
    const title = el("h1", { className: "center", textContent: `Memorize all ${r.squad.length} Gonzos! (${secs}s)` });
    const status = el("p", {
      className: "center progress",
      textContent: `Round ${game.roundIndex + 1}/${game.rounds.length} · One is about to vanish! · Misses left: ${G.GonzoFlash.MAX_MISSES - game.misses}`,
    });
    const squad = el("div", { className: "squad-row" },
      ...r.squad.map((g) => el("figure", { className: "squad-tile" },
        el("img", { src: imageUrl(g.imageKey), alt: "" }),
        el("figcaption", { textContent: g.name }))));
    const goGuess = () => {
      if (!game.studying) return;
      game.startGuessing();
      sounds.step("RIGHT");
      renderGuess();
    };
    const ready = el("button", { className: "hint", textContent: "⚡ I'm Ready!", onclick: goGuess });
    show(GAMES.GONZO_FLASH.color, header("⚡ Gonzo Flash"), title, status, squad, el("div", { className: "row" }, ready));
    ready.focus();
    const tick = () => {
      if (!game.studying) return;
      secs--;
      if (secs <= 0) goGuess();
      else {
        title.textContent = `Memorize all ${r.squad.length} Gonzos! (${secs}s)`;
        later(1000, tick);
      }
    };
    later(1000, tick);
  }

  renderStudy();
}

// --- 5. Gonzo Scramble -------------------------------------------------------
function gonzoScramble() {
  const gonzos = content.tiers.flatMap((t) => t.gonzos).filter((g) => g.imageKey);
  const game = new G.GonzoScramble(gonzos);

  function render() {
    const sw = game.currentWord;
    const status = el("p", {
      className: "center progress",
      textContent: `Word ${game.roundIndex + 1}/${game.words.length} · Spell this Gonzo's name! · Misses left: ${G.GonzoScramble.MAX_MISSES - game.misses}`,
    });
    const template = el("h1", { className: "scramble-word", textContent: game.displayTemplate() });
    const hero = el("div", { className: "card prompt" },
      el("img", { src: imageUrl(sw.gonzo.imageKey), alt: "Mystery Gonzo" }),
      el("div", {}, status, template));
    const banner = el("p", { className: "banner", textContent: "Pick the letters in order!" });
    const tiles = sw.tiles.map((ch, i) => el("button", {
      className: "letter-tile",
      textContent: ch,
      onclick: () => {
        const res = game.pickTile(i);
        if (res === "ignored") return;
        if (res === "correct_letter" || res === "word_solved" || res === "won") {
          tiles[i].disabled = true;
          tiles[i].classList.add("used");
          template.textContent = game.displayTemplate();
          banner.classList.add("good");
          if (res === "correct_letter") {
            sounds.step("UP");
            banner.textContent = "Nice! Keep spelling...";
            tiles.find((b) => !b.disabled)?.focus();
          } else if (res === "word_solved") {
            sounds.good();
            banner.textContent = `★ Awesome! That's ${sw.gonzo.name}!`;
            later(1400, () => game.advance() && render());
          } else {
            sounds.good();
            banner.textContent = "★ You spelled every Gonzo!";
            later(1200, () => won(`Spelling champ! You unscrambled all ${game.wordsSolved} Gonzo names with ${game.misses} ${game.misses === 1 ? "miss" : "misses"}!`));
          }
        } else {
          sounds.wrong();
          banner.classList.remove("good");
          status.textContent = `Word ${game.roundIndex + 1}/${game.words.length} · Spell this Gonzo's name! · Misses left: ${G.GonzoScramble.MAX_MISSES - game.misses}`;
          banner.textContent = res === "lost"
            ? `Out of misses! That was ${sw.gonzo.name}. Fresh scramble coming...`
            : `Not '${ch}' next! Try another letter or use the free hint.`;
          if (res === "lost") later(2100, gonzoScramble);
        }
      },
    }));
    const hint = el("button", {
      className: "hint",
      textContent: "💡 Next Letter Hint (free)",
      onclick: () => {
        if (game.isOver || game.roundResolved) return;
        banner.classList.remove("good");
        banner.textContent = `💡 The next letter is '${game.nextLetter}'!`;
        const idx = sw.tiles.findIndex((ch, i) => !game.usedTiles.has(i) && ch === game.nextLetter);
        if (idx >= 0) tiles[idx].focus();
      },
    });
    show(GAMES.GONZO_SCRAMBLE.color, header("🔤 Gonzo Scramble"), hero, banner,
      el("div", { className: "letter-row" }, ...tiles),
      el("div", { className: "row" }, hint));
    tiles[0]?.focus();
  }
  render();
}

// --- 6-10. Zoom, Bop, Shuffle, Puzzle, Maze ----------------------------------
const artGonzos = () => content.tiers.flatMap((t) => t.gonzos).filter((g) => g.imageKey);
const count = (n, one, many = `${one}s`) => `${n} ${n === 1 ? one : many}`;
const missCount = (n) => count(n, "miss", "misses");
function sayIn(banner, text, good = false) {
  banner.classList.toggle("good", good);
  banner.textContent = text;
}

// --- 6. Gonzo Zoom -----------------------------------------------------------
function gonzoZoom() {
  const game = new G.GonzoZoom(artGonzos());
  function render() {
    const r = game.currentRound;
    const status = el("p", { className: "center progress" });
    const banner = el("p", { className: "banner", textContent: "Who is hiding in this close-up?" });
    const img = el("img", { src: imageUrl(r.gonzo.imageKey), alt: "Close-up of a mystery Gonzo" });
    img.style.transformOrigin = `${r.focusX * 100}% ${r.focusY * 100}%`;
    const zoomOut = el("button", {
      className: "hint",
      textContent: "🔭 Zoom out (free)",
      onclick: () => {
        if (game.zoomOut()) sounds.step("UP");
        draw();
      },
    });
    const draw = () => {
      img.style.transform = `scale(${game.zoom})`;
      status.textContent = `Picture ${game.roundIndex + 1}/${game.rounds.length} · Misses left: ${game.maxMisses - game.misses}`;
      if (game.roundResolved || game.zoomLevel === G.GonzoZoom.ZOOMS.length - 1) {
        const hadFocus = document.activeElement === zoomOut;
        zoomOut.disabled = true;
        if (hadFocus) buttons.find((_, i) => !game.eliminated.has(i))?.focus();
      }
    };
    const buttons = r.choices.map((g, i) => el("button", {
      onclick: () => {
        const res = game.pick(i);
        if (res === "ignored") return;
        const right = res === "found" || res === "won";
        buttons[i].classList.add(right ? "right" : "wrong");
        right ? sounds.good() : sounds.wrong();
        draw();
        if (right) sayIn(banner, `★ Yes, that's ${r.gonzo.name}!`, true);
        else if (res === "lost") sayIn(banner, `Out of misses! That was ${r.gonzo.name}. Fresh pictures coming...`);
        else sayIn(banner, `Not ${g.name}! Try again.`);
        if (res === "won") later(1500, () => won(`Sharp eyes! You named ${game.roundsCleared} zoomed-in Gonzos with ${missCount(game.misses)}!`));
        else if (res === "found") later(1500, () => game.advance() && render());
        else if (res === "lost") later(2200, gonzoZoom);
      },
    }, el("strong", { textContent: g.name })));
    show(GAMES.GONZO_ZOOM.color, header("🔬 Gonzo Zoom"), status,
      el("div", { className: "zoom-row" },
        el("div", { className: "zoom-frame" }, img),
        el("div", { className: "zoom-choices" }, ...buttons, zoomOut)),
      banner);
    draw();
    buttons[0].focus();
  }
  render();
}

// --- 7. Gonzo Bop ------------------------------------------------------------
function gonzoBop() {
  const game = new G.GonzoBop(artGonzos());
  const status = el("p", { className: "center progress" });
  const banner = el("p", { className: "banner", textContent: "Get ready..." });
  const arrow = { UP: "▲", RIGHT: "▶", DOWN: "▼", LEFT: "◀" };
  const holes = Object.fromEntries(G.DIRECTIONS.map((dir) => [dir, el("button", {
    className: `${dir} hole`, ariaLabel: dir.toLowerCase(), onclick: () => press(dir),
  }, el("span", { textContent: arrow[dir] }))]));
  const orb = el("div", { className: "orb", textContent: "READY" });
  const draw = () => (status.textContent =
    `Bops ${game.bops}/${G.GonzoBop.TARGET_BOPS} · Misses left: ${G.GonzoBop.MAX_MISSES - game.misses}`);

  function popUp() {
    const pop = game.nextPop();
    orb.textContent = "BOP!";
    holes[pop.dir].append(el("img", { src: imageUrl(pop.gonzo.imageKey), alt: pop.gonzo.name }));
    if (pop.trap) holes[pop.dir].classList.add("trap");
    later(game.popMs, () => game.pop === pop && settle(pop, game.duck()));
  }
  function press(dir) {
    const pop = game.pop;
    const res = game.press(dir);
    if (res !== "ignored") settle(pop, res);
  }
  function settle(pop, res) {
    const hole = holes[pop.dir];
    const good = ["bopped", "won", "dodged"].includes(res);
    hole.classList.add(good ? "right" : "wrong");
    good ? sounds.step(pop.dir) : sounds.wrong();
    orb.textContent = good ? "★" : "OOPS!";
    sayIn(banner, {
      bopped: `★ Bopped ${pop.gonzo.name}!`,
      won: "★ That's all of them!",
      dodged: "★ Smart! You left Evil Gonzo alone.",
      wrong_way: `Wrong way! ${pop.gonzo.name} was at ${pop.dir}.`,
      trapped: "Uh-oh, that was Evil Gonzo! Don't bop him.",
      escaped: `Too slow! ${pop.gonzo.name} got away.`,
      lost: "Out of misses! Here comes a fresh game...",
    }[res], good);
    draw();
    if (res === "won") return later(900, () => won(`Super fast! You bopped ${game.bops} Gonzos with ${missCount(game.misses)}!`));
    if (res === "lost") return later(2200, gonzoBop);
    later(good ? 550 : 1100, () => {
      hole.classList.remove("right", "wrong", "trap");
      hole.querySelector("img")?.remove();
      later(300, popUp);
    });
  }
  show(GAMES.GONZO_BOP.color, header("🔨 Gonzo Bop"),
    el("h2", { className: "center", textContent: "Press the arrow where a Gonzo pops up. Don't bop Evil Gonzo!" }), status,
    el("div", { className: "pads bop-pads" }, ...Object.values(holes), orb), banner);
  // Load the pictures first so nobody pops up blank
  game.friends.concat(game.trap ?? []).forEach((g) => (new Image().src = imageUrl(g.imageKey)));
  onArrow = press;
  draw();
  later(1800, popUp);
}

// --- 8. Gonzo Shuffle --------------------------------------------------------
function gonzoShuffle() {
  const game = new G.GonzoShuffle(artGonzos());
  function render() {
    const r = game.currentRound;
    const status = el("p", { className: "center progress" });
    const banner = el("p", { className: "banner", textContent: `Watch ${r.gonzo.name} closely!` });
    const boxes = Array.from({ length: r.boxes }, (_, i) =>
      el("button", { className: "gift-box", ariaLabel: `Box ${i + 1}`, disabled: true, onclick: () => pick(i) }, el("span", { textContent: "🎁" })));
    const draw = () => (status.textContent =
      `Round ${game.roundIndex + 1}/${game.rounds.length} · Misses left: ${game.maxMisses - game.misses}`);
    const open = (i) => boxes[i].replaceChildren(el("img", { src: imageUrl(r.gonzo.imageKey), alt: r.gonzo.name }));
    const close = (i) => boxes[i].replaceChildren(el("span", { textContent: "🎁" }));

    // The boxes look the same, so after each swap they can snap back to their own slots unseen
    function swap(s) {
      if (s === r.swaps.length) {
        game.startGuessing();
        boxes.forEach((b) => (b.disabled = false));
        sayIn(banner, `Which box is ${r.gonzo.name} in?`);
        boxes[0].focus();
        return;
      }
      const [a, b] = r.swaps[s];
      const dx = boxes[b].offsetLeft - boxes[a].offsetLeft;
      const dy = boxes[b].offsetTop - boxes[a].offsetTop;
      const slide = (box, x, y, lift) => box.animate(
        [{ transform: "none" }, { transform: `translate(${x / 2}px, ${y / 2 + lift}px)` }, { transform: `translate(${x}px, ${y}px)` }],
        { duration: r.swapMs, easing: "linear" });
      slide(boxes[a], dx, dy, -46);
      slide(boxes[b], -dx, -dy, 46);
      later(r.swapMs + 90, () => swap(s + 1));
    }
    function pick(i) {
      const res = game.pick(i);
      if (res === "ignored") return;
      const right = res === "found" || res === "won";
      boxes[i].classList.add(right ? "right" : "wrong");
      right ? sounds.good() : sounds.wrong();
      draw();
      if (right || res === "lost") open(r.end);
      else boxes[i].replaceChildren(el("span", { textContent: "💨" }));
      if (right) sayIn(banner, `★ You found ${r.gonzo.name}!`, true);
      else sayIn(banner, res === "lost" ? "Out of misses! Here comes a fresh shuffle..." : "Empty! Try another box.");
      if (res === "won") later(1400, () => won(`Nothing gets past you! You followed ${game.roundsCleared} sneaky Gonzos with ${missCount(game.misses)}!`));
      else if (res === "found") later(1500, () => game.advance() && render());
      else if (res === "lost") later(2200, gonzoShuffle);
    }
    show(GAMES.GONZO_SHUFFLE.color, header("🎁 Gonzo Shuffle"),
      el("h1", { className: "center", textContent: "Follow the box where Gonzo hides!" }), status,
      el("div", { className: "box-row" }, ...boxes), banner);
    draw();
    open(r.start);
    later(1900, () => {
      close(r.start);
      later(600, () => swap(0));
    });
  }
  render();
}

// --- 9. Gonzo Puzzle ---------------------------------------------------------
function gonzoPuzzle() {
  const game = new G.GonzoPuzzle(artGonzos());
  const size = G.GonzoPuzzle.SIZE;
  let numbers = false;
  function render() {
    const { gonzo, pieces } = game.current;
    const status = el("p", { className: "center progress" });
    const banner = el("p", { className: "banner", textContent: "Pick two pieces to swap them. Green pieces are in the right place!" });
    const tiles = pieces.map((_, i) => el("button", { className: "piece", onclick: () => pick(i) }));
    const draw = () => {
      status.textContent = `Puzzle ${game.puzzleIndex + 1}/${game.puzzles.length} · Pieces in place: ${pieces.filter((_, i) => game.isLocked(i)).length}/${pieces.length} · Swaps: ${game.swaps}`;
      tiles.forEach((tile, i) => {
        const p = pieces[i];
        tile.style.backgroundImage = `url("${imageUrl(gonzo.imageKey)}")`;
        tile.style.backgroundSize = `${size * 100}%`;
        tile.style.backgroundPosition = `${((p % size) * 100) / (size - 1)}% ${(Math.floor(p / size) * 100) / (size - 1)}%`;
        tile.classList.toggle("locked", game.isLocked(i));
        tile.classList.toggle("selected", game.selected === i);
        tile.ariaLabel = `Piece ${p + 1} in spot ${i + 1}${game.isLocked(i) ? ", in place" : ""}`;
        tile.replaceChildren(...(numbers && !game.isSolved ? [el("span", { textContent: p + 1 })] : []));
      });
    };
    function pick(i) {
      const res = game.pick(i);
      draw();
      if (res === "ignored") return sayIn(banner, "That piece is already in the right place!", true);
      if (res === "selected") {
        sounds.step("UP");
        sayIn(banner, "Now pick the piece to swap it with.");
      } else if (res === "unselected") {
        sayIn(banner, "Pick two pieces to swap them.");
      } else if (res === "swapped") {
        sounds.step("LEFT");
        sayIn(banner, "Swapped! Keep going.");
      } else if (res === "locked") {
        sounds.good();
        sayIn(banner, "★ That one fits!", true);
      } else {
        sounds.good();
        sayIn(banner, `★ You fixed ${gonzo.name}!`, true);
        later(1600, () => (res === "won"
          ? won(`Puzzle master! You fixed ${game.puzzles.length} Gonzo pictures in ${count(game.swaps, "swap")}!`)
          : game.advance() && render()));
      }
    }
    const hint = el("button", {
      className: "hint",
      textContent: numbers ? "💡 Hide numbers" : "💡 Show numbers (free)",
      onclick: () => {
        numbers = !numbers;
        hint.textContent = numbers ? "💡 Hide numbers" : "💡 Show numbers (free)";
        draw();
      },
    });
    const board = el("div", { className: "puzzle-board" }, ...tiles);
    board.style.setProperty("--n", size);
    show(GAMES.GONZO_PUZZLE.color, header("🧱 Gonzo Puzzle"), status,
      el("div", { className: "puzzle-row" }, board,
        el("div", { className: "puzzle-side" },
          el("strong", { textContent: `Make ${gonzo.name}!` }),
          el("img", { src: imageUrl(gonzo.imageKey), alt: gonzo.name }), hint)),
      banner);
    draw();
    tiles[0].focus();
  }
  render();
}

// --- 10. Gonzo Maze ----------------------------------------------------------
function gonzoMaze() {
  const game = new G.GonzoMaze(artGonzos());
  function render() {
    const m = game.current;
    const status = el("p", { className: "center progress" });
    const banner = el("p", { className: "banner", textContent: `${m.hero.name} is hungry! Use the arrows to reach the pizza.` });
    const hero = el("img", { className: "maze-hero", src: imageUrl(m.hero.imageKey), alt: m.hero.name });
    const cells = m.open.map((open, i) => {
      const cell = el("div", { className: `cell ${G.DIRECTIONS.filter((d) => !open.has(d)).map((d) => `wall-${d.toLowerCase()}`).join(" ")}` });
      if (i === m.goal) cell.append(el("img", { src: imageUrl(G.GonzoMaze.GOAL_KEY), alt: "Pizza" }));
      return cell;
    });
    const draw = () => {
      cells[game.at].classList.remove("trail");
      cells[game.at].append(hero);
      status.textContent = `Maze ${game.mazeIndex + 1}/${game.mazes.length} · Steps: ${game.steps}`;
    };
    function move(dir) {
      const res = game.move(dir);
      if (res === "ignored") return;
      if (res === "wall") {
        hero.classList.remove("bump");
        void hero.offsetWidth; // Restart the shake
        hero.classList.add("bump");
        return;
      }
      draw();
      if (res === "moved") return;
      sounds.good();
      cells.forEach((c) => c.classList.remove("trail"));
      sayIn(banner, `★ Yum! ${m.hero.name} got the pizza!`, true);
      later(1500, () => (res === "won"
        ? won(`Pizza delivered! You solved ${game.mazes.length} mazes in ${count(game.steps, "step")}!`)
        : game.advance() && render()));
    }
    const hint = el("button", {
      className: "hint",
      textContent: "💡 Show the way (free)",
      onclick: () => {
        cells.forEach((c) => c.classList.remove("trail"));
        game.hint().forEach((i) => cells[i].classList.add("trail"));
      },
    });
    const arrows = { LEFT: "◀", UP: "▲", DOWN: "▼", RIGHT: "▶" };
    const board = el("div", { className: "maze" }, ...cells);
    board.style.setProperty("--cols", m.cols);
    board.style.setProperty("--rows", m.rows);
    show(GAMES.GONZO_MAZE.color, header("🍕 Gonzo Maze"), status, board, banner,
      el("div", { className: "row maze-keys" },
        ...Object.entries(arrows).map(([dir, icon]) => el("button", { textContent: icon, ariaLabel: dir.toLowerCase(), onclick: () => move(dir) })),
        hint));
    onArrow = move;
    draw();
    hint.focus();
  }
  render();
}

// --- 11. Gonzo Catch ---------------------------------------------------------
function gonzoCatch() {
  const game = new G.GonzoCatch(artGonzos());
  const status = el("p", { className: "center progress" });
  const banner = el("p", { className: "banner", textContent: "Use ◀ and ▶ (or click a lane) to catch friendly Gonzos! Dodge Evil Gonzo!" });
  const rows = G.GonzoCatch.CATCH_ROW + 1;
  const lanes = G.GonzoCatch.LANES;
  const cells = Array.from({ length: rows * lanes }, (_, idx) => {
    const lane = idx % lanes;
    const isCatchRow = Math.floor(idx / lanes) === G.GonzoCatch.CATCH_ROW;
    return el("div", {
      className: `catch-cell${isCatchRow ? " catch-lane" : ""}`,
      onclick: () => {
        if (game.moveToLane(lane)) draw();
      },
    });
  });
  const board = el("div", { className: "catch-board" }, ...cells);
  board.style.setProperty("--lanes", lanes);

  function draw() {
    status.textContent = `Caught ${game.catches}/${G.GonzoCatch.TARGET_CATCHES} · Misses left: ${G.GonzoCatch.MAX_MISSES - game.misses}`;
    cells.forEach((c) => {
      c.classList.remove("catcher", "trap-cell");
      c.replaceChildren();
    });
    for (const item of game.items) {
      const idx = item.row * lanes + item.lane;
      const c = cells[idx];
      if (!c) continue;
      if (item.trap) c.classList.add("trap-cell");
      c.append(el("img", { src: imageUrl(item.gonzo.imageKey), alt: item.gonzo.name }));
    }
    const tray = cells[G.GonzoCatch.CATCH_ROW * lanes + game.catcherLane];
    tray.classList.add("catcher");
    tray.textContent = "🧺";
  }

  function move(dir) {
    if (game.move(dir)) draw();
  }

  function tickLoop() {
    later(game.tickMs, () => {
      if (game.isOver) return;
      const { events } = game.step();
      draw();
      for (const ev of events) {
        if (ev.kind === "caught") {
          sounds.step("UP");
          sayIn(banner, `★ Caught ${ev.item.gonzo.name}!`, true);
        } else if (ev.kind === "dodged") {
          sounds.step("RIGHT");
          sayIn(banner, "★ Nice dodge! Evil Gonzo missed you.", true);
        } else if (ev.kind === "dropped") {
          sounds.wrong();
          sayIn(banner, `Missed ${ev.item.gonzo.name}! Slide over fast!`);
        } else if (ev.kind === "trapped") {
          sounds.wrong();
          sayIn(banner, "Uh-oh! You caught Evil Gonzo! Dodge him!");
        } else if (ev.kind === "won") {
          sayIn(banner, "★ Awesome catch!", true);
          return later(900, () => won(`Quick hands! You caught ${game.catches} Gonzos with ${missCount(game.misses)}!`));
        } else if (ev.kind === "lost") {
          sounds.wrong();
          sayIn(banner, "Out of misses! Here comes a fresh drop...");
          return later(2200, gonzoCatch);
        }
      }
      if (!game.isOver) tickLoop();
    });
  }

  show(GAMES.GONZO_CATCH.color, header("🧺 Gonzo Catch"), status, board, banner,
    el("div", { className: "row maze-keys" },
      el("button", { textContent: "◀ Left", onclick: () => move("LEFT") }),
      el("button", { textContent: "Right ▶", onclick: () => move("RIGHT") })));
  game.friends.concat(game.trap ?? []).forEach((g) => (new Image().src = imageUrl(g.imageKey)));
  onArrow = move;
  draw();
  later(900, tickLoop);
}

// --- 12. Gonzo Twin ----------------------------------------------------------
function gonzoTwin() {
  const game = new G.GonzoTwin(artGonzos());
  function render() {
    const r = game.currentRound;
    const status = el("p", { className: "center progress" });
    const banner = el("p", { className: "banner", textContent: "Spot the 1 Gonzo that appears on BOTH boards!" });
    const allButtons = new Map();

    const updateStatus = () => {
      status.textContent = `Round ${game.roundIndex + 1}/${game.rounds.length} · Misses left: ${game.maxMisses - game.misses}`;
    };

    function pick(g) {
      const res = game.pickByKey(g.imageKey);
      if (res === "ignored") return;
      updateStatus();
      const right = res === "found" || res === "won";
      (allButtons.get(g.imageKey) || []).forEach((b) => b.classList.add(right ? "right" : "wrong"));
      right ? sounds.good() : sounds.wrong();
      if (right) {
        sayIn(banner, `★ Twin spotted: ${r.twin.name}!`, true);
        later(1400, () => (res === "won"
          ? won(`Eagle eyes! You spotted all ${game.roundsCleared} Gonzo twins with ${missCount(game.misses)}!`)
          : game.advance() && render()));
      } else if (res === "lost") {
        (allButtons.get(r.twin.imageKey) || []).forEach((b) => b.classList.add("right"));
        sayIn(banner, `Out of misses! The twin was ${r.twin.name}. Fresh boards coming...`);
        later(2200, gonzoTwin);
      } else {
        sayIn(banner, `Not ${g.name} — look closely for the Gonzo on BOTH boards!`);
      }
    }

    const makeBoard = (label, list) => el("div", { className: "twin-card" },
      el("div", { className: "twin-label", textContent: label }),
      el("div", { className: "twin-grid" }, ...list.map((g) => {
        const btn = el("button", { className: "twin-tile", ariaLabel: g.name, onclick: () => pick(g) },
          el("img", { src: imageUrl(g.imageKey), alt: g.name }));
        if (!allButtons.has(g.imageKey)) allButtons.set(g.imageKey, []);
        allButtons.get(g.imageKey).push(btn);
        return btn;
      })));

    show(GAMES.GONZO_TWIN.color, header("👯 Gonzo Twin"), status,
      el("div", { className: "twin-row" }, makeBoard("Board A", r.left), makeBoard("Board B", r.right)),
      banner);
    updateStatus();
    allButtons.get(r.right[0].imageKey)?.at(-1)?.focus();
  }
  render();
}

// --- 13. Gonzo Code ----------------------------------------------------------
function gonzoCode() {
  const game = new G.GonzoCode(artGonzos());
  function render() {
    const r = game.currentRound;
    const status = el("p", { className: "center progress" });
    const banner = el("p", { className: "banner", textContent: "Pick 3 Gonzos for your guess, then Check Code! 🟢 right spot · 🟡 wrong spot" });

    const draftRow = el("div", { className: "code-draft" });
    const historyBox = el("div", { className: "code-history" });
    const suspectBtns = r.pool.map((g, idx) => el("button", {
      className: "code-suspect",
      ariaLabel: g.name,
      onclick: () => {
        if (game.pickSuspect(idx)) {
          sounds.step("UP");
          draw();
          if (game.canSubmit) checkBtn.focus();
        }
      },
    }, el("img", { src: imageUrl(g.imageKey), alt: g.name }), el("span", { textContent: g.name })));

    const checkBtn = el("button", {
      className: "code-check",
      textContent: "✓ Check Code",
      onclick: () => {
        const res = game.submit();
        if (res === "ignored") return;
        draw();
        if (res === "clue") {
          const last = game.history.at(-1);
          sounds.step("DOWN");
          sayIn(banner, `Clue: ${last.exact} exact 🟢 · ${last.misplaced} right Gonzo, wrong spot 🟡`);
          suspectBtns[0]?.focus();
        } else if (res === "cracked") {
          sounds.good();
          sayIn(banner, "★ Code cracked! Get ready for the next secret code...", true);
          later(1500, () => game.advance() && render());
        } else if (res === "won") {
          sounds.good();
          sayIn(banner, "★ Code cracked!", true);
          later(1400, () => won(`Master detective! You cracked all ${game.rounds.length} secret Gonzo codes!`));
        } else if (res === "lost") {
          sounds.wrong();
          const ans = r.secret.map((i) => r.pool[i].name).join(" · ");
          sayIn(banner, `Out of guesses! Secret was: ${ans}. Fresh code coming...`);
          later(2500, gonzoCode);
        }
      },
    });
    const undoBtn = el("button", {
      textContent: "⌫ Undo",
      onclick: () => {
        if (game.undo()) {
          sounds.step("LEFT");
          draw();
        }
      },
    });
    const peekBtn = el("button", {
      className: "hint",
      textContent: "💡 Peek Spot #1 (free)",
      onclick: () => {
        const h = game.peekHint();
        if (h) {
          sounds.step("RIGHT");
          sayIn(banner, `💡 Secret Spot #${h.slot + 1} is ${r.pool[h.poolIndex].name}!`, true);
          draw();
        }
      },
    });

    function draw() {
      status.textContent = `Code ${game.roundIndex + 1}/${game.rounds.length} · Guesses left: ${game.guessesLeft}/${G.GonzoCode.MAX_GUESSES}`;
      draftRow.replaceChildren(...Array.from({ length: G.GonzoCode.CODE_LENGTH }, (_, slot) => {
        const pIdx = game.draft[slot];
        const cell = el("div", { className: `code-slot${pIdx !== undefined ? " filled" : ""}${game.revealed.has(slot) ? " peeked" : ""}` });
        if (pIdx !== undefined) cell.append(el("img", { src: imageUrl(r.pool[pIdx].imageKey), alt: r.pool[pIdx].name }));
        else cell.textContent = `#${slot + 1}`;
        return cell;
      }));
      suspectBtns.forEach((b, i) => (b.disabled = game.draft.includes(i) || game.roundResolved));
      checkBtn.disabled = !game.canSubmit;
      undoBtn.disabled = !game.draft.length || game.roundResolved;
      peekBtn.disabled = !game.canPeek();

      const rows = game.history.map((h) => el("div", { className: "code-hist-row" },
        el("div", { className: "code-hist-pics" }, ...h.picks.map((i) => el("img", { src: imageUrl(r.pool[i].imageKey), alt: r.pool[i].name }))),
        el("span", { className: "code-pegs", textContent: "🟢".repeat(h.exact) + "🟡".repeat(h.misplaced) + "⚫".repeat(h.misses) })));
      historyBox.replaceChildren(
        el("div", { className: "twin-label", textContent: `Clues (${game.history.length}/${G.GonzoCode.MAX_GUESSES})` }),
        ...(rows.length ? rows : [el("p", { className: "code-empty", textContent: "Your guesses and clues appear here." })]));
    }

    show(GAMES.GONZO_CODE.color, header("🔐 Gonzo Code"), status,
      el("div", { className: "code-layout" },
        el("div", { className: "code-left" },
          el("div", { className: "twin-label", textContent: "Your 3-Gonzo Guess" }),
          draftRow,
          el("div", { className: "twin-label", textContent: "Pick 3 Suspects" }),
          el("div", { className: "code-pool" }, ...suspectBtns),
          el("div", { className: "row" }, checkBtn, undoBtn, peekBtn)),
        historyBox),
      banner);
    draw();
    suspectBtns[0]?.focus();
  }
  render();
}

// --- 14. Gonzo Trail ---------------------------------------------------------
function gonzoTrail() {
  const game = new G.GonzoTrail(artGonzos());
  function render() {
    const b = game.current;
    const status = el("p", { className: "center progress" });
    const banner = el("p", { className: "banner", textContent: "Watch the glowing safe path to the pizza!" });
    let showPath = true;
    const pathSet = new Set(b.path);
    const heroImg = el("img", { className: "trail-hero", src: imageUrl(b.hero.imageKey), alt: b.hero.name });
    const goalImg = el("img", { src: imageUrl(G.GonzoTrail.GOAL_KEY), alt: "Pizza" });
    const cells = Array.from({ length: b.cols * b.rows }, (_, i) =>
      el("button", { className: "trail-cell", ariaLabel: `Tile ${i + 1}`, onclick: () => stepCell(i) }));
    const board = el("div", { className: "trail-board" }, ...cells);
    board.style.setProperty("--cols", b.cols);
    board.style.setProperty("--rows", b.rows);

    const actionBtn = el("button", {
      className: "hint",
      textContent: "⚡ I'm Ready!",
      onclick: () => {
        if (game.watching) beginWalking();
        else if (!game.isOver && !game.isBridgeCleared) {
          showPath = true;
          draw();
          later(1200, () => {
            if (!game.isBridgeCleared) {
              showPath = false;
              draw();
            }
          });
        }
      },
    });

    function draw() {
      status.textContent = `Bridge ${game.bridgeIndex + 1}/${game.bridges.length} · Misses left: ${G.GonzoTrail.MAX_MISSES - game.misses}`;
      const vis = game.visited;
      cells.forEach((cell, i) => {
        cell.classList.toggle("visited", vis.has(i));
        cell.classList.toggle("safe-glow", showPath && pathSet.has(i) && !vis.has(i));
        cell.classList.toggle("current", i === game.position);
        cell.replaceChildren();
        if (i === b.goal) cell.append(goalImg);
        if (i === game.position) cell.append(heroImg);
      });
    }

    function handleMove(res, dir = "UP") {
      if (res === "ignored") return;
      if (res === "safe") {
        sounds.step(dir);
        draw();
      } else if (res === "wrong") {
        sounds.wrong();
        showPath = true;
        draw();
        sayIn(banner, "Oops! Off the trail — look closely!");
        later(1100, () => {
          if (!game.watching && !game.isOver) {
            showPath = false;
            draw();
          }
        });
      } else if (res === "cleared") {
        onArrow = null;
        showPath = true;
        draw();
        sounds.good();
        sayIn(banner, "★ Safe crossing! Next bridge coming...", true);
        later(1500, () => game.advance() && render());
      } else if (res === "won") {
        onArrow = null;
        showPath = true;
        draw();
        sounds.good();
        sayIn(banner, "★ You crossed every bridge to the pizza!", true);
        later(1400, () => won(`Great memory! You crossed all ${game.bridges.length} Gonzo trails with ${missCount(game.misses)}!`));
      } else if (res === "lost") {
        onArrow = null;
        showPath = true;
        draw();
        sounds.wrong();
        sayIn(banner, "Out of misses! Fresh trail coming...");
        later(2200, gonzoTrail);
      }
    }

    const moveDir = (dir) => handleMove(game.move(dir), dir);
    const stepCell = (i) => handleMove(game.stepTo(i), "UP");

    function beginWalking() {
      if (!game.watching) return;
      game.startWalking();
      showPath = false;
      actionBtn.textContent = "💡 Peek Path (free)";
      sayIn(banner, `Walk ${b.hero.name} along the safe path with the arrows or click adjacent tiles!`);
      onArrow = moveDir;
      draw();
    }

    const arrows = { LEFT: "◀", UP: "▲", DOWN: "▼", RIGHT: "▶" };
    show(GAMES.GONZO_TRAIL.color, header("🌉 Gonzo Trail"), status, board, banner,
      el("div", { className: "row maze-keys" },
        ...Object.entries(arrows).map(([dir, icon]) => el("button", { textContent: icon, ariaLabel: dir.toLowerCase(), onclick: () => moveDir(dir) })),
        actionBtn));
    draw();
    actionBtn.focus();
    later(b.previewMs, beginWalking);
  }
  render();
}

// --- 15. Gonzo Spin ----------------------------------------------------------
function gonzoSpin() {
  const game = new G.GonzoSpin(artGonzos());
  const ringOrder = [0, 1, 2, 7, -1, 3, 6, 5, 4];

  function render() {
    const status = el("p", { className: "center progress" });
    const banner = el("p", { className: "banner", textContent: `Press STOP! right when the gold light lands on ${game.target.name}!` });
    const ringTiles = new Array(G.GonzoSpin.RING_SIZE);

    function doStop() {
      const res = game.stop();
      if (res === "ignored") return;
      const good = res === "hit" || res === "won";
      draw(good);
      if (res === "hit") {
        sounds.good();
        sayIn(banner, `★ Bullseye! Caught ${game.target.name}!`, true);
        later(950, () => game.nextRound() && render());
      } else if (res === "won") {
        sounds.good();
        sayIn(banner, `★ Bullseye! Caught ${game.target.name}!`, true);
        later(1200, () => won(`Perfect timing! You hit ${game.hits} Gonzo targets with ${missCount(game.misses)}!`));
      } else if (res === "miss") {
        sounds.wrong();
        sayIn(banner, `Stopped on ${game.ring[game.cursor].name}! Wait for ${game.target.name}...`);
        later(900, () => {
          if (game.resume()) {
            draw();
            tickLoop();
          }
        });
      } else if (res === "lost") {
        sounds.wrong();
        sayIn(banner, "Out of misses! Fresh spin coming...");
        later(2200, gonzoSpin);
      }
    }

    const cells = ringOrder.map((idx) => {
      if (idx === -1) {
        return el("div", { className: "spin-center", onclick: doStop },
          el("span", { className: "spin-tag", textContent: "🎯 TARGET" }),
          el("img", { src: imageUrl(game.target.imageKey), alt: game.target.name }));
      }
      const g = game.ring[idx];
      const tile = el("div", { className: "spin-tile", onclick: doStop },
        el("img", { src: imageUrl(g.imageKey), alt: g.name }));
      ringTiles[idx] = tile;
      return tile;
    });

    const stopBtn = el("button", { className: "spin-stop", textContent: "🎯  STOP!", onclick: doStop });

    function draw(resultGood = null) {
      status.textContent = `Hits ${game.hits}/${G.GonzoSpin.TARGET_HITS} · Misses left: ${G.GonzoSpin.MAX_MISSES - game.misses}`;
      ringTiles.forEach((tile, i) => {
        const active = i === game.cursor;
        tile.classList.toggle("active", active && resultGood === null);
        tile.classList.toggle("right", active && resultGood === true);
        tile.classList.toggle("wrong", active && resultGood === false);
      });
    }

    function tickLoop() {
      later(game.stepMs, () => {
        if (game.isOver || game.paused) return;
        game.tick();
        draw();
        tickLoop();
      });
    }

    show(GAMES.GONZO_SPIN.color, header("🎯 Gonzo Spin"), status,
      el("div", { className: "spin-grid" }, ...cells),
      el("div", { className: "row" }, stopBtn),
      banner);
    draw();
    stopBtn.focus();
    tickLoop();
  }
  render();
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
