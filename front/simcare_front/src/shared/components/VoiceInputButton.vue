<script setup>
import { ref, watch, onBeforeUnmount } from "vue";
const props = defineProps({ disabled: Boolean });
const emit = defineEmits(["text", "active"]);
const state = ref("idle"),
  error = ref(""),
  seconds = ref(0);
let held = false,
  recognition = null,
  timer,
  limit,
  deadline,
  transcript = "",
  ended = false;
function clearTimers() {
  window.clearInterval(timer);
  clearTimeout(limit);
  clearTimeout(deadline);
}
function detach() {
  if (!recognition) return;
  recognition.onstart = null;
  recognition.onresult = null;
  recognition.onerror = null;
  recognition.onend = null;
  try {
    recognition.abort();
  } catch {
    /* Already stopped. */
  }
  recognition = null;
}
function finish(cancel = false) {
  const text = transcript.trim();
  clearTimers();
  detach();
  held = false;
  state.value = "idle";
  emit("active", false);
  transcript = "";
  if (!cancel) {
    if (text) emit("text", text);
    else error.value = "未识别到清晰语音，请重新按住说话";
  }
}
function stop(cancel = false) {
  held = false;
  if (state.value === "idle") return;
  if (cancel || state.value === "permission") {
    finish(true);
    return;
  }
  if (state.value === "transcribing") return;
  if (ended) {
    finish();
    return;
  }
  state.value = "transcribing";
  window.clearInterval(timer);
  clearTimeout(limit);
  deadline = setTimeout(() => {
    error.value = "浏览器语音识别超时，请检查网络后重试";
    finish(true);
  }, 15000);
  try {
    recognition.stop();
  } catch {
    finish();
  }
}
function start(event) {
  if (
    props.disabled ||
    state.value !== "idle" ||
    (event.button != null && event.button !== 0)
  )
    return;
  event.preventDefault();
  error.value = "";
  const SpeechRecognition =
    window.SpeechRecognition || window.webkitSpeechRecognition;
  if (!SpeechRecognition) {
    error.value =
      "当前浏览器未提供语音识别，请更新 Chrome / Edge 或使用文字输入";
    return;
  }
  if (!window.isSecureContext) {
    error.value = "请使用 HTTPS 或本机地址访问后使用麦克风";
    return;
  }
  if (event.pointerId != null)
    event.currentTarget.setPointerCapture?.(event.pointerId);
  held = true;
  ended = false;
  transcript = "";
  seconds.value = 0;
  state.value = "permission";
  emit("active", true);
  try {
    recognition = new SpeechRecognition();
    const active = recognition;
    recognition.lang = "zh-CN";
    recognition.continuous = true;
    recognition.interimResults = false;
    recognition.maxAlternatives = 1;
    recognition.onstart = () => {
      if (recognition !== active) return;
      clearTimeout(deadline);
      if (!held) {
        finish(true);
        return;
      }
      state.value = "recording";
      timer = window.setInterval(() => seconds.value++, 1000);
      limit = setTimeout(() => stop(), 55000);
    };
    recognition.onresult = (event) => {
      if (recognition !== active) return;
      let text = "";
      for (let i = 0; i < event.results.length; i++)
        if (event.results[i].isFinal) text += event.results[i][0].transcript;
      transcript = text;
    };
    recognition.onerror = (event) => {
      if (recognition !== active) return;
      const messages = {
        "not-allowed": "请允许麦克风权限后重新按住说话",
        "service-not-allowed":
          "浏览器未允许语音识别服务，请检查浏览器设置或使用文字输入",
        "audio-capture": "无法使用麦克风，请检查设备是否连接或被占用",
        network: "浏览器语音识别服务连接失败，请检查网络或使用文字输入",
        "no-speech": "未识别到语音，请按住按钮清晰说话",
        "language-not-supported": "当前浏览器语音服务不支持中文识别",
      };
      error.value = messages[event.error] || "浏览器语音识别失败，请重试";
      finish(true);
    };
    recognition.onend = () => {
      if (recognition !== active) return;
      ended = true;
      if (!held || state.value === "transcribing") finish();
    };
    deadline = setTimeout(() => {
      error.value = "麦克风未就绪，请确认权限后重新按住说话";
      finish(true);
    }, 20000);
    recognition.start();
  } catch {
    error.value = "无法启动浏览器语音识别，请检查麦克风权限后重试";
    finish(true);
  }
}
function keyDown(event) {
  if ([" ", "Enter"].includes(event.key) && !event.repeat) start(event);
}
function keyUp(event) {
  if ([" ", "Enter"].includes(event.key)) {
    event.preventDefault();
    stop();
  }
}
function blur() {
  stop(true);
}
window.addEventListener("blur", blur);
watch(
  () => props.disabled,
  (v) => {
    if (v) stop(true);
  },
);
onBeforeUnmount(() => {
  finish(true);
  window.removeEventListener("blur", blur);
});
</script>
<template>
  <span class="voice-input"
    ><button
      type="button"
      :disabled="disabled || state === 'transcribing'"
      :class="{ recording: state === 'recording' }"
      @pointerdown="start"
      @pointerup="stop(false)"
      @pointercancel="stop(true)"
      @lostpointercapture="held && stop(true)"
      @keydown="keyDown"
      @keyup="keyUp"
      @contextmenu.prevent
    >
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <rect x="9" y="2" width="6" height="13" rx="3" />
        <path d="M5 10v2a7 7 0 0014 0v-2M12 19v3M8 22h8" /></svg
      >{{
        state === "permission"
          ? "等待麦克风…"
          : state === "recording"
            ? "松开转文字 · " + seconds + "秒"
            : state === "transcribing"
              ? "正在转文字…"
              : "按住说话"
      }}</button
    ><small v-if="error" role="alert">{{ error }}</small></span
  >
</template>
<style scoped>
.voice-input {
  display: inline-flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 5px;
}
.voice-input button {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 8px 12px;
  border: 1px solid #cddde6;
  border-radius: 8px;
  background: #f4f9fb;
  color: #467c8c;
  cursor: pointer;
  font: inherit;
  font-size: 13px;
  user-select: none;
  touch-action: none;
  white-space: nowrap;
}
.voice-input button.recording {
  background: #fcebec;
  color: #ad3d51;
  border-color: #e5a2ae;
}
.voice-input button:disabled {
  opacity: 0.6;
  cursor: default;
}
.voice-input svg {
  width: 17px;
  height: 20px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.7;
}
.voice-input small {
  color: #b24a57;
  font-size: 12px;
  max-width: 300px;
}
.voice-input button:focus-visible {
  outline: 2px solid #548e9a;
  outline-offset: 2px;
}
</style>
