<script setup>
import DoctorAvatar from "../../shared/components/DoctorAvatar.vue";
import { computed, ref } from "vue";
import {
  readable,
  recordGroup,
  batches,
  recordTime,
  openExamWindow,
} from "./exam-records";
import ExamIcon from "../student/ExamIcon.vue";
const props = defineProps({
  answers: { type: Array, default: () => [] },
  attemptId: { type: String, required: true },
  stageIndex: { type: Number, required: true },
});
const error = ref("");
const groups = computed(() => {
  const map = new Map();
  for (const a of props.answers) {
    const name = recordGroup(a.source);
    if (!map.has(name)) map.set(name, []);
    map.get(name).push(a);
  }
  return [...map].map(([name, items]) => ({ name, items }));
});
function openBody(batch) {
  error.value = "";
  if (
    !openExamWindow(
      `/teacher/results/${props.attemptId}/examinations?stage=${props.stageIndex}&batch=${encodeURIComponent(batch)}`,
    )
  )
    error.value = "新窗口被浏览器拦截，请允许弹出窗口后重试。";
}
</script>
<template>
  <div class="process-records">
    <p v-if="error" role="alert">{{ error }}</p>
    <p v-if="!answers.length" class="process-empty">本阶段未记录作答内容。</p>
    <details
      v-for="group in groups"
      :key="`${stageIndex}:${group.name}`"
      class="process-group"
      :open="['体格检查', '问诊与沟通'].includes(group.name)"
    >
      <summary>
        <ExamIcon
          :name="
            group.name === '体格检查'
              ? 'check'
              : group.name === '问诊与沟通'
                ? 'list'
                : 'clipboard'
          "
        /><strong>{{ group.name }}</strong
        ><span>{{ group.items.length }} 条</span><small>展开 / 收起</small>
      </summary>
      <div class="process-group-content">
        <template v-if="group.name === '体格检查'"
          ><section
            v-for="batch in batches(group.items)"
            :key="batch.id"
            class="process-batch"
          >
            <header>
              <div>
                <h3>第 {{ batch.id }} 次查体</h3>
                <span>{{ recordTime(batch.time) }}</span>
              </div>
              <button @click="openBody(batch.id)">新窗口查看查体 ↗</button>
            </header>
            <div
              v-for="a in batch.items"
              :id="'answer-' + a.id"
              :key="a.id"
              class="process-body-item"
              tabindex="-1"
            >
              <span>{{ a.content?.name || a.source }}</span
              ><strong :title="readable(a.content?.value)">{{
                readable(a.content?.value) || "未记录结果"
              }}</strong>
            </div>
          </section></template
        ><template v-else
          ><article
            v-for="a in group.items"
            :id="'answer-' + a.id"
            :key="a.id"
            tabindex="-1"
            :class="{ 'conversation-turn': group.name === '问诊与沟通' }"
          >
            <header>
              <span class="record-id">{{ a.id }}</span>
              <h3>{{ a.source }}</h3>
            </header>
            <template v-if="group.name === '问诊与沟通'"
              ><div v-if="a.content?.question" class="dialogue doctor">
                <DoctorAvatar />
                <div class="message-main">
                  <b>医生</b>
                  <p>{{ a.content.question }}</p>
                </div>
              </div>
              <div v-if="a.content?.patientQuestion" class="dialogue patient">
                <span class="message-avatar" aria-hidden="true">患</span>
                <div class="message-main">
                  <b>患者</b>
                  <p>{{ a.content.patientQuestion }}</p>
                </div>
              </div>
              <div v-if="a.content?.answer" class="dialogue patient">
                <span class="message-avatar" aria-hidden="true">患</span>
                <div class="message-main">
                  <b>患者</b>
                  <p>{{ a.content.answer }}</p>
                </div>
              </div>
              <div v-if="a.content?.doctorAnswer" class="dialogue doctor">
                <DoctorAvatar />
                <div class="message-main">
                  <b>医生</b>
                  <p>{{ a.content.doctorAnswer }}</p>
                </div>
              </div></template
            >
            <p v-else class="record-content">
              {{ readable(a.content) || "未填写" }}
            </p>
          </article></template
        >
      </div>
    </details>
  </div>
</template>
<style scoped>
.process-records {
  padding: 4px 16px 18px;
  max-height: calc(100vh - 360px);
  overflow: auto;
  min-height: 230px;
}
.process-group {
  border: 1px solid #33455b;
  border-radius: 10px;
  margin: 10px 0;
  background: #172638;
}
.process-group > summary {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 14px 12px;
  cursor: pointer;
  list-style: none;
  font-size: 13px;
}
.process-group > summary::-webkit-details-marker {
  display: none;
}
.process-group > summary:after {
  content: "⌄";
  color: #b69bdc;
}
.process-group[open] > summary:after {
  transform: rotate(180deg);
}
.process-group > summary span {
  margin-left: auto;
  color: #9bacc0;
  font-size: 11px;
}
.process-group > summary small {
  font-size: 10px;
  color: #ac96d0;
}
.process-group-content {
  padding: 0 12px 10px;
}
.process-group-content article {
  padding: 12px 0;
  border-top: 1px solid #304154;
}
.process-group-content article header {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
}
.process-records h3 {
  font-size: 12px !important;
  color: #c7d3e6;
  margin: 0;
}
.record-id {
  font-size: 10px;
  color: #c5a9ea;
  background: #8e6ab52a;
  border-radius: 4px;
  padding: 3px 5px;
}
.record-content,
.dialogue p {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  font-size: 13px !important;
  line-height: 1.8 !important;
  margin: 0 !important;
  color: #c4d0e1 !important;
}
.dialogue {
  padding: 10px 12px;
  border-radius: 8px;
  margin: 8px 0;
  background: #21344a;
}
.dialogue.patient {
  background: #24433f55;
}
.dialogue b {
  font-size: 11px;
  color: #b2a1d9;
  display: block;
  margin-bottom: 5px;
}
.dialogue.patient b {
  color: #83c7b3;
}
.process-batch {
  border-top: 1px solid #34465a;
  padding-top: 14px;
  margin-top: 8px;
}
.process-batch header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  margin-bottom: 14px;
}
.process-batch header span {
  font-size: 10px;
  color: #94a7bd;
}
.process-batch header button {
  font-size: 11px !important;
  padding: 6px 8px !important;
  white-space: nowrap;
}
.process-body-item {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
  border-top: 1px solid #304154;
  padding: 10px 0;
  font-size: 12px;
}
.process-body-item > strong {
  color: #8cd0bc;
  font-weight: 500;
  white-space: pre-wrap;
}
.process-body-item:focus,
.process-group-content article:focus {
  outline: 2px solid #aa8acd;
  background: #aa8acd18;
}
.process-empty {
  text-align: center;
  padding: 40px 0;
  color: #98abc0;
}
@media (max-width: 1150px) {
  .process-records {
    max-height: 450px;
  }
}

.process-records {
  padding: 6px 20px 22px;
  min-height: 320px;
  max-height: calc(100vh - 330px);
}
.process-group > summary {
  font-size: 15px;
  padding: 16px;
}
.process-group-content {
  padding: 0 16px 14px;
}
.process-group-content .record-content {
  font-size: 15px !important;
  line-height: 1.9 !important;
}
.process-body-item {
  font-size: 14px;
  padding: 14px 0;
}
.process-records h3 {
  font-size: 13px !important;
}
.conversation-turn {
  border-top: 0 !important;
  padding: 10px 0 !important;
}
.conversation-turn > header {
  justify-content: center;
  opacity: 0.7;
  margin: 0 0 14px !important;
}
.conversation-turn > header h3 {
  font-size: 11px !important;
  font-weight: 400;
}
.dialogue {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  background: transparent !important;
  padding: 0;
  margin: 16px 0;
}
.dialogue.doctor {
  flex-direction: row-reverse;
}
.message-avatar {
  width: 34px;
  height: 34px;
  flex-shrink: 0;
  display: grid;
  place-items: center;
  border-radius: 11px;
  background: #3c3454;
  color: #ccb8ed;
  font-size: 13px;
  border: 1px solid #8e74b74d;
}
.patient .message-avatar {
  background: #244b46;
  color: #a0dfce;
  border-color: #5ca28e44;
}
.message-main {
  max-width: 80%;
  min-width: 0;
}
.dialogue .message-main b {
  font-size: 12px;
  font-weight: 400;
  margin: 0 0 6px;
  color: #b4a7cd;
}
.doctor .message-main b {
  text-align: right;
}
.dialogue .message-main p {
  padding: 13px 16px !important;
  background: #35314e;
  border: 1px solid #78639540;
  border-radius: 14px 3px 14px 14px;
  font-size: 15px !important;
  line-height: 1.85 !important;
  color: #e2deed !important;
}
.patient .message-main p {
  background: #203e3b;
  border-color: #64a9952b;
  border-radius: 3px 14px 14px 14px;
  color: #daeee7 !important;
}
.patient .message-main b {
  color: #90c8b8;
}
@media (max-width: 600px) {
  .process-records {
    padding: 4px 10px 12px;
  }
  .message-main {
    max-width: 82%;
  }
  .dialogue .message-main p {
    padding: 10px 12px !important;
  }
}
</style>
