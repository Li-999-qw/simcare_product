<script setup>
import { ref, computed, nextTick, watch } from "vue";
import { readable, recordGroup, batches, recordTime } from "./exam-records";
const props = defineProps({
  answers: { type: Array, default: () => [] },
  stageIndex: { type: Number, default: 0 },
  stageName: { type: String, default: "接诊" },
});
const opened = ref("");
let previousFocus;
watch(opened, async (value, old) => {
  if (value) {
    if (!old) previousFocus = document.activeElement;
    await nextTick();
    document.querySelector(".record-dialog")?.focus();
  } else previousFocus?.focus();
});
function trapFocus(e) {
  if (e.key !== "Tab") return;
  const dialog = e.currentTarget;
  const nodes = [...dialog.querySelectorAll('button,[tabindex="0"]')];
  if (!nodes.length) {
    e.preventDefault();
    return;
  }
  const first = nodes[0],
    last = nodes[nodes.length - 1];
  if (
    e.shiftKey &&
    (document.activeElement === first || document.activeElement === dialog)
  ) {
    e.preventDefault();
    last.focus();
  } else if (!e.shiftKey && document.activeElement === last) {
    e.preventDefault();
    first.focus();
  }
}

const stageModules = [
  ["病史采集", "体格检查", "辅助检查", "鉴别诊断", "处置计划"],
  ["处置摘要", "风险沟通", "术后计划", "交接要点"],
  ["病情变化", "辅助检查", "处置计划"],
  ["出院用药", "随访计划", "健康教育"],
];
const wardFields = ["临床判断", "诊断依据", "后续计划", "诊疗计划", "查房总结"];
const education = [
  "饮食指导",
  "活动与康复",
  "居家监测",
  "疾病相关注意事项",
  "异常症状与就医指引",
];
const modules = computed(() => {
  const list = [...(stageModules[props.stageIndex] || [])];
  if (
    props.answers.some(
      (a) =>
        recordGroup(a.source) !== "问诊与沟通" && !list.includes(moduleOf(a)),
    )
  )
    list.push("其他记录");
  return list;
});
const history = [
  "一般资料",
  "主诉",
  "现病史",
  "既往史",
  "过敏史",
  "个人史",
  "家族史",
  "婚育史",
  "其他病史",
];
const diagnosis = ["临床诊断", "诊断依据", "鉴别诊断", "诊疗计划"];
function moduleOf(a) {
  if (props.stageIndex === 1)
    return stageModules[1].includes(a.source) ? a.source : "其他记录";
  if (props.stageIndex === 2 && wardFields.includes(a.source))
    return "病情变化";
  if (props.stageIndex === 3) {
    if (/出院药物|出院用药/.test(a.source)) return "出院用药";
    if (a.source === "随访计划") return "随访计划";
    if (education.includes(a.source)) return "健康教育";
    return "其他记录";
  }
  if (history.includes(a.source)) return "病史采集";
  if (diagnosis.includes(a.source)) return "鉴别诊断";
  const g = recordGroup(a.source);
  return (
    { 体格检查: "体格检查", 辅助检查: "辅助检查", 用药与处置: "处置计划" }[g] ||
    "其他记录"
  );
}
const chats = computed(() =>
  props.answers.filter((a) => recordGroup(a.source) === "问诊与沟通"),
);
const selected = computed(() =>
  props.answers.filter(
    (a) =>
      moduleOf(a) === opened.value && recordGroup(a.source) !== "问诊与沟通",
  ),
);
const fields = computed(() =>
  opened.value === "病史采集"
    ? history
    : opened.value === "鉴别诊断"
      ? diagnosis
      : opened.value === "病情变化"
        ? wardFields
        : opened.value === "健康教育"
          ? education
          : stageModules[1].includes(opened.value)
            ? [opened.value]
            : [],
);
function messages(a) {
  return a.content?.patientQuestion
    ? [
        ["患者", a.content.patientQuestion],
        ["医生", a.content.doctorAnswer],
      ]
    : [
        ["医生", a.content?.question],
        ["患者", a.content?.answer],
      ];
}
async function reveal(id) {
  const a = props.answers.find((a) => a.id === id);
  if (!a) return;
  if (recordGroup(a.source) !== "问诊与沟通") opened.value = moduleOf(a);
  else opened.value = "";
  await nextTick();
}
defineExpose({ reveal });
</script>
<template>
  <div class="reception-records">
    <nav class="reception-tools" :aria-label="stageName + '过程模块'">
      <button v-for="name in modules" :key="name" @click="opened = name">
        {{ name }}
      </button>
    </nav>
    <div class="conversation-log">
      <header>
        <h3>医患对话</h3>
        <span>{{ chats.length }} 轮对话</span>
      </header>
      <p v-if="!chats.length" class="empty-record">暂无对话记录</p>
      <article
        v-for="a in chats"
        :id="'answer-' + a.id"
        :key="a.id"
        tabindex="-1"
      >
        <div class="turn-number">{{ a.id }}</div>
        <template v-for="([role, text], i) in messages(a)" :key="i"
          ><div
            v-if="text"
            class="message"
            :class="{ doctor: role === '医生' }"
          >
            <span class="avatar">{{ role === "医生" ? "医" : "患" }}</span>
            <div>
              <small>{{ role }}</small>
              <p>{{ text }}</p>
            </div>
          </div></template
        >
      </article>
    </div>
    <Teleport to="body"
      ><div
        v-if="opened"
        class="record-overlay"
        role="presentation"
        @click.self="opened = ''"
        @keydown.esc="opened = ''"
      >
        <section
          class="record-dialog"
          role="dialog"
          aria-modal="true"
          :aria-label="opened"
          tabindex="-1"
          @keydown="trapFocus"
        >
          <header class="record-dialog-header">
            <div>
              <small>{{ stageName }}阶段 · 考试过程</small>
              <h2>{{ opened }}</h2>
            </div>
            <button autofocus aria-label="关闭记录弹框" @click="opened = ''">
              ×
            </button>
          </header>
          <div class="record-dialog-body">
            <template v-if="fields.length"
              ><dl class="formatted-records">
                <div
                  v-for="field in fields"
                  :id="
                    selected.find((a) => a.source === field)
                      ? 'answer-' + selected.find((a) => a.source === field).id
                      : undefined
                  "
                  :key="field"
                  tabindex="-1"
                >
                  <dt>{{ field }}</dt>
                  <dd
                    :class="{
                      unfilled: !selected.some((a) => a.source === field),
                    }"
                  >
                    {{
                      selected
                        .filter((a) => a.source === field)
                        .map((a) => readable(a.content))
                        .join("\n") || "未填写"
                    }}
                  </dd>
                </div>
              </dl></template
            >
            <template v-else-if="opened === '体格检查'"
              ><section
                v-for="batch in batches(selected)"
                :key="batch.id"
                class="body-batch"
              >
                <header>
                  <h3>第 {{ batch.id }} 次查体</h3>
                  <span
                    >{{ recordTime(batch.time) }} ·
                    {{ batch.items.length }} 项</span
                  >
                </header>
                <dl class="formatted-records">
                  <div
                    v-for="a in batch.items"
                    :id="'answer-' + a.id"
                    :key="a.id"
                    tabindex="-1"
                  >
                    <dt>
                      {{ a.content?.name
                      }}<small>{{
                        [a.content?.category, a.content?.section]
                          .filter(Boolean)
                          .join(" / ")
                      }}</small>
                    </dt>
                    <dd>{{ readable(a.content?.value) || "未记录结果" }}</dd>
                  </div>
                </dl>
              </section>
              <p v-if="!selected.length" class="empty-record">
                未记录体格检查
              </p></template
            >
            <template v-else
              ><article
                v-for="a in selected"
                :id="'answer-' + a.id"
                :key="a.id"
                tabindex="-1"
                class="module-record"
              >
                <h3>{{ a.content?.name || a.source }}</h3>
                <p>{{ readable(a.content) || "未填写" }}</p>
              </article>
              <p v-if="!selected.length" class="empty-record">
                {{
                  opened === "处置计划"
                    ? "未开具医嘱或处置"
                    : "暂无" + opened + "记录"
                }}
              </p></template
            >
          </div>
        </section>
      </div></Teleport
    >
  </div>
</template>
<style scoped>
.reception-records {
  padding: 0 18px 20px;
}
.reception-tools {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin: 0 0 18px;
}
.reception-tools button {
  font-size: 12px !important;
  padding: 8px 10px !important;
}

.conversation-log {
  max-height: calc(100vh - 430px);
  min-height: 280px;
  overflow: auto;
  padding: 16px;
  background: #101e2c;
  border: 1px solid #304359;
  border-radius: 12px;
}
.conversation-log > header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  color: #aabbd1;
}
.conversation-log h3 {
  margin: 0;
  font-size: 15px;
}
.conversation-log header span {
  font-size: 12px;
}
.turn-number {
  text-align: center;
  color: #6f829d;
  font-size: 10px;
  margin: 16px 0;
}
.message {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  margin: 18px 0;
}
.message.doctor {
  flex-direction: row-reverse;
}
.avatar {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  flex-shrink: 0;
  border-radius: 10px;
  background: #284a45;
  color: #9ddcc8;
  font-size: 13px;
}
.doctor .avatar {
  background: #423654;
  color: #cebaee;
}
.message > div {
  max-width: 80%;
}
.message small {
  display: block;
  margin-bottom: 6px;
  color: #9ccbbc;
  font-size: 12px;
}
.doctor small {
  text-align: right;
  color: #bba6dc;
}
.message p {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  background: #213d38;
  border: 1px solid #78b59a25;
  border-radius: 3px 14px 14px;
  padding: 12px 16px;
  margin: 0;
  line-height: 1.85;
  font-size: 15px;
  color: #d9e9e4;
}
.doctor p {
  background: #35304a;
  border-color: #a18ac830;
  border-radius: 14px 3px 14px 14px;
  color: #e5dfee;
}
.record-overlay {
  position: fixed;
  inset: 0;
  z-index: 1000;
  background: #020912b8;
  backdrop-filter: blur(5px);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
}
.record-dialog {
  width: min(100%, 1000px);
  max-height: 90vh;
  display: flex;
  flex-direction: column;
  background: #152638;
  color: #dce7f6;
  border: 1px solid #3c516c;
  border-radius: 18px;
  box-shadow: 0 24px 70px #0007;
  overflow: hidden;
}
.record-dialog-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 22px 28px;
  border-bottom: 1px solid #35485f;
  background: linear-gradient(110deg, #22394b, #202b42);
}
.record-dialog-header h2 {
  font-size: 23px;
  margin: 6px 0 0;
}
.record-dialog-header small {
  color: #9bb0c8;
}
.record-dialog-header button {
  color: #bcccdf;
  background: #8d9fb518;
  border: 1px solid #6b7a8f55;
  border-radius: 9px;
  width: 36px;
  height: 36px;
  cursor: pointer;
  font-size: 23px;
}
.record-dialog-body {
  overflow: auto;
  padding: 22px 28px;
}
.formatted-records {
  margin: 0;
}
.formatted-records > div {
  display: grid;
  grid-template-columns: 160px 1fr;
  gap: 20px;
  padding: 18px 12px;
  border-bottom: 1px solid #30465b;
}
.formatted-records dt {
  font-weight: 600;
  font-size: 14px;
  color: #b6c5da;
}
.formatted-records dd {
  margin: 0;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  font-size: 15px;
  line-height: 1.9;
}
.formatted-records small {
  display: block;
  font-size: 11px;
  margin-top: 7px;
  color: #8098b5;
  font-weight: 400;
}
.unfilled {
  color: #6f859f;
  font-style: italic;
}
.body-batch {
  margin-bottom: 20px;
}
.body-batch > header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #76b7a512;
  padding: 12px 16px;
  border-radius: 10px;
}
.body-batch h3 {
  margin: 0;
  color: #92d3bd;
}
.body-batch header span {
  font-size: 12px;
  color: #a1b5ca;
}
.module-record {
  background: #1b2e42;
  border: 1px solid #334961;
  padding: 18px;
  border-radius: 12px;
  margin-bottom: 14px;
}
.module-record h3 {
  font-size: 15px;
  margin: 0 0 12px;
}
.module-record p {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  font-size: 14px;
  line-height: 1.85;
  margin: 8px 0;
}

.empty-record {
  text-align: center;
  padding: 36px;
  color: #8ba1ba;
}
[tabindex="-1"]:focus {
  outline: 2px solid #ab8ed1;
  outline-offset: 2px;
}
@media (max-width: 650px) {
  .formatted-records > div {
    grid-template-columns: 1fr;
    gap: 8px;
  }
  .record-dialog-body {
    padding: 16px;
  }
  .record-overlay {
    padding: 12px;
  }
  .body-batch > header {
    align-items: flex-start;
    flex-direction: column;
  }
}
</style>
