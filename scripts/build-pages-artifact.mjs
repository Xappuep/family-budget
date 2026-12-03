#!/usr/bin/env node
/**
 * Build a local Pages artifact from the allowlist (no deploy).
 */
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const root = path.resolve(__dirname, "..");
const allowlistPath = path.join(root, "scripts", "pages-allowlist.txt");
const outDir = path.join(root, ".pages-artifact");

const allow = fs
  .readFileSync(allowlistPath, "utf8")
  .split(/\r?\n/)
  .map((l) => l.trim())
  .filter((l) => l && !l.startsWith("#"));

fs.rmSync(outDir, { recursive: true, force: true });
fs.mkdirSync(outDir, { recursive: true });

for (const rel of allow) {
  const src = path.join(root, rel);
  const dst = path.join(outDir, rel);
  if (!fs.existsSync(src)) {
    if (rel === ".nojekyll") {
      fs.writeFileSync(dst, "");
      continue;
    }
    console.error("Missing source file:", rel);
    process.exit(1);
  }
  fs.mkdirSync(path.dirname(dst), { recursive: true });
  fs.copyFileSync(src, dst);
}

console.log(`Built ${allow.length} files into ${outDir}`);
