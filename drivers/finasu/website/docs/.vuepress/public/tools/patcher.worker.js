// Runs the LKM patcher off the main thread. The image never leaves the tab.
// The matching kernel module is fetched from the newest release when a patch
// starts, so the site itself carries no modules.

const wasmUrl = new URL("./patcher.wasm", self.location.href).href;
const PROJECT = "LyraVoid/FinaSU";
const RELEASE_API = `https://api.github.com/repos/${PROJECT}/releases/latest`;
// Release downloads carry no CORS header, so they only load through a mirror.
// Same order the Manager uses (see data/network/GithubMirror.kt); re-measure
// before trusting it.
const MIRRORS = ["https://gh-proxy.com/", "https://hk.gh-proxy.com/"];
const LATEST_BASE = `https://github.com/${PROJECT}/releases/latest/download`;
// The release bundle names architectures after the kernel: arm64.
const BUNDLE_ARCH = { aarch64: "arm64", x86_64: "x86_64" };
const EOCD_SIG = 0x06054b50;
const CDIR_SIG = 0x02014b50;
const LOCAL_SIG = 0x04034b50;

let wasm = null;
let assets = null;
let bundle = null;

const memory = () => new Uint8Array(wasm.memory.buffer);

function copyIn(bytes) {
  const pointer = wasm.alloc(bytes.length);
  memory().set(bytes, pointer);
  return pointer;
}

function read(pointer, length) {
  return memory().slice(pointer, pointer + length);
}

const result = () => read(wasm.result_ptr(), wasm.result_len());
const errorText = () => new TextDecoder().decode(read(wasm.error_ptr(), wasm.error_len()));

function text(pointer, length) {
  return new TextDecoder().decode(read(pointer, pointer + length));
}

async function init() {
  const response = await fetch(wasmUrl, { cache: "no-cache" });
  if (!response.ok) throw new Error(`wasm_http_${response.status}`);
  const { instance } = await WebAssembly.instantiate(await response.arrayBuffer(), {});
  wasm = instance.exports;
  self.postMessage({ type: "ready" });
}

async function fetchAsset(path) {
  const response = await fetch(path, { cache: "force-cache" });
  if (!response.ok) throw new Error(`asset_http_${response.status}:${path}`);
  return new Uint8Array(await response.arrayBuffer());
}

async function releaseAssets() {
  if (assets) return assets;
  const meta = await fetch(RELEASE_API, { cache: "no-cache" });
  if (!meta.ok) throw new Error(`release_api_${meta.status}`);
  assets = (await meta.json()).assets ?? [];
  return assets;
}

async function fetchBytes(url, timeout = 25000, onProgress) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeout);
  try {
    const response = await fetch(url, { cache: "force-cache", signal: controller.signal });
    if (!response.ok) return null;
    if (!onProgress || !response.body) return new Uint8Array(await response.arrayBuffer());

    const total = Number(response.headers.get("content-length")) || 0;
    const reader = response.body.getReader();
    const chunks = [];
    let received = 0;
    for (;;) {
      const { done, value } = await reader.read();
      if (done) break;
      chunks.push(value);
      received += value.length;
      onProgress(received, total);
    }
    const out = new Uint8Array(received);
    let offset = 0;
    for (const chunk of chunks) {
      out.set(chunk, offset);
      offset += chunk.length;
    }
    return out;
  } catch {
    return null;
  } finally {
    clearTimeout(timer);
  }
}

// Splits the download phase of the progress bar across the files it fetches.
function downloadProgress(from, span) {
  let last = 0;
  return (received, total) => {
    const now = Date.now();
    if (now - last < 120) return;
    last = now;
    const percent = total ? from + (span * received) / total : from;
    self.postMessage({
      type: "progress",
      percent: Math.min(from + span, Math.round(percent)),
      message: "download_assets",
    });
  };
}

// Mirrors answer 200 with an error page when they rate-limit or misbehave, so
// whatever comes back has to look like the file before it is used.
async function fetchMirrored(url, timeout, onProgress, validate) {
  for (const prefix of MIRRORS) {
    const bytes = await fetchBytes(`${prefix.replace(/\/+$/, "")}/${url}`, timeout, onProgress);
    if (bytes && (!validate || validate(bytes))) return bytes;
  }
  const direct = await fetchBytes(url, timeout, onProgress);
  return direct && (!validate || validate(direct)) ? direct : null;
}

const isElf = (bytes) =>
  bytes.length > 4 && bytes[0] === 0x7f && bytes[1] === 0x45 && bytes[2] === 0x4c && bytes[3] === 0x46;
const isZip = (bytes) => bytes.length > 4 && bytes[0] === 0x50 && bytes[1] === 0x4b;

async function fetchReleased(name, onProgress) {
  return fetchMirrored(`${LATEST_BASE}/${name}`, 25000, onProgress, isElf);
}

async function releaseBundle(onProgress) {
  if (bundle) {
    onProgress?.(1, 1);
    return bundle;
  }
  const asset = (await releaseAssets()).find((entry) => entry.name.endsWith("_kernel-bundle.zip"));
  if (!asset) throw new Error("release_bundle_missing");
  const bytes = await fetchMirrored(asset.browser_download_url, 180000, onProgress, isZip);
  if (!bytes) throw new Error("release_bundle_unreachable");
  bundle = bytes;
  return bundle;
}

function inflate(zip, view, offset, method, compressed, size) {
  if (view.getUint32(offset, true) !== LOCAL_SIG) throw new Error("zip_local_header_broken");
  const start = offset + 30 + view.getUint16(offset + 26, true) + view.getUint16(offset + 28, true);
  const payload = zip.subarray(start, start + compressed);
  if (method === 0) return payload;
  if (method !== 8) throw new Error(`zip_compression_${method}`);
  return new Response(new Blob([payload]).stream().pipeThrough(new DecompressionStream("deflate-raw")))
    .arrayBuffer()
    .then((buffer) => {
      const out = new Uint8Array(buffer);
      if (out.length !== size) throw new Error("zip_entry_size_mismatch");
      return out;
    });
}

async function readEntry(zip, suffix) {
  const view = new DataView(zip.buffer, zip.byteOffset, zip.byteLength);
  const floor = Math.max(0, zip.length - 22 - 0xffff);
  let eocd = -1;
  for (let pos = zip.length - 22; pos >= floor; pos -= 1) {
    if (view.getUint32(pos, true) === EOCD_SIG) {
      eocd = pos;
      break;
    }
  }
  if (eocd < 0) throw new Error("zip_end_of_directory_missing");

  const entries = view.getUint16(eocd + 10, true);
  let offset = view.getUint32(eocd + 16, true);
  const decoder = new TextDecoder();
  for (let i = 0; i < entries; i += 1) {
    if (view.getUint32(offset, true) !== CDIR_SIG) throw new Error("zip_central_directory_broken");
    const nameLength = view.getUint16(offset + 28, true);
    const extraLength = view.getUint16(offset + 30, true);
    const commentLength = view.getUint16(offset + 32, true);
    const name = decoder.decode(zip.subarray(offset + 46, offset + 46 + nameLength));
    if (name.endsWith(suffix)) {
      return inflate(
        zip,
        view,
        view.getUint32(offset + 42, true),
        view.getUint16(offset + 10, true),
        view.getUint32(offset + 20, true),
        view.getUint32(offset + 24, true),
      );
    }
    offset += 46 + nameLength + extraLength + commentLength;
  }
  throw new Error(`zip_entry_missing_${suffix}`);
}

async function detect(image) {
  const pointer = copyIn(image);
  if (wasm.detect_kmi(pointer, image.length) !== 1) {
    self.postMessage({ type: "kmi_required", reason: errorText() });
    return;
  }
  self.postMessage({ type: "kmi", kmi: text(wasm.result_ptr(), wasm.result_len()) });
}

async function patch(message) {
  const { image, kmi, arch } = message;
  self.postMessage({ type: "progress", percent: 25, message: "download_assets" });
  const dir = BUNDLE_ARCH[arch] ?? arch;
  const bundleProgress = downloadProgress(25, 25);
  const module =
    (await fetchReleased(`${arch}_${kmi}_kernelsu.ko`, downloadProgress(25, 12))) ??
    (await readEntry(await releaseBundle(bundleProgress), `${dir}/${kmi}_kernelsu.ko`));
  const init =
    (await fetchReleased(`${arch}_ksuinit`, downloadProgress(37, 13))) ??
    (await readEntry(await releaseBundle(bundleProgress), `${dir}/ksuinit`).catch(() => null)) ??
    (await fetchAsset(`/lkm/${arch}/ksuinit`));

  self.postMessage({ type: "progress", percent: 55, message: "inject_lkm" });
  const imagePointer = copyIn(image);
  const modulePointer = copyIn(module);
  const initPointer = copyIn(init);
  if (wasm.patch_lkm(imagePointer, image.length, modulePointer, module.length, initPointer, init.length) !== 1) {
    throw new Error(errorText());
  }

  self.postMessage({ type: "progress", percent: 95, message: "repack_image" });
  const output = result();
  self.postMessage({ type: "done", buffer: output.buffer }, [output.buffer]);
}

const ready = init().catch((error) => {
  self.postMessage({ type: "error", message: error?.message || String(error) });
  throw error;
});

self.onmessage = async ({ data }) => {
  try {
    await ready;
    if (data.type === "detect") await detect(new Uint8Array(data.image));
    else if (data.type === "patch") await patch({ ...data, image: new Uint8Array(data.image) });
  } catch (error) {
    self.postMessage({ type: "error", message: error?.message || String(error) });
  }
};
