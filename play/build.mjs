// Builds the browser version of TV Quest from the same Kotlin question bank the TV app uses.
import fs from "node:fs";
import path from "node:path";
import { execSync } from "node:child_process";
import { fileURLToPath } from "node:url";

const here = path.dirname(fileURLToPath(import.meta.url));
const repoRoot = path.resolve(here, "..");
const engineDir = path.join(repoRoot, "app/src/main/java/com/tvquest/screensaver/engine");
const publicDir = path.join(here, "public");
const distDir = path.join(here, "dist");
const read = (name) => fs.readFileSync(path.join(engineDir, name), "utf8");

const STR = String.raw`"((?:\\.|[^"\\])*)"`;
const unescape = (s) => s.replace(/\\(.)/g, "$1");

export function parseQuestions() {
  const src = ["ContentBank.kt", "ContentBankExtra.kt", "GonzoBank.kt"].map(read).join("\n");
  const rx = new RegExp(
    String.raw`MultipleChoiceQuestion\(\s*id = ${STR},\s*type = ChallengeType\.(\w+),\s*category = ${STR},\s*` +
      String.raw`prompt = ${STR},\s*choices = listOf\(\s*${STR},\s*${STR},\s*${STR},\s*${STR}\s*\),\s*` +
      String.raw`correctIndex = (\d),\s*hint = ${STR},\s*funFact = ${STR}(?:,\s*imageKey = ${STR})?`,
    "g"
  );
  const questions = [...src.matchAll(rx)].map((m) => ({
    id: m[1],
    type: m[2],
    category: unescape(m[3]),
    prompt: unescape(m[4]),
    choices: m.slice(5, 9).map(unescape),
    correctIndex: Number(m[9]),
    hint: unescape(m[10]),
    funFact: unescape(m[11]),
    imageKey: m[12] || "",
  }));
  const expected = src.split(/MultipleChoiceQuestion\(\s*id = /).length - 1;
  if (questions.length !== expected) throw new Error(`Parsed ${questions.length} of ${expected} questions`);
  return questions;
}

export function parseRoster() {
  const src = read("GonzoRoster.kt");
  const tiers = src.split("GonzoTier(").slice(1).flatMap((block) => {
    const head = new RegExp(String.raw`^\s*${STR}, ${STR}`).exec(block);
    if (!head) return [];
    const gonzos = [...block.matchAll(new RegExp(String.raw`GonzoCharacter\(${STR}(?:, ${STR})?\)`, "g"))];
    return [{ name: head[1], color: head[2], gonzos: gonzos.map((g) => ({ name: g[1], imageKey: g[2] || "" })) }];
  });
  const total = tiers.reduce((n, t) => n + t.gonzos.length, 0);
  if (tiers.length !== 9 || total !== 30) throw new Error(`Parsed ${total} Gonzos in ${tiers.length} tiers`);
  // Bonus sits beside Epic, like the TV gallery, so everything fits one screen
  const bonus = tiers.pop();
  tiers.splice(tiers.findIndex((t) => t.name === "Epic") + 1, 0, bonus);
  return tiers;
}

function buildSha() {
  const envSha = (process.env.CF_PAGES_COMMIT_SHA || "").trim();
  if (envSha) return envSha.slice(0, 7);
  try {
    return execSync("git rev-parse --short HEAD", { cwd: repoRoot }).toString().trim() || "dev";
  } catch {
    return "dev";
  }
}

function build() {
  const questions = parseQuestions();
  const gonzoSrc = path.join(repoRoot, "web/public/gonzo");
  const images = Object.fromEntries(fs.readdirSync(gonzoSrc).map((f) => [path.parse(f).name, `/gonzo/${f}`]));
  // Existing custom question key for the hand-made Pizza Gonzo (same mapping as the TV app)
  images.gen_mxxvxh2g0a76dc = images.gonzo_pizza;

  const sha = buildSha();
  fs.mkdirSync(path.join(distDir, "gonzo"), { recursive: true });
  for (const f of ["engine.js", "_worker.js"]) {
    fs.copyFileSync(path.join(publicDir, f), path.join(distDir, f));
  }
  const appJs = fs.readFileSync(path.join(publicDir, "app.js"), "utf8")
    .replace('"./engine.js"', `"./engine.js?v=${sha}"`)
    .replace('"/content.json"', `"/content.json?v=${sha}"`);
  fs.writeFileSync(path.join(distDir, "app.js"), appJs);
  for (const f of fs.readdirSync(gonzoSrc)) {
    fs.copyFileSync(path.join(gonzoSrc, f), path.join(distDir, "gonzo", f));
  }
  fs.writeFileSync(path.join(distDir, "content.json"), JSON.stringify({ questions, tiers: parseRoster(), images }));
  const html = fs.readFileSync(path.join(publicDir, "index.html"), "utf8").replaceAll("__BUILD_SHA__", sha);
  fs.writeFileSync(path.join(distDir, "index.html"), html);
  console.log(`Built play/dist (${questions.length} questions, Build ${sha})`);
}

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) build();
