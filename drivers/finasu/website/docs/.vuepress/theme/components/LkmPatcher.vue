<script setup>
import { computed, onMounted, onUnmounted, ref, shallowRef } from "vue";
import { usePageLang } from "vuepress/client";

const STRINGS = {
  zh: {
    title: "在线修补 LKM",
    idle: "正在加载工具…",
    ready: "工具已就绪",
    working: "正在处理…",
    desc: "镜像只在这个标签页里处理；ksuinit 从本站读取，匹配的驱动取自 GitHub 发布包。",
    drop: "待修补镜像",
    dropHint: "拖入 .img 文件，或",
    browse: "选择镜像",
    replace: "更换",
    chooseKmi: "请选择 KMI",
    chosen: "已选择",
    imageLabel: "镜像",
    kmi: "没有从镜像里读到内核信息。选择 KMI 与架构后继续。",
    archLabel: "架构",
    start: "修补并下载",
    stages: {
      download_assets: "正在下载 ksuinit 与匹配的驱动",
      inject_lkm: "正在注入 ksuinit 与 kernelsu.ko",
      repack_image: "正在重新打包启动镜像",
    },
    done: "修补完成，已开始下载。可以放入下一个镜像。",
    failed: "处理失败",
    logs: "修补日志",
    errors: {
      magisk_patched: "这个镜像已经被 Magisk 修补过，请先刷回原厂镜像。",
      no_kernel_in_image: "镜像里没有内核，选择 KMI 后继续。",
      parse_boot_image: "无法解析这个镜像，确认它是 boot / init_boot / vendor_boot。",
      kmi_not_found: "没有从内核里识别到 KMI。",
    },
    warn: "刷写错误或不匹配的镜像可能导致设备无法启动。请先备份原厂镜像，并确认与当前系统版本一致。",
  },
  en: {
    title: "Online LKM patching",
    idle: "Loading tool…",
    ready: "Tool ready",
    working: "Working…",
    desc: "The image is processed in this tab only; ksuinit comes from this site and the matching driver is taken from the GitHub release bundle.",
    drop: "Image to patch",
    dropHint: "Drop an .img file or",
    browse: "choose an image",
    replace: "Replace",
    chooseKmi: "Choose a KMI",
    chosen: "Selected",
    imageLabel: "Image",
    kmi: "No kernel information was found in this image. Choose a KMI and architecture to continue.",
    archLabel: "Architecture",
    start: "Patch and download",
    stages: {
      download_assets: "Downloading ksuinit and the matching driver",
      inject_lkm: "Injecting ksuinit and kernelsu.ko",
      repack_image: "Repacking the boot image",
    },
    done: "Patch complete, download started. Drop the next image when ready.",
    failed: "Patch failed",
    logs: "Patch log",
    errors: {
      magisk_patched: "This image is already patched by Magisk. Flash the stock image first.",
      no_kernel_in_image: "This image carries no kernel. Choose a KMI to continue.",
      parse_boot_image: "Cannot parse this image. Make sure it is a boot / init_boot / vendor_boot image.",
      kmi_not_found: "No KMI could be read from the kernel.",
    },
    warn: "Flashing a wrong or mismatched image can keep the device from booting. Back up the stock image first and make sure it matches the installed system.",
  },
};

const pageLang = usePageLang();
const zh = computed(() => String(pageLang.value ?? "").toLowerCase().startsWith("zh"));
const t = computed(() => (zh.value ? STRINGS.zh : STRINGS.en));

const input = ref(null);
const worker = shallowRef(null);
const ready = ref(false);
const busy = ref(false);
const percent = ref(0);
const stage = ref("");
const logs = ref([]);
const file = ref(null);
const dragging = ref(false);
const failed = ref(false);
const done = ref(false);
const kmi = ref("");
const arch = ref("aarch64");
const SUPPORTED_ARCHS = ["aarch64", "x86_64"];
const SUPPORTED_KMIS = [
  "android12-5.10",
  "android13-5.10",
  "android13-5.15",
  "android14-5.15",
  "android14-6.1",
  "android15-6.6",
  "android16-6.12",
  "android17-6.18-kg5",
  "android17-6.18-kg6",
];
const kmiRequired = ref(false);

let dragDepth = 0;

const status = computed(() => {
  if (failed.value) return `${t.value.failed}：${stage.value}`;
  if (busy.value) return t.value.stages[stage.value] ?? t.value.working;
  if (done.value) return t.value.done;
  if (kmiRequired.value) return t.value.kmi;
  return "";
});

function log(message) {
  logs.value.push(`[${new Date().toLocaleTimeString()}] ${message}`);
}

function reset() {
  kmi.value = "";
  busy.value = false;
  failed.value = false;
  done.value = false;
  kmiRequired.value = false;
  percent.value = 0;
  stage.value = "";
  logs.value = [];
}

function download(buffer, name) {
  const url = URL.createObjectURL(new Blob([buffer], { type: "application/octet-stream" }));
  const link = document.createElement("a");
  link.href = url;
  link.download = `patched_${name}`;
  link.click();
  URL.revokeObjectURL(url);
  percent.value = 100;
  done.value = true;
  busy.value = false;
  log(t.value.done);
}

function fail(message) {
  const key = Object.keys(t.value.errors).find((name) => message.includes(name));
  const reason = key ? t.value.errors[key] : message;
  busy.value = false;
  failed.value = true;
  stage.value = reason;
  percent.value = 0;
  log(`${t.value.failed}: ${message}`);
}

function handle({ data }) {
  switch (data.type) {
    case "ready":
      ready.value = true;
      log(t.value.ready);
      break;
    case "progress":
      percent.value = data.percent;
      stage.value = data.message;
      log(`${data.percent}% ${t.value.stages[data.message] ?? data.message}`);
      break;
    case "kmi":
      log(`KMI: ${data.kmi}`);
      patch(data.kmi);
      break;
    case "kmi_required":
      busy.value = false;
      kmiRequired.value = true;
      percent.value = 0;
      log(`${t.value.kmi} (${data.reason})`);
      break;
    case "done":
      download(data.buffer, file.value?.name ?? "image.img");
      break;
    case "error":
      fail(data.message);
      break;
  }
}

function patch(selected = kmi.value) {
  if (!file.value || !selected || busy.value) return;
  busy.value = true;
  failed.value = false;
  done.value = false;
  kmiRequired.value = false;
  log(`${selected} · ${arch.value}`);
  file.value.arrayBuffer().then((buffer) => {
    worker.value?.postMessage({ type: "patch", image: buffer, kmi: selected, arch: arch.value }, [buffer]);
  });
}

function pick(chosen) {
  if (!chosen || busy.value) return;
  file.value = chosen;
  reset();
  log(`${t.value.chosen} ${chosen.name} (${(chosen.size / 1048576).toFixed(1)} MiB)`);
  chosen.arrayBuffer().then((buffer) => {
    worker.value?.postMessage({ type: "detect", image: buffer }, [buffer]);
  });
}

function onInput(event) {
  pick(event.target.files?.[0] ?? null);
  if (event.target.value) event.target.value = "";
}

function onDrop(event) {
  event.preventDefault();
  dragDepth = 0;
  dragging.value = false;
  pick(event.dataTransfer?.files?.[0] ?? null);
}

function onDragEnter(event) {
  event.preventDefault();
  dragDepth += 1;
  dragging.value = true;
}

function onDragLeave(event) {
  event.preventDefault();
  dragDepth = Math.max(0, dragDepth - 1);
  if (dragDepth === 0) dragging.value = false;
}


onMounted(() => {
  worker.value = new Worker("/tools/patcher.worker.js");
  worker.value.onmessage = handle;
  worker.value.onerror = (event) => fail(event.message);
});

onUnmounted(() => worker.value?.terminate());
</script>

<template>
  <section class="lkm-patcher">
    <header class="lkm-patcher__head">
      <h3>{{ t.title }}</h3>
      <span v-if="!busy && !failed" class="lkm-patcher__readiness">{{ ready ? t.ready : t.idle }}</span>
    </header>

    <div class="lkm-patcher__body">
      <input ref="input" type="file" hidden accept=".img,application/octet-stream" @change="onInput" />
      <p class="lkm-patcher__desc">{{ t.desc }}</p>

      <div
        v-if="!file"
        class="lkm-patcher__drop"
        :class="{ dragging }"
        @dragenter="onDragEnter"
        @dragover.prevent="dragging = true"
        @dragleave="onDragLeave"
        @drop="onDrop"
      >
        <svg class="lkm-patcher__icon" width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
          <path d="M5 4h9l5 5v11H5z M14 4v5h5 M9 15h6" />
        </svg>
        <span class="lkm-patcher__hint">{{ t.drop }}</span>
        <span class="lkm-patcher__sub">{{ t.dropHint }} <button type="button" @click="input.click()">{{ t.browse }}</button></span>
      </div>

      <template v-else>
        <div class="lkm-patcher__fields">
          <label class="lkm-patcher__image">
            <span>{{ t.imageLabel }}</span>
            <span class="value">
              <strong :title="file.name">{{ file.name }}</strong>
              <button v-if="!busy" type="button" @click="input.click()">{{ t.replace }}</button>
            </span>
          </label>
          <label>
            <span>{{ t.archLabel }}</span>
            <select v-model="arch" @change="kmi = ''">
              <option v-for="name in SUPPORTED_ARCHS" :key="name" :value="name">{{ name }}</option>
            </select>
          </label>
          <label>
            <span>KMI</span>
            <select v-model="kmi">
              <option value="" disabled>{{ t.chooseKmi }}</option>
              <option v-for="name in SUPPORTED_KMIS" :key="name" :value="name">{{ name }}</option>
            </select>
          </label>
        </div>
        <button class="lkm-patcher__go" type="button" :disabled="!kmi || busy" @click="patch()">
          {{ busy ? t.working : t.start }}
        </button>
      </template>

      <div v-if="busy && percent" class="lkm-patcher__progress">
        <progress :value="percent" max="100" :aria-label="status" />
        <span class="value">{{ percent }}%</span>
      </div>

      <div role="status" class="lkm-patcher__status" :class="{ error: failed }">{{ status }}</div>

      <details v-if="logs.length" class="lkm-patcher__logs">
        <summary>{{ t.logs }} ({{ logs.length }})</summary>
        <pre>{{ logs.join("\n") }}</pre>
      </details>
    </div>

    <footer class="lkm-patcher__warn">
      <span>{{ t.warn }}</span>
    </footer>
  </section>
</template>

<style scoped>
.lkm-patcher {
  margin: 24px 0;
  border: 1px solid var(--vp-c-divider);
  border-radius: 8px;
  background: var(--vp-c-bg-alt);
  overflow: hidden;
}

.lkm-patcher__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 20px;
  border-bottom: 1px solid var(--vp-c-divider);
}

.lkm-patcher__head h3 {
  margin: 0;
  padding: 0;
  border: 0;
  font-size: 1rem;
  font-weight: 600;
}

.lkm-patcher__readiness {
  font-size: 0.8rem;
  color: var(--vp-c-text-2);
  text-align: right;
}

.lkm-patcher__body {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 20px;
}

.lkm-patcher__desc {
  margin: 0;
  font-size: 0.86rem;
  line-height: 1.6;
  color: var(--vp-c-text-2);
}

.lkm-patcher__drop {
  display: grid;
  justify-items: center;
  align-content: center;
  min-height: 130px;
  gap: 6px;
  padding: 16px;
  border: 1px dashed var(--vp-c-text-3);
  border-radius: 6px;
  text-align: center;
  overflow-wrap: anywhere;
}

.lkm-patcher__drop.dragging {
  border-color: var(--vp-c-brand-1);
  background: var(--vp-c-bg-soft);
}

.lkm-patcher__icon,
.lkm-patcher__drop button {
  color: var(--vp-c-brand-1);
}

.lkm-patcher__hint {
  font-size: 0.95rem;
  font-weight: 600;
}

.lkm-patcher__sub {
  font-size: 0.85rem;
  color: var(--vp-c-text-2);
}

.lkm-patcher__sub button {
  min-height: 32px;
  text-decoration: underline;
  text-underline-offset: 3px;
  cursor: pointer;
}

.lkm-patcher__fields {
  display: grid;
  grid-template-columns: minmax(0, 1.6fr) minmax(0, 1fr) minmax(0, 1.2fr);
  align-items: end;
  gap: 10px;
}

.lkm-patcher__fields label {
  display: block;
  min-width: 0;
  font-size: 0.78rem;
  color: var(--vp-c-text-2);
}

.lkm-patcher__image .value {
  display: flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
  min-height: 40px;
}

.lkm-patcher__image strong {
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  font-size: 0.9rem;
}

.lkm-patcher__image button {
  flex: none;
  height: 30px;
  padding: 0 10px;
  border: 1px solid var(--vp-c-divider);
  border-radius: 6px;
  color: var(--vp-c-text-2);
  font-size: 0.78rem;
  cursor: pointer;
}

.lkm-patcher__image button:hover {
  border-color: var(--vp-c-brand-1);
  color: var(--vp-c-brand-1);
}

.lkm-patcher__fields select {
  display: block;
  width: 100%;
  height: 40px;
  margin-top: 5px;
  padding: 0 8px;
  appearance: auto;
  border: 1px solid var(--vp-c-divider);
  border-radius: 6px;
  background: var(--vp-c-bg);
  color: var(--vp-c-text-1);
  font-size: 0.85rem;
}

.lkm-patcher__go {
  height: 40px;
  border: 0;
  border-radius: 6px;
  background: var(--vp-c-brand-1);
  color: var(--vp-c-bg);
  font-size: 0.86rem;
  font-weight: 600;
  cursor: pointer;
}

.lkm-patcher__go:disabled {
  background: var(--vp-c-bg-soft);
  color: var(--vp-c-text-2);
  cursor: default;
}

.lkm-patcher :is(button, select, summary):focus-visible {
  outline: 2px solid var(--vp-c-brand-1);
  outline-offset: 3px;
}

.lkm-patcher__progress {
  display: flex;
  align-items: center;
  gap: 12px;
}

.lkm-patcher__progress progress {
  flex: 1;
  min-width: 0;
  height: 6px;
  accent-color: var(--vp-c-brand-1);
}

.lkm-patcher__progress .value {
  min-width: 44px;
  text-align: right;
  font-size: 0.78rem;
  font-variant-numeric: tabular-nums;
  color: var(--vp-c-text-2);
}

.lkm-patcher__status {
  font-size: 0.84rem;
  color: var(--vp-c-text-2);
  overflow-wrap: anywhere;
}

.lkm-patcher__status:empty {
  margin-top: -14px;
}

.lkm-patcher__status.error {
  color: var(--vp-c-danger-1);
}

.lkm-patcher__logs summary {
  font-size: 0.8rem;
  color: var(--vp-c-text-2);
  cursor: pointer;
}

.lkm-patcher__logs pre {
  max-height: 220px;
  overflow: auto;
  margin: 8px 0 0;
  padding: 12px;
  border-radius: 8px;
  background: var(--vp-c-bg);
  font-size: 0.76rem;
  line-height: 1.6;
}

.lkm-patcher__warn {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px 16px;
  padding: 14px 20px;
  border-top: 1px solid var(--vp-c-divider);
  font-size: 0.8rem;
  line-height: 1.6;
  color: var(--vp-c-text-2);
}

.lkm-patcher__warn code {
  flex-shrink: 0;
  font-size: 0.74rem;
  color: var(--vp-c-text-3);
  background: none;
  padding: 0;
}

@media (max-width: 560px) {
  .lkm-patcher__fields {
    grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  }

  .lkm-patcher__image {
    grid-column: 1 / -1;
  }
}

@media (max-width: 340px) {
  .lkm-patcher__fields {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
