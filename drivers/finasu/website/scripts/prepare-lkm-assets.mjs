#!/usr/bin/env node
// Stages the browser patcher and the ksuinit helper the patcher injects.
// The kernel modules are not staged: the worker reads them from the newest
// GitHub release bundle at patch time.

import { spawnSync } from "node:child_process";
import { copyFileSync, existsSync, mkdirSync, readdirSync, rmSync } from "node:fs";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const website = resolve(dirname(fileURLToPath(import.meta.url)), "..");
const source = resolve(website, "..", "userspace", "ksud", "bin");
const publicDir = resolve(website, "docs", ".vuepress", "public");
const assetDir = join(publicDir, "lkm");
const wasmDir = join(website, "tools", "lkm-patcher");
const toolDir = join(publicDir, "tools");
const arches = ["aarch64", "x86_64"];

function fail(message) {
  console.error(`lkm assets: ${message}`);
  process.exit(1);
}

const wasm = join(wasmDir, "target", "wasm32-unknown-unknown", "release", "lkm_patcher.wasm");
const stagedWasm = join(toolDir, "patcher.wasm");
// The built wasm is committed so a host without a Rust toolchain (a CI site
// build, for instance) can still produce the patcher. LKM_REBUILD_WASM=1
// forces a rebuild after changing tools/lkm-patcher.
if (process.env.LKM_REBUILD_WASM === "1" || !existsSync(stagedWasm)) {
  const build = spawnSync(
    "cargo",
    ["build", "--release", "--target", "wasm32-unknown-unknown", "--manifest-path", join(wasmDir, "Cargo.toml")],
    { stdio: "inherit" },
  );
  if (build.error) fail(`cannot run cargo: ${build.error.message}`);
  if (build.status !== 0) fail("the wasm build failed");
  if (!existsSync(wasm)) fail(`missing ${wasm}`);
  mkdirSync(toolDir, { recursive: true });
  copyFileSync(wasm, stagedWasm);
}

rmSync(assetDir, { recursive: true, force: true });
const staged = [];

for (const arch of arches) {
  const init = join(source, arch, "ksuinit");
  if (!existsSync(init)) {
    console.warn(`lkm assets: skipping ${arch}, no ksuinit in ${dirname(init)}`);
    continue;
  }
  mkdirSync(join(assetDir, arch), { recursive: true });
  copyFileSync(init, join(assetDir, arch, "ksuinit"));
  staged.push(arch);
}

if (staged.length === 0) fail(`no ksuinit under ${source}; run ./build.sh ksuinit`);

const size = staged.reduce((total, arch) => total + readdirSync(join(assetDir, arch)).length, 0);
console.log(`lkm assets: ksuinit for ${staged.join(", ")}, wasm ready (${size} files staged)`);
