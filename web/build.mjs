import fs from "node:fs";
import path from "node:path";
import { execSync } from "node:child_process";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const repoRoot = path.resolve(__dirname, "..");
const engineDir = path.join(
  repoRoot,
  "app",
  "src",
  "main",
  "java",
  "com",
  "tvquest",
  "screensaver",
  "engine"
);
const contentFiles = [
  path.join(engineDir, "ContentBank.kt"),
  path.join(engineDir, "ContentBankExtra.kt"),
  path.join(engineDir, "GonzoBank.kt"),
];
const publicDir = path.join(__dirname, "public");
const distDir = path.join(__dirname, "dist");

function getBuildSha() {
  const envSha = (process.env.CF_PAGES_COMMIT_SHA || "").trim();
  if (envSha) return envSha.slice(0, 7);
  try {
    return execSync("git rev-parse --short HEAD", { cwd: repoRoot }).toString().trim() || "dev";
  } catch {
    return "dev";
  }
}

const src = contentFiles.map((f) => fs.readFileSync(f, "utf8")).join("\n");
const rx =
  /MultipleChoiceQuestion\(\s*id = "([^"]+)",\s*type = ChallengeType\.(\w+),\s*category = "([^"]+)",\s*prompt = "([^"]+)",\s*choices = listOf\((.*?)\),\s*correctIndex = (\d+),([\s\S]*?)\)/g;

const items = [];
let match;
while ((match = rx.exec(src)) !== null) {
  const choices = [...match[5].matchAll(/"([^"]+)"/g)].map((c) => c[1]);
  const imgMatch = /imageKey\s*=\s*"([^"]*)"/.exec(match[7] || "");
  items.push({
    id: match[1],
    type: match[2],
    category: match[3],
    prompt: match[4],
    choices,
    correctIndex: Number(match[6]),
    imageKey: imgMatch ? imgMatch[1] : "",
  });
}

if (items.length < 150) {
  throw new Error(`Expected >= 150 questions from ContentBank, parsed ${items.length}`);
}

fs.mkdirSync(distDir, { recursive: true });
const catalogJson = JSON.stringify(items, null, 2) + "\n";
fs.writeFileSync(path.join(publicDir, "catalog.json"), catalogJson, "utf8");
fs.writeFileSync(path.join(distDir, "catalog.json"), catalogJson, "utf8");

const sha = getBuildSha();
const indexHtml = fs.readFileSync(path.join(publicDir, "index.html"), "utf8").replace("__BUILD_SHA__", sha);
fs.writeFileSync(path.join(distDir, "index.html"), indexHtml, "utf8");
fs.copyFileSync(path.join(publicDir, "_worker.js"), path.join(distDir, "_worker.js"));
fs.copyFileSync(path.join(publicDir, "mcp.js"), path.join(distDir, "mcp.js"));

const gonzoSrcDir = path.join(publicDir, "gonzo");
const gonzoDistDir = path.join(distDir, "gonzo");
if (fs.existsSync(gonzoSrcDir)) {
  fs.mkdirSync(gonzoDistDir, { recursive: true });
  for (const file of fs.readdirSync(gonzoSrcDir)) {
    fs.copyFileSync(path.join(gonzoSrcDir, file), path.join(gonzoDistDir, file));
  }
}

console.log(`Built web/dist (${items.length} catalog items, Build ${sha})`);
