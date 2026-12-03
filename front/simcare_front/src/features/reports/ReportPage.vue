<script setup>
import { onMounted, onUnmounted, ref, shallowRef } from "vue";
import { useRoute } from "vue-router";
import { hydrateReport, prepareReport } from "./report-api";
import { generateLab } from "./generate-lab";
const route = useRoute();
const frame = ref(null),
  content = shallowRef(null),
  error = ref(""),
  status = ref("正在加载报告…"),
  sceneName = ref(""),
  busy = ref(false),
  aiBusy = ref(false);
let aiController = null;
let generationContext = {};
const channel = String(route.query.channel || ""),
  origin = window.location.origin,
  mode =
    route.params.examId || route.params.practiceSessionId
      ? route.query.mode === "pacs"
        ? "pacs"
        : "preview"
      : route.query.mode || "edit";
let finished = false,
  initialized = false,
  timer;
const source =
  mode === "pacs"
    ? "/reports/pacs.html"
    : route.params.kind === "check"
      ? "/reports/report_image.html"
      : "/reports/report_item.html";
function parentMessage(type, extra = {}) {
  window.opener?.postMessage({ type, channel, ...extra }, origin);
}
async function receive(event) {
  if (event.origin !== origin) return;
  const message = event.data || {};
  if (event.source === window.opener && message.channel === channel) {
    if (message.type === "REPORT_WINDOW_DATA" && !initialized) {
      initialized = true;
      try {
        sceneName.value = message.scene;
        generationContext = {
          gender: message.patient?.gender ?? null,
          age:
            message.patient?.age === "" ? null : (message.patient?.age ?? null),
          diagnosis: message.caseInfo?.diagnosis || "",
          keywords: message.caseInfo?.keywords || "",
        };
        content.value = await hydrateReport(message.report, message.patient);
        status.value =
          mode === "edit"
            ? "报告返回案例后，需保存案例才会写入数据库"
            : "报告预览";
      } catch (e) {
        error.value = e.message;
      }
    }
    if (message.type === "REPORT_ERROR") {
      error.value = message.message;
      busy.value = false;
    }
    if (message.type === "REPORT_SAVED") {
      finished = true;
      busy.value = false;
      status.value = "报告已返回案例";
      window.opener.focus();
      window.close();
    }
    return;
  }
  if (event.source !== frame.value?.contentWindow || !content.value) return;
  if (message.type === "LAB_AI_CANCEL") aiController?.abort();
  if (
    message.type === "LAB_AI_GENERATE" &&
    mode === "edit" &&
    route.params.kind === "test"
  ) {
    if (aiBusy.value || busy.value) {
      frame.value?.contentWindow.postMessage(
        {
          type: "LAB_AI_RESULT",
          requestId: message.requestId,
          error: "上一次操作正在结束，请稍后重试。",
        },
        origin,
      );
      return;
    }
    aiBusy.value = true;
    aiController = new AbortController();
    const requestId = message.requestId;
    try {
      const rows = await generateLab(
        {
          ...generationContext,
          description: message.description,
          reportName: message.reportName || "",
        },
        aiController.signal,
      );
      frame.value?.contentWindow.postMessage(
        { type: "LAB_AI_RESULT", requestId, rows },
        origin,
      );
    } catch (e) {
      frame.value?.contentWindow.postMessage(
        { type: "LAB_AI_RESULT", requestId, error: e.message },
        origin,
      );
    } finally {
      aiBusy.value = false;
      aiController = null;
    }
    return;
  }
  if (message.type === "REPORT_READY")
    frame.value.contentWindow.postMessage(
      { type: "REPORT_INIT", data: content.value, readonly: mode !== "edit" },
      origin,
    );
  if (message.type === "PACS_READY")
    frame.value.contentWindow.postMessage(
      {
        type: "PACS_DATA",
        patient: content.value,
        series: content.value.series,
      },
      origin,
    );
  if (message.type === "REPORT_CONTENT" && busy.value) {
    try {
      const report = await prepareReport(
        route.params.kind,
        message.data,
        (text) => (status.value = text),
      );
      if (!window.opener || window.opener.closed)
        throw new Error("案例页面已关闭，无法返回报告。请保持案例页面打开");
      parentMessage("REPORT_WINDOW_SAVE", { report });
      timer = setTimeout(() => {
        if (!finished) {
          busy.value = false;
          error.value = "案例页面未响应，请检查原案例页面后重试";
        }
      }, 8000);
    } catch (e) {
      error.value = e.message;
      busy.value = false;
    }
  }
}
function save() {
  if (aiBusy.value) return;
  error.value = "";
  busy.value = true;
  frame.value.contentWindow.postMessage({ type: "REPORT_EXPORT" }, origin);
}
function leave(event) {
  if (!finished && mode === "edit" && initialized) {
    event.preventDefault();
    event.returnValue = "";
  }
}
onMounted(() => {
  window.addEventListener("message", receive);
  window.addEventListener("beforeunload", leave);
  if (!window.opener) error.value = "请从案例的“本场景检查与检验”打开报告";
  else parentMessage("REPORT_WINDOW_READY");
});
onUnmounted(() => {
  aiController?.abort();
  clearTimeout(timer);
  window.removeEventListener("message", receive);
  window.removeEventListener("beforeunload", leave);
});
</script>
<template>
  <div class="report-page">
    <header>
      <div>
        <strong
          >{{ sceneName }} ·
          {{ route.params.kind === "check" ? "检查报告" : "检验报告" }}</strong
        ><small role="status">{{ status }}</small>
      </div>
      <button
        v-if="mode === 'edit'"
        :disabled="busy || aiBusy || !content"
        @click="save"
      >
        {{ busy ? "处理中…" : "保存报告并返回案例" }}
      </button>
    </header>
    <p v-if="error" role="alert">{{ error }}</p>
    <iframe v-if="content" ref="frame" :src="source" title="报告配置与预览" />
  </div>
</template>
<style scoped>
:global(body:has(.report-page)) {
  margin: 0;
}
.report-page {
  height: 100dvh;
  background: #eff3f7;
  display: flex;
  flex-direction: column;
  color: #203448;
}
.report-page > header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 12px 22px;
  background: white;
  border-bottom: 1px solid #dce4eb;
  gap: 16px;
}
.report-page small {
  display: block;
  color: #748494;
  font-size: 12px;
  margin-top: 5px;
}
.report-page button {
  border: 0;
  border-radius: 6px;
  color: white;
  background: #287f91;
  padding: 10px 18px;
  cursor: pointer;
}
.report-page button:disabled {
  opacity: 0.5;
}
.report-page iframe {
  border: 0;
  width: 100%;
  flex: 1;
  min-height: 0;
}
.report-page > p {
  margin: 0;
  background: #fff0ee;
  color: #a63939;
  padding: 12px 22px;
}
</style>
