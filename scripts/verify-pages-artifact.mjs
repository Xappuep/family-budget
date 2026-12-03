#!/usr/bin/env node
/**
 * Local verification of a GitHub Pages allowlist artifact.
 * Does NOT deploy and does NOT change Pages settings.
 *
 * Usage:
 *   node scripts/verify-pages-artifact.mjs [artifactDir]
 * Default artifactDir: .pages-artifact (created next to repo root)
 */
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const root = path.resolve(__dirname, "..");
const allowlistPath = path.join(root, "scripts", "pages-allowlist.txt");
const artifactDir = path.resolve(process.argv[2] || path.join(root, ".pages-artifact"));

const forbidNamePatterns = [
  /^android$/i,
  /^\.local-secrets$/i,
  /^docs$/i,
  /^LICENSE_MANAGER/i,
  /license-manager/i,
  /\.apk$/i,
  /\.aab$/i,
  /\.jks$/i,
  /\.keystore$/i,
  /^local\.properties$/i,
  /^signing\.properties$/i,
  /\.zip$/i,
  /^\.gradle$/i,
  /^build$/i,
  /^owner/i,
  /registry/i,
  /financial.*\.json$/i,
  /\.env$/i,
];

function readAllowlist() {
  return fs
    .readFileSync(allowlistPath, "utf8")
    .split(/\r?\n/)
    .map((l) => l.trim())
    .filter((l) => l && !l.startsWith("#"));
}

function walk(dir, base = dir, out = []) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const abs = path.join(dir, entry.name);
    const rel = path.relative(base, abs).split(path.sep).join("/");
    if (entry.isDirectory()) walk(abs, base, out);
    else out.push(rel);
  }
  return out;
}

function main() {
  const allow = new Set(readAllowlist());
  if (!fs.existsSync(artifactDir)) {
    console.error(`Artifact dir missing: ${artifactDir}`);
    console.error("Create it first (see docs/android/STAGE_10_2_2_ANDROID_SCAFFOLD.md).");
    process.exit(2);
  }
  const files = walk(artifactDir);
  const extras = files.filter((f) => !allow.has(f));
  const missing = [...allow].filter((f) => !files.includes(f));
  const forbidden = files.filter((f) =>
    forbidNamePatterns.some((re) => re.test(path.basename(f)) || re.test(f.split("/")[0])),
  );

  let failed = false;
  if (extras.length) {
    failed = true;
    console.error("FAIL: files not on allowlist:");
    for (const f of extras) console.error("  +", f);
  }
  if (missing.length) {
    failed = true;
    console.error("FAIL: allowlisted files missing from artifact:");
    for (const f of missing) console.error("  -", f);
  }
  if (forbidden.length) {
    failed = true;
    console.error("FAIL: forbidden artifact entries:");
    for (const f of forbidden) console.error("  !", f);
  }
  if (failed) process.exit(1);
  console.log(`OK: ${files.length} files match allowlist; no forbidden paths.`);
}

main();
