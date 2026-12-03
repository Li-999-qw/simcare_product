<script setup>
import DoctorAvatar from "../../shared/components/DoctorAvatar.vue";
import { ref, watch, onBeforeUnmount } from "vue";
import CaseImage from "./CaseImage.vue";
import CaseIcon from "./CaseIcon.vue";
import { caseApi } from "./case-api";
import {
  patientAudioContext,
  unlockPatientAudio,
  speechChunks,
} from "./patient-audio";

const props = defineProps({
  messages: { type: Array, required: true },
  patient: { type: Object, required: true },
  caseId: { type: [String, Number], required: true },
});
const enabled = ref(true),
  active = ref(-1),
  generating = ref(false),
  audioError = ref("");
const cache = new Map();
let sequence = 0,
  controller,
  source,
  finishPlayback;
function stop() {
  sequence++;
  controller?.abort();
  controller = null;
  if (source) {
    source.stop();
    source.disconnect();
    source = null;
  }
  finishPlayback?.();
  finishPlayback = null;
  active.value = -1;
  generating.value = false;
}
function toggle() {
  enabled.value = !enabled.value;
  audioError.value = "";
  if (!enabled.value) stop();
  else unlockPatientAudio();
}
async function play(index, manual = false) {
  if (manual && active.value === index) {
    stop();
    return;
  }
  if (!enabled.value) return;
  stop();
  const current = sequence;
  const caseId = props.caseId;
  const message = props.messages[index];
  if (!message || message.role !== "assistant") return;
  active.value = index;
  audioError.value = "";
  controller = new AbortController();
  const signal = controller.signal;
  try {
    if (manual) unlockPatientAudio();
    const audio = patientAudioContext();
    if (manual && audio.state === "suspended") await audio.resume();
    if (current !== sequence) return;
    if (audio.state !== "running") {
      throw new Error("点击语音条开启播放");
    }
    for (const text of speechChunks(message.content)) {
      generating.value = true;
      let encoded = cache.get(text);
      if (!encoded) {
        const result = await caseApi(`/${caseId}/practice/speech`, {
          method: "POST",
          body: { text },
          signal,
          timeoutMs: 28000,
        });
        if (current !== sequence) return;
        encoded = result.audio;
        if (typeof encoded !== "string" || !encoded)
          throw new Error("语音生成失败，请点击重试");
        if (cache.size >= 80) cache.delete(cache.keys().next().value);
        cache.set(text, encoded);
      }
      const bytes = Uint8Array.from(window.atob(encoded), (c) => c.charCodeAt(0));
      const buffer = await audio.decodeAudioData(bytes.buffer);
      if (current !== sequence) return;
      generating.value = false;
      await new Promise((resolve) => {
        source = audio.createBufferSource();
        source.buffer = buffer;
        source.connect(audio.destination);
        finishPlayback = resolve;
        source.onended = resolve;
        source.start();
      });
      if (current !== sequence) return;
      source?.disconnect();
      source = null;
      finishPlayback = null;
    }
  } catch (error) {
    if (current === sequence)
      audioError.value = error.message || "语音暂时不可用，请点击重试";
  } finally {
    if (current === sequence) {
      active.value = -1;
      generating.value = false;
      controller = null;
    }
  }
}
watch(
  () => props.caseId,
  () => {
    stop();
    cache.clear();
    audioError.value = "";
  },
);
watch(
  () => props.messages.length,
  () => {
    const index = props.messages.length - 1;
    if (props.messages[index]?.role === "assistant" && enabled.value)
      void play(index);
  },
  { immediate: true, flush: "post" },
);
onBeforeUnmount(() => {
  stop();
  cache.clear();
});
</script>

<template>
  <div class="patient-voice-toolbar">
    <span v-if="audioError" class="patient-voice-error" role="status">{{
      audioError
    }}</span>
    <button type="button" :aria-pressed="enabled" @click="toggle">
      {{ enabled ? "关闭语音" : "开启语音" }}
    </button>
  </div>
  <article
    v-for="(message, index) in messages"
    :key="index"
    :class="[message.role, 'patient-message']"
  >
    <div v-if="message.role === 'assistant'" class="patient-message__avatar">
      <CaseImage v-if="patient.photo" :image="patient.photo" alt="患者头像" />
      <CaseIcon v-else name="user" />
    </div>
    <DoctorAvatar v-else class="patient-message__doctor-avatar" />
    <div class="patient-message__body">
      <div class="patient-message__heading">
        <small>{{
          message.role === "assistant" ? "患者" : "医生（我）"
        }}</small>
        <button
          v-if="message.role === 'assistant'"
          type="button"
          class="patient-voice-bar"
          :class="{ playing: active === index && !generating }"
          :disabled="!enabled"
          :aria-label="active === index ? '停止患者语音' : '播放患者语音'"
          :title="
            !enabled
              ? '请先开启语音'
              : active === index
                ? '点击停止播放'
                : '点击播放'
          "
          @click="play(index, true)"
        >
          <span aria-hidden="true">{{ active === index ? "■" : "▶" }}</span>
          <span class="patient-voice-wave" aria-hidden="true"
            ><i
              v-for="n in 13"
              :key="n"
              :style="{
                height: `${4 + ((n * 7) % 13)}px`,
                animationDelay: `${n * 0.06}s`,
              }"
          /></span>
          <span v-if="active === index && generating">合成中</span>
        </button>
      </div>
      <p>{{ message.content }}</p>
    </div>
  </article>
</template>

<style scoped>
.patient-voice-toolbar {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 12px;
  margin-bottom: 12px;
}
.patient-voice-toolbar button {
  background: none;
  border: 0;
  color: #49849a;
  font-size: 12px;
  padding: 4px 6px;
  cursor: pointer;
  white-space: nowrap;
}
.patient-voice-error {
  color: #8d6c44;
  font-size: 12px;
}
.patient-message {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}
.patient-message__avatar {
  width: 36px;
  height: 36px;
  flex: 0 0 36px;
  overflow: hidden;
  border-radius: 50%;
  display: grid;
  place-items: center;
  background: #e6f1f4;
  color: #40879d;
}
.patient-message__avatar :deep(img) {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.patient-message__avatar :deep(svg) {
  width: 22px;
  height: 22px;
}
.patient-message__body {
  min-width: 0;
}
.patient-message__heading {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 24px;
}
.assistant .patient-message__heading small {
  color: #ae2341;
  font-weight: 600;
}
.user .patient-message__doctor-avatar {order:2;}
.user {
  justify-content: flex-end;
}
.user .patient-message__heading {
  justify-content: flex-end;
}
.patient-voice-bar {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  border: 1px solid #d2e6ec;
  background: #f0f8fa;
  color: #548da0;
  padding: 3px 10px;
  min-height: 26px;
  border-radius: 20px;
  cursor: pointer;
  font-size: 10px;
}
.patient-voice-bar:disabled {
  opacity: 0.45;
  cursor: default;
}
.patient-voice-wave {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  height: 18px;
}
.patient-voice-wave i {
  display: block;
  width: 2px;
  background: currentColor;
  border-radius: 2px;
}
.playing .patient-voice-wave i {
  animation: voice-pulse 0.7s infinite alternate;
}
@keyframes voice-pulse {
  to {
    transform: scaleY(0.35);
  }
}
@media (prefers-reduced-motion: reduce) {
  .playing .patient-voice-wave i {
    animation: none;
  }
}
</style>
