import crypto from "node:crypto";
import { spawnSync } from "node:child_process";

/**
 * Mints a new 32-byte static MCP bearer token:
 * - Copies the raw plaintext token directly to the Windows clipboard via clip.exe
 *   (never prints the plaintext token to stdout/logs).
 * - Prints ONLY the salted PBKDF2-SHA256 hash for Cloudflare secret MCP_BEARER_HASH.
 */
const token = "tvq_" + crypto.randomBytes(32).toString("hex");
const salt = crypto.randomBytes(16);
const derived = crypto.pbkdf2Sync(token, salt, 100000, 32, "sha256");
const hash = `pbkdf2$${salt.toString("hex")}$${derived.toString("hex")}`;

const clip = spawnSync("clip.exe", [], { input: token, encoding: "utf8" });
if (clip.error || clip.status !== 0) {
  console.error("Warning: failed to copy token to Windows clipboard via clip.exe");
  process.exit(1);
}

console.log("Plaintext MCP bearer token copied to Windows clipboard (not printed).");
console.log(`MCP_BEARER_HASH=${hash}`);
