<script setup>
import CaseIcon from "./CaseIcon.vue";
import DoctorAvatar from "../../shared/components/DoctorAvatar.vue";
import VoiceInputButton from "../../shared/components/VoiceInputButton.vue";
import { ref, nextTick, onMounted, onBeforeUnmount } from "vue";
import { useRoute } from "vue-router";
import { apiRequest } from "../../shared/api/auth-api";
const voiceActive = ref(false);
function appendVoice(text) {
  const combined = question.value + (question.value ? " " : "") + text;
  question.value = combined.slice(0, 2000);
}
const route = useRoute(),
  stageName = ref(""),
  channel = String(route.query.channel || "");
const awaiting = new Map();
function context() {
  return new Promise((resolve, reject) => {
    if (!window.opener || window.opener.closed) {
      reject(new Error("练习页面已关闭，请从练习页面重新打开咨询"));
      return;
    }
    const requestId = window.crypto.randomUUID();
    const timer = setTimeout(() => {
      awaiting.delete(requestId);
      reject(new Error("无法获取当前练习记录，请返回练习页面重新打开咨询"));
    }, 5000);
    awaiting.set(requestId, { resolve, reject, timer });
    window.opener.postMessage(
      { type: "SENIOR_CONTEXT_REQUEST", channel, requestId },
      window.location.origin,
    );
  });
}
function receive(event) {
  if (
    event.origin !== window.location.origin ||
    event.source !== window.opener ||
    event.data?.channel !== channel ||
    event.data?.type !== "SENIOR_CONTEXT"
  )
    return;
  const item = awaiting.get(event.data.requestId);
  if (!item) return;
  clearTimeout(item.timer);
  awaiting.delete(event.data.requestId);
  if (event.data.error) item.reject(new Error(event.data.error));
  else {
    stageName.value = event.data.stageName;
    item.resolve(event.data.snapshot);
  }
}
window.addEventListener("message", receive);
onMounted(() => context().catch((e) => (error.value = e.message)));
onBeforeUnmount(() => {
  window.removeEventListener("message", receive);
  for (const item of awaiting.values()) {
    clearTimeout(item.timer);
    item.reject(new Error("咨询页面已关闭"));
  }
  awaiting.clear();
});
const question = ref(""),
  turns = ref([]),
  busy = ref(false),
  error = ref(""),
  scroll = ref(null);
async function send() {
  if (busy.value || voiceActive.value || !question.value.trim()) return;
  busy.value = true;
  error.value = "";
  const text = question.value.trim();
  try {
    const snapshot = await context();
    const base = route.params.practiceSessionId
      ? "/student/practices/" + route.params.practiceSessionId + "/cases"
      : "/cases";
    const answer = await apiRequest(
      base + "/" + route.params.id + "/practice/senior-consultation",
      {
        method: "POST",
        timeoutMs: 70000,
        body: {
          question: text,
          snapshot,
          history: turns.value.slice(-12),
        },
      },
    );
    turns.value.push({ question: text, answer });
    question.value = "";
    await nextTick();
    scroll.value?.scrollTo({
      top: scroll.value.scrollHeight,
      behavior: "smooth",
    });
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
</script>
<template>
  <main class="senior-page">
    <div class="page-heading">
      <span><CaseIcon name="stethoscope" /> 临床思维训练</span
      ><span class="heading-note">诊疗交流 · 上级医师指导</span>
    </div>
    <section class="senior-dialog">
      <header class="consult-header">
        <div class="consult-identity">
          <DoctorAvatar senior class="header-avatar" />
          <div>
            <div class="title-row">
              <h1>请教上级医师</h1>
              <span class="ai-tag">AI 辅助</span>
            </div>
            <p>围绕当前病例，讨论诊疗思路与操作依据</p>
          </div>
        </div>
        <div class="header-actions">
          <span v-if="stageName" class="stage-badge"
            ><i></i>{{ stageName }}</span
          >
        </div>
      </header>
      <div ref="scroll" class="senior-messages" aria-label="咨询对话记录">
        <div v-if="!turns.length && !busy" class="senior-empty">
          <div class="welcome-icon"><CaseIcon name="message" /></div>
          <span class="welcome-label">一起梳理诊疗思路</span>
          <h2>有哪些问题需要讨论？</h2>
          <p>结合当前病情和你的操作，提供简明、有针对性的解答。</p>
          <div class="topic-grid">
            <div class="topic-card">
              <span class="topic-icon"><CaseIcon name="stethoscope" /></span
              ><strong>临床判断</strong><small>梳理诊断依据与鉴别思路</small>
            </div>
            <div class="topic-card">
              <span class="topic-icon blue"><CaseIcon name="microscope" /></span
              ><strong>检查与治疗</strong><small>讨论检查选择与治疗依据</small>
            </div>
            <div class="topic-card">
              <span class="topic-icon amber"><CaseIcon name="clipboard" /></span
              ><strong>操作回顾</strong><small>分析当前处置与下一步安排</small>
            </div>
          </div>
        </div>
        <template v-for="(turn, index) in turns" :key="index">
          <div class="senior-question">
            <DoctorAvatar />
            <div class="message-content">
              <small class="speaker">我（医师）</small>
              <p>{{ turn.question }}</p>
            </div>
          </div>
          <div class="senior-answer">
            <DoctorAvatar senior />
            <div class="message-content">
              <small class="speaker">上级医师 <span>AI</span></small>
              <p>{{ turn.answer }}</p>
            </div>
          </div>
        </template>
        <div v-if="busy" role="status" class="senior-thinking">
          <DoctorAvatar senior />
          <div>
            <span class="thinking-dots"><i></i><i></i><i></i></span
            ><span>正在结合病例分析…</span>
          </div>
        </div>
      </div>
      <form class="consult-composer" @submit.prevent="send">
        <p v-if="error" role="alert">{{ error }}</p>
        <div class="input-panel">
          <textarea
            id="consult-question"
            v-model="question"
            aria-label="请教的问题"
            maxlength="2000"
            rows="3"
            :disabled="busy"
          />
          <footer>
            <VoiceInputButton
              :disabled="busy"
              @active="voiceActive = $event"
              @text="appendVoice"
            />
            <div class="send-actions">
              <small>{{ question.length }} / 2000</small
              ><button
                class="send-button"
                :disabled="busy || voiceActive || !question.trim()"
              >
                <span>{{ busy ? "正在回答…" : "发送问题" }}</span
                ><svg
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="1.8"
                  aria-hidden="true"
                >
                  <path
                    d="m4 4 17 8-17 8 3-8-3-8Zm3 8h14"
                    stroke-linejoin="round"
                  />
                </svg>
              </button>
            </div>
          </footer>
        </div>
        <small class="composer-note"
          ><CaseIcon name="shield" />咨询不会修改病历或计入患者问诊记录</small
        >
      </form>
    </section>
  </main>
</template>
<style scoped>
.senior-page {
  min-height: 100vh;
  min-height: 100dvh;
  box-sizing: border-box;
  padding: 20px 36px 24px;
  background:
    radial-gradient(ellipse at top left, #e4f1ed 0, transparent 50%),
    linear-gradient(130deg, #f2f7f8, #edf2f8);
  color: #253e48;
  font-family: inherit;
  display: flex;
  flex-direction: column;
  align-items: center;
}
.page-heading {
  width: min(1180px, 100%);
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  margin-bottom: 16px;
  color: #55737b;
  font-size: 13px;
}
.page-heading > span:first-child {
  display: flex;
  align-items: center;
  gap: 9px;
  font-weight: 600;
}
.case-icon {
  width: 20px;
  height: 20px;
  flex-shrink: 0;
}
.heading-note {
  color: #80949c;
  font-size: 12px;
}
.senior-dialog {
  width: min(1180px, 100%);
  height: calc(100dvh - 80px);
  min-height: 550px;
  display: flex;
  flex-direction: column;
  background: #fff;
  border: 1px solid #dbe8e9;
  border-radius: 22px;
  box-shadow: 0 16px 60px #254e6010;
  overflow: hidden;
}
.consult-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 20px;
  padding: 23px 30px;
  border-bottom: 1px solid #e5eeee;
  background: linear-gradient(110deg, #fff, #f4f9f8);
  flex-shrink: 0;
}
.consult-identity {
  display: flex;
  align-items: center;
  gap: 15px;
}
.header-avatar {
  width: 54px;
  height: 54px;
  flex-basis: 54px;
  box-shadow: 0 0 0 4px #e8f2ee;
}
.title-row {
  display: flex;
  align-items: center;
  gap: 12px;
}
h1 {
  margin: 0;
  font-size: 21px;
  font-weight: 700;
  letter-spacing: 0.4px;
}
.ai-tag {
  font-size: 10px;
  color: #4e8a7c;
  background: #e6f2ed;
  border: 1px solid #d4e9df;
  border-radius: 5px;
  padding: 3px 6px;
}
.consult-identity p {
  margin: 7px 0 0;
  font-size: 12px;
  color: #85979e;
}
.header-actions {
  display: flex;
  align-items: center;
  gap: 20px;
}
.stage-badge {
  display: flex;
  align-items: center;
  gap: 7px;
  color: #568377;
  font-size: 12px;
  white-space: nowrap;
}
.stage-badge i {
  width: 6px;
  height: 6px;
  background: #69a48d;
  border-radius: 50%;
}
.senior-dialog button {
  font: inherit;
  cursor: pointer;
}
.senior-dialog button:focus-visible,
.senior-dialog textarea:focus-visible {
  outline: 2px solid #5e9b8c;
  outline-offset: 3px;
}
.senior-messages {
  flex: 1;
  min-height: 0;
  overflow: auto;
  padding: 28px 34px;
  background: linear-gradient(#fcfdfd, #f8fafc);
  scrollbar-width: thin;
  scrollbar-color: #cbdcdd transparent;
}
.senior-empty {
  max-width: 780px;
  margin: 0 auto;
  text-align: center;
  padding: 20px 0 26px;
}
.welcome-icon {
  width: 60px;
  height: 60px;
  display: grid;
  place-items: center;
  background: linear-gradient(145deg, #e0efea, #edf5f2);
  border: 1px solid #d6e8df;
  color: #5c9686;
  border-radius: 19px;
  margin: 0 auto 18px;
  box-shadow: 0 8px 22px #628a7e0d;
}
.welcome-icon .case-icon {
  width: 29px;
  height: 29px;
}
.welcome-label {
  font-size: 11px;
  letter-spacing: 2px;
  color: #71998c;
}
.senior-empty h2 {
  font-size: 24px;
  font-weight: 600;
  margin: 9px 0 10px;
  letter-spacing: 0.3px;
}
.senior-empty > p {
  font-size: 13px;
  color: #889ba2;
  margin: 0;
  line-height: 1.8;
}
.topic-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
  margin-top: 30px;
  text-align: left;
}
.topic-card {
  padding: 18px;
  background: #fff;
  border: 1px solid #e2eaee;
  border-radius: 13px;
  box-shadow: 0 4px 12px #29465203;
}
.topic-icon {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  background: #eef6f2;
  color: #548c7d;
  border-radius: 10px;
  margin-bottom: 12px;
}
.topic-icon.blue {
  background: #edf3fa;
  color: #688caf;
}
.topic-icon.amber {
  background: #faf3e9;
  color: #b19366;
}
.topic-card strong {
  display: block;
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 6px;
}
.topic-card small {
  font-size: 11px;
  color: #8b9ba2;
  line-height: 1.7;
}
.senior-question,
.senior-answer {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  margin-bottom: 27px;
  max-width: 86%;
}
.senior-question {
  margin-left: auto;
  flex-direction: row-reverse;
}
.message-content {
  min-width: 0;
}
.speaker {
  display: flex;
  align-items: center;
  gap: 7px;
  color: #7c929b;
  font-size: 11px;
  margin: 0 0 8px;
}
.speaker span {
  font-size: 9px;
  padding: 1px 4px;
  border-radius: 3px;
  background: #e4efed;
  color: #70988c;
}
.senior-question .speaker {
  justify-content: flex-end;
}
.message-content p {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  font-size: 14px;
  line-height: 1.9;
  margin: 0;
  padding: 13px 18px;
  border: 1px solid #e0e9ed;
  background: #fff;
  border-radius: 3px 14px 14px;
  box-shadow: 0 3px 9px #25435103;
}
.senior-question p {
  background: #e7f2ef;
  border-color: #d9e9e2;
  border-radius: 14px 3px 14px 14px;
  color: #355e55;
}
.senior-thinking {
  display: flex;
  gap: 12px;
  align-items: center;
  color: #7a9692;
  font-size: 12px;
}
.senior-thinking > div {
  display: flex;
  gap: 12px;
  align-items: center;
}
.thinking-dots {
  display: flex;
  gap: 4px;
}
.thinking-dots i {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: #70a495;
  animation: thinking 1.2s infinite;
}
.thinking-dots i:nth-child(2) {
  animation-delay: 0.2s;
}
.thinking-dots i:nth-child(3) {
  animation-delay: 0.4s;
}
@keyframes thinking {
  50% {
    opacity: 0.3;
    transform: translateY(-3px);
  }
}
.consult-composer {
  padding: 17px 28px 13px;
  border-top: 1px solid #e7edef;
  background: #fff;
  flex-shrink: 0;
}
.input-panel {
  border: 1px solid #dce6e9;
  border-radius: 14px;
  padding: 13px 16px 12px;
  transition:
    border-color 0.15s,
    box-shadow 0.15s;
}
.input-panel:focus-within {
  border-color: #7fae9f;
  box-shadow: 0 0 0 3px #72a28c0c;
}
.senior-dialog textarea {
  display: block;
  width: 100%;
  box-sizing: border-box;
  border: 0 !important;
  box-shadow: none !important;
  outline: none !important;
  background: transparent;
  color: #29434b;
  padding: 8px 0;
  font: inherit;
  font-size: 14px;
  line-height: 1.7;
  resize: none;
  height: 83px;
}
.senior-dialog textarea::placeholder {
  color: #a1afb4;
}
.consult-composer footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 4px;
}
.send-actions {
  display: flex;
  align-items: center;
  gap: 16px;
}
.send-actions small {
  font-size: 11px;
  color: #9badb2;
  font-variant-numeric: tabular-nums;
}
.send-button {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  border: 1px solid #588f80;
  border-radius: 9px;
  background: linear-gradient(120deg, #669e8d, #4b8477);
  color: #fff;
  padding: 10px 18px;
  font-size: 13px !important;
  box-shadow: 0 3px 9px #42766712;
}
.send-button svg {
  width: 16px;
  height: 16px;
}
.send-button:hover:not(:disabled) {
  background: #467d70;
}
.send-button:disabled {
  opacity: 0.45;
  cursor: default;
}
.composer-note {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  font-size: 10px;
  color: #9aabb1;
  margin-top: 10px;
}
.composer-note .case-icon {
  width: 12px;
  height: 12px;
}
[role="alert"] {
  color: #b6515e;
  background: #fff5f5;
  border-radius: 8px;
  padding: 9px 12px;
  font-size: 12px;
  margin: 0 0 10px;
}
@media (min-height: 900px) {
  .senior-empty {
    padding-top: 55px;
  }
  .topic-grid {
    margin-top: 36px;
  }
}
@media (max-width: 700px) {
  .senior-page {
    padding: 12px;
  }
  .page-heading {
    margin-bottom: 12px;
  }
  .heading-note {
    display: none;
  }
  .senior-dialog {
    height: calc(100dvh - 58px);
    min-height: 480px;
    border-radius: 16px;
  }
  .consult-header {
    padding: 17px 16px;
    gap: 10px;
  }
  .header-avatar {
    width: 42px;
    height: 42px;
    flex-basis: 42px;
  }
  .consult-identity {
    gap: 10px;
  }
  h1 {
    font-size: 17px;
  }
  .consult-identity p {
    font-size: 10px;
  }
  .title-row {
    gap: 7px;
  }
  .header-actions {
    gap: 10px;
  }
  .stage-badge {
    display: none;
  }
  .senior-messages {
    padding: 22px 16px;
  }
  .senior-empty h2 {
    font-size: 21px;
  }
  .topic-grid {
    gap: 8px;
    margin-top: 22px;
  }
  .topic-card {
    padding: 12px 9px;
  }
  .topic-card small {
    font-size: 10px;
  }
  .senior-question,
  .senior-answer {
    max-width: 100%;
    gap: 9px;
  }
  .consult-composer {
    padding: 12px;
  }
  .send-actions {
    gap: 9px;
  }
  .send-button {
    padding: 9px 12px;
  }
  .message-content p {
    padding: 11px 13px;
  }
}
@media (prefers-reduced-motion: reduce) {
  .thinking-dots i {
    animation: none;
  }
}
</style>
