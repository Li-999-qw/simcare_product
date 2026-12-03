<script setup>
import { onMounted, onUnmounted, ref } from "vue";
import CaseModal from "../cases/CaseModal.vue";
import { hydrateReport } from "./report-api";
const props = defineProps({
  report: { type: Object, required: true },
  patient: { type: Object, required: true },
  allowImportConclusion: Boolean,
});
const emit = defineEmits(["close", "pacs", "import-conclusion"]);
const paper = ref(null),
  viewport = ref(null);

const renderer = ref(null),
  html = ref(""),
  error = ref("");
let payload,
  ready = false,
  alive = true;
function fitPaper() {
  const frame = paper.value,
    box = viewport.value;
  if (!frame || !box || !frame.contentDocument?.body) return;
  const doc = frame.contentDocument;
  const height = Math.max(
    1123,
    doc.body.scrollHeight,
    doc.documentElement.scrollHeight,
  );
  const width = 794;
  const scale = Math.min(
    (window.innerWidth - 48) / width,
    (window.innerHeight - 48) / height,
    1,
  );
  box.style.width = `${Math.ceil(width * scale)}px`;
  box.style.height = `${Math.ceil(height * scale)}px`;
  frame.style.height = `${height}px`;
  frame.style.transform = `scale(${scale})`;
  frame.style.left = "0";
  frame.style.top = "0";
}
function paperLoaded() {
  const doc = paper.value.contentDocument;
  const style = doc.createElement("style");
  style.textContent =
    "html,body{margin:0!important;padding:0!important;overflow:hidden!important}.sheet{margin:0!important;box-shadow:none!important}.toolbar{display:none!important}";
  doc.head.appendChild(style);
  if (props.report.kind === "check") {
    const actions = doc.createElement("div");
    actions.style.cssText =
      "display:flex;justify-content:flex-end;gap:10px;margin:0 0 12px";
    const button = doc.createElement("button");
    button.type = "button";
    button.textContent = "PACS阅片";
    button.disabled = !props.report.series?.length;
    button.style.cssText =
      "font:14px Microsoft YaHei,sans-serif;padding:8px 16px;border:1px solid #347f8e;border-radius:6px;background:#347f8e;color:white;cursor:pointer";
    if (button.disabled) button.style.opacity = ".4";
    button.addEventListener("click", () => emit("pacs"));
    if (props.allowImportConclusion) {
      const importButton = doc.createElement("button");
      importButton.type = "button";
      importButton.textContent = "导入结论";
      importButton.style.cssText = button.style.cssText;
      importButton.style.opacity = "1";
      importButton.disabled = !props.report.conclusion?.trim();
      if (importButton.disabled) {
        importButton.style.opacity = ".4";
        importButton.title = "报告尚未填写影像结论";
      }
      importButton.addEventListener("click", () => emit("import-conclusion"));
      actions.appendChild(importButton);
    }
    actions.appendChild(button);
    const heading = doc.querySelector(".sheet h1") || doc.querySelector("h1");
    if (heading) heading.after(actions);
  }
  doc
    .querySelectorAll("img")
    .forEach((img) => img.addEventListener("load", fitPaper, { once: true }));
  doc.fonts.ready.then(() => {
    if (alive) fitPaper();
  });

  fitPaper();
}
function render() {
  if (ready && payload) {
    const target = renderer.value.contentWindow;
    target.postMessage(
      { type: "REPORT_INIT", data: payload, readonly: true },
      window.location.origin,
    );
    target.postMessage({ type: "REPORT_RENDER" }, window.location.origin);
  }
}
function receive(event) {
  if (
    event.origin !== window.location.origin ||
    event.source !== renderer.value?.contentWindow
  )
    return;
  if (event.data?.type === "REPORT_READY") {
    ready = true;
    render();
  }
  if (event.data?.type === "REPORT_HTML") html.value = event.data.html;
}
onMounted(async () => {
  window.addEventListener("message", receive);
  window.addEventListener("resize", fitPaper);
  try {
    const data = await hydrateReport(
      { ...props.report, series: [] },
      props.patient,
    );
    if (alive) {
      payload = data;
      render();
    }
  } catch (e) {
    if (alive) error.value = e.message;
  }
});
onUnmounted(() => {
  alive = false;
  window.removeEventListener("resize", fitPaper);
  window.removeEventListener("message", receive);
});
</script>
<template>
  <CaseModal close-on-backdrop label="报告预览" @close="emit('close')"
    ><section class="report-preview-dialog">
      <p v-if="error" role="alert">{{ error }}</p>
      <p v-else-if="!html">正在加载报告…</p>
      <div v-if="html" ref="viewport" class="report-viewport">
        <iframe
          ref="paper"
          title="报告正文"
          :srcdoc="html"
          sandbox="allow-same-origin"
          class="report-paper"
          @load="paperLoaded"
        />
      </div>
      <iframe
        ref="renderer"
        :src="
          report.kind === 'check'
            ? '/reports/report_image.html'
            : '/reports/report_item.html'
        "
        title="报告渲染器"
        class="report-renderer"
        tabindex="-1"
        aria-hidden="true"
      /></section
  ></CaseModal>
</template>
<style scoped>
.report-preview-dialog {
  position: relative;
  width: fit-content;
  background: transparent;
  overflow: hidden;
  color: #203448;
  box-shadow: 0 12px 40px #07132630;
}
.report-viewport {
  position: relative;
  overflow: hidden;
  width: min(794px, calc(100vw - 48px));
  height: calc(100dvh - 48px);
}
.report-paper {
  position: absolute;
  display: block;
  width: 794px;
  height: 1123px;
  border: 0;
  transform-origin: top left;
}
.report-renderer {
  position: absolute;
  width: 1px;
  height: 1px;
  opacity: 0;
  pointer-events: none;
  border: 0;
}
.report-preview-dialog > p {
  padding: 28px;
  background: white;
  margin: 0;
}
</style>
