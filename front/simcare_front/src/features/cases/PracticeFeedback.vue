<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from "vue";
import { caseApi } from "./case-api";
import CaseImage from "./CaseImage.vue";
import CaseIcon from "./CaseIcon.vue";
const dimensionIcon = (name) => {
  if (/问诊|病史/.test(name)) return "stethoscope";
  if (/安全/.test(name)) return "shield";
  if (/查体|体格/.test(name)) return "pulse";
  if (/辅助|检验|检查/.test(name)) return "microscope";
  if (/诊断|鉴别/.test(name)) return "search";
  if (/用药|处置|治疗/.test(name)) return "pill";
  if (/沟通|交接|记录/.test(name)) return "message";
  return "clipboard";
};
const props = defineProps({
  caseId: { type: [String, Number], required: true },
  practiceId: { type: [String, Number], required: true },
  draft: { type: Object, required: true },
});
const stages = ref([]),
  error = ref(""),
  loading = ref(true),
  selected = ref(-1),
  tab = ref("评分细节"),
  filter = ref("全部");
let timer,
  disposed = false;
async function load() {
  clearTimeout(timer);
  try {
    const result = await caseApi(
      `/${props.caseId}/practice/${props.practiceId}/feedback`,
    );
    if (disposed) return;
    if (!Array.isArray(result.stages))
      throw new Error("练习记录读取失败，请重试");
    stages.value = result.stages;
    error.value = "";
    if (stages.value.some((s) => ["PENDING", "RUNNING"].includes(s.status)))
      timer = setTimeout(load, 5000);
  } catch (e) {
    if (!disposed) error.value = e.message || "读取失败，请重试";
  } finally {
    if (!disposed) loading.value = false;
  }
}
onMounted(load);
onBeforeUnmount(() => {
  disposed = true;
  clearTimeout(timer);
});
const all = computed(() =>
  stages.value.flatMap((s) =>
    s.items.map((i) => ({ ...i, stage: s.name, stageIndex: s.index })),
  ),
);
const total = computed(() =>
  all.value.reduce((n, i) => n + Number(i.score || 0), 0),
);
const maximum = computed(() =>
  all.value.reduce((n, i) => n + Number(i.maxScore || 0), 0),
);
const scored = computed(() => all.value.filter((i) => i.score !== null).length);
const pending = computed(() =>
  stages.value.some((s) => ["PENDING", "RUNNING"].includes(s.status)),
);
const status = (s) =>
  ({
    PENDING: "评分中",
    RUNNING: "评分中",
    SUCCEEDED: "已评分",
    FAILED: "评分失败",
    UNAVAILABLE: "暂无评分记录",
  })[s];
const sum = (s, key) => s.items.reduce((n, i) => n + Number(i[key] || 0), 0);
const number = (n) => Number(n).toFixed(2).replace(/\.00$/, "");
const kind = (i) =>
  i.score === null
    ? "待复核"
    : Number(i.score) >= Number(i.maxScore)
      ? "亮点"
      : i.safetyCritical
        ? "风险提醒"
        : "待改进";
const visible = computed(() =>
  all.value.filter(
    (i) =>
      (selected.value < 0 || i.stageIndex === selected.value) &&
      (filter.value === "全部" || kind(i) === filter.value),
  ),
);
const answers = computed(() =>
  stages.value.filter((s) => selected.value < 0 || s.index === selected.value),
);
const dimensions = computed(() => {
  const groups = new Map();
  all.value.forEach((i) => {
    const g = groups.get(i.dimension) || {
      name: i.dimension,
      score: 0,
      max: 0,
    };
    g.score += Number(i.score || 0);
    g.max += Number(i.maxScore || 0);
    groups.set(i.dimension, g);
  });
  return [...groups.values()];
});
const labels = {
  question: "医生",
  answer: "患者",
  patientQuestion: "患者",
  doctorAnswer: "医生",
  name: "名称",
  kind: "类型",
  exam: "检查项目",
  status: "状态",
  batch: "批次",
  time: "时间",
  category: "分类",
  section: "部位",
  value: "结果",
  dose: "剂量",
  unit: "单位",
  frequency: "频次",
  route: "给药途径",
  duration: "疗程",
  total: "总量",
  note: "备注",
  parameters: "操作参数",
  department: "科室",
  tests: "复查项目",
  purpose: "目的",
  pending: "待追踪结果",
  owner: "负责人",
  instructions: "用药说明",
  reconciliation: "药物安排",
};
function content(value) {
  if (Array.isArray(value)) return value.map(content).join("\n\n");
  if (value && typeof value === "object")
    return Object.entries(value)
      .filter(
        ([k, v]) =>
          !["id", "medicineId", "isDelete", "sourceId"].includes(k) &&
          v !== "" &&
          v != null,
      )
      .map(([k, v]) => `${labels[k] || k}：${content(v)}`)
      .join("\n");
  return String(value ?? "");
}
</script>
<template>
  <div class="feedback-page">
    <p v-if="error" role="alert">
      {{ error }} <button @click="load">重新加载</button>
    </p>
    <p v-if="loading">正在读取练习结果…</p>
    <template v-else>
      <div v-if="pending" class="feedback-scoring" role="status">
        <i></i>
        <div>
          <b>AI 评分中…</b>
          <p>正在分析训练记录与评分依据，请稍候。</p>
        </div>
      </div>
      <aside class="feedback-overview">
        <section class="feedback-patient">
          <CaseImage
            :image="draft.info.cover || draft.scenes[0]?.image"
            alt="患者背景"
          />
          <div>
            <h2>
              患者 {{ draft.patient?.name || draft.info.name }}
              <small
                >{{ ["未知", "男", "女"][draft.patient?.gender || 0] }}
                {{ draft.patient?.age ?? "—" }}岁</small
              >
            </h2>
            <p>案例 {{ draft.info.name }}</p>
            <p>
              当前完成阶段 第 5 阶段 <span class="feedback-label">反馈</span>
            </p>
            <small>{{
              pending ? "后台评分中，结果将自动更新" : "本次练习反馈"
            }}</small>
          </div>
        </section>
        <section class="feedback-card">
          <h2>
            总体评价
            <small>{{
              scored < all.length ? "已完成评分的累计得分" : "总得分"
            }}</small>
          </h2>
          <div class="feedback-summary">
            <div
              class="feedback-ring"
              :style="{
                '--progress': `${maximum ? (total / maximum) * 100 : 0}%`,
              }"
            >
              <div>
                <strong>{{ pending ? "待评" : number(total) }}</strong
                ><span>/ {{ number(maximum) }}</span>
              </div>
            </div>
            <div class="feedback-completion">
              <b>阶段评分完成度</b
              ><progress :value="scored" :max="all.length || 1" /><span
                >{{ scored }} / {{ all.length }} 项</span
              >
              <div class="feedback-counts">
                <span
                  ><i
                    class="summary-symbol summary-symbol--good"
                    aria-hidden="true"
                    >✓</i
                  >已达标要点
                  <b>{{
                    all.filter((i) => kind(i) === "亮点").length
                  }}</b></span
                ><span
                  ><i
                    class="summary-symbol summary-symbol--waiting"
                    aria-hidden="true"
                    ><svg viewBox="0 0 24 24">
                      <circle cx="12" cy="12" r="8" />
                      <path d="M12 6v6h5" /></svg></i
                  >待完善要点
                  <b>{{
                    all.filter((i) => kind(i) === "待改进").length
                  }}</b></span
                ><span
                  ><i
                    class="summary-symbol summary-symbol--risk"
                    aria-hidden="true"
                    >!</i
                  >关键遗漏
                  <b>{{
                    all.filter((i) => kind(i) === "风险提醒").length
                  }}</b></span
                >
              </div>
            </div>
          </div>
          <h3>各维度得分</h3>
          <div class="feedback-dimension-grid">
            <div
              v-for="d in dimensions"
              :key="d.name"
              class="feedback-dimension"
            >
              <span class="dimension-heading"
                ><i class="dimension-icon"
                  ><CaseIcon :name="dimensionIcon(d.name)" /></i
                >{{ d.name }}</span
              ><b>{{
                pending ? "待评" : `${number(d.score)} / ${number(d.max)}`
              }}</b>
              <progress
                :value="d.score"
                :max="d.max || 1"
                :aria-label="`${d.name}得分`"
              />
            </div>
          </div>
          <p v-if="!all.length" class="feedback-muted">本次练习未设置评分项</p>
        </section>
        <section class="feedback-card">
          <h2>各阶段得分</h2>
          <button
            v-for="s in stages"
            :key="s.index"
            class="feedback-stage"
            :class="{ active: selected === s.index }"
            :aria-pressed="selected === s.index"
            @click="selected = selected === s.index ? -1 : s.index"
          >
            <span
              ><b>{{ s.index + 1 }}. {{ s.name }}</b
              ><small>{{ status(s.status) }}</small></span
            ><strong
              >{{ s.status === "SUCCEEDED" ? number(sum(s, "score")) : "—" }}
              <small>/ {{ number(sum(s, "maxScore")) }}</small></strong
            ></button
          ><small class="feedback-muted"
            >AI 评分仅供教学参考，请结合答题记录核对。</small
          >
        </section>
        <section class="feedback-review-tip">
          <b>复盘建议</b>
          <p>
            先查看失分项的评分说明，再切换答题记录核对当时的判断与处置。点击阶段卡片，可聚焦单个阶段。
          </p>
        </section>
      </aside>
      <section class="feedback-card feedback-detail">
        <header>
          <h2><CaseIcon name="pulse" />实时反馈与证据</h2>
        </header>
        <div class="feedback-stage-select">
          <label for="feedback-stage">查看阶段</label>
          <select id="feedback-stage" v-model="selected" aria-label="选择阶段">
            <option :value="-1">全部阶段</option>
            <option v-for="s in stages" :key="s.index" :value="s.index">
              {{ s.name }}
            </option>
          </select>
        </div>
        <nav class="feedback-tabs">
          <button
            v-for="t in ['评分细节', '答题记录']"
            :key="t"
            :class="{ active: tab === t }"
            @click="tab = t"
          >
            {{ t }}
          </button>
        </nav>
        <div v-if="tab === '评分细节'">
          <div class="feedback-filters">
            <button
              v-for="f in ['全部', '亮点', '待改进', '风险提醒', '待复核']"
              :key="f"
              :class="{ active: filter === f }"
              @click="filter = f"
            >
              {{ f }}（{{
                all.filter(
                  (i) =>
                    (selected < 0 || i.stageIndex === selected) &&
                    (f === "全部" || kind(i) === f),
                ).length
              }}）
            </button>
          </div>
          <article
            v-for="i in visible"
            :key="`${i.stageIndex}-${i.id}`"
            class="feedback-item"
          >
            <div class="feedback-item-heading">
              <span class="feedback-muted"
                >{{ i.stage }} · {{ i.dimension }}</span
              ><span
                :class="['feedback-badge', { good: kind(i) === '亮点' }]"
                >{{ kind(i) }}</span
              ><strong
                >{{ i.score === null ? "—" : number(i.score) }} /
                {{ number(i.maxScore) }}</strong
              >
            </div>
            <h3>{{ i.name }}</h3>
            <p><b>评分依据 </b>{{ i.reason || "等待AI按案例评分标准评价" }}</p>
            <details>
              <summary>评分标准</summary>
              <p
                v-for="key in ['detail', 'full', 'partial', 'zero']"
                :key="key"
              >
                {{ i[key] }}
              </p>
            </details>
          </article>
          <p v-if="!visible.length" class="feedback-empty">暂无对应评分项</p>
        </div>
        <div v-else>
          <section v-for="s in answers" :key="s.index">
            <h3 class="feedback-answer-stage">{{ s.name }}</h3>
            <details
              v-for="a in s.answers"
              :key="a.id"
              class="feedback-answer"
              open
            >
              <summary>{{ a.source }}</summary>
              <p>{{ content(a.content) }}</p>
            </details>
            <p v-if="!s.answers.length" class="feedback-empty">
              本阶段未记录答题内容
            </p>
          </section>
        </div>
      </section>
    </template>
  </div>
</template>
<style scoped>
.feedback-page {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1.1fr);
  gap: 16px;
  padding: 18px;
  color: #183554;
}
.feedback-overview {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.feedback-card,
.feedback-patient {
  background: #fbfdff;
  border: 1px solid #d6e3ef;
  border-radius: 12px;
  padding: 18px;
  box-shadow: 0 3px 10px #18355405;
}
.feedback-patient {
  display: flex;
  gap: 16px;
  align-items: center;
  background: #edf5fc;
}
.feedback-patient :deep(img) {
  width: 110px;
  height: 82px;
  object-fit: cover;
  border-radius: 8px;
}
.feedback-patient h2,
.feedback-card h2 {
  font-size: 17px;
  margin: 0 0 12px;
}
.feedback-patient p {
  margin: 8px 0;
}
.feedback-card h3 {
  font-size: 14px;
  margin: 14px 0 10px;
}
.feedback-card small,
.feedback-muted {
  font-size: 12px;
  color: #788a9e;
}
.feedback-summary {
  display: flex;
  gap: 24px;
  align-items: center;
  padding: 10px 0 20px;
}
.feedback-ring {
  width: 136px;
  height: 136px;
  flex: none;
  border-radius: 50%;
  background: conic-gradient(#44978e var(--progress), #dce7f0 0);
  padding: 11px;
  box-sizing: border-box;
}
.feedback-ring > div {
  border-radius: 50%;
  background: #fbfdff;
  height: 100%;
  display: flex;
  justify-content: center;
  align-items: center;
  gap: 5px;
}
.feedback-ring strong {
  font-size: 30px;
}
.feedback-ring span {
  font-size: 12px;
  color: #788a9e;
}
.feedback-completion {
  flex: 1;
  font-size: 13px;
}
.feedback-completion progress {
  display: block;
  width: 100%;
  height: 8px;
  margin: 14px 0 8px;
  accent-color: #41988d;
}
.feedback-counts {
  display: flex;
  gap: 6px;
  margin-top: 15px;
}
.feedback-counts > span {
  flex: 1;
  text-align: center;
  padding: 10px 3px;
  background: #edf4f9;
  border-radius: 7px;
  font-size: 11px;
}
.feedback-counts b {
  display: block;
  font-size: 20px;
  margin-top: 5px;
}
.feedback-dimension,
.feedback-stage {
  display: flex;
  align-items: center;
  justify-content: space-between;
  border: 1px solid #dfe8f0;
  border-radius: 7px;
  padding: 12px;
  margin: 8px 0;
  font-size: 13px;
}
.feedback-stage {
  width: 100%;
  background: transparent;
  text-align: left;
  color: inherit;
  cursor: pointer;
}
.feedback-stage small {
  display: block;
  margin-top: 4px;
}
.feedback-stage strong small {
  display: inline;
}
.feedback-stage.active {
  background: #e9f5f4;
  border-color: #78aaa9;
}
.feedback-detail {
  min-height: 560px;
}
.feedback-detail header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
}
.feedback-detail select {
  border: 1px solid #d6e3ef;
  border-radius: 6px;
  background: white;
  padding: 7px;
  color: inherit;
}
.feedback-tabs {
  display: flex;
  border-bottom: 1px solid #dce7ef;
  margin: 8px 0 12px;
}
.feedback-tabs button {
  padding: 12px 24px;
  border: 0;
  background: transparent;
  color: inherit;
  cursor: pointer;
}
.feedback-tabs .active {
  border-bottom: 3px solid #ae2341;
  color: #ae2341;
  background: #fcf2f5;
}
.feedback-filters {
  display: flex;
  gap: 8px;
}
.feedback-filters button {
  flex: 1;
  padding: 7px;
  border: 1px solid #dce7ef;
  background: transparent;
  border-radius: 6px;
  color: #547c92;
  cursor: pointer;
}
.feedback-filters .active {
  background: #e9f3f5;
  border-color: #80aab9;
}
.feedback-item {
  padding: 14px 0;
  border-bottom: 1px solid #e0e9f0;
}
.feedback-item-heading {
  display: flex;
  gap: 10px;
  align-items: center;
}
.feedback-item-heading strong {
  margin-left: auto;
  font-size: 15px;
  color: #397e75;
}
.feedback-badge {
  font-size: 11px;
  background: #fcf0e6;
  color: #a86523;
  border-radius: 5px;
  padding: 3px 6px;
}
.feedback-badge.good {
  background: #e3f3ee;
  color: #308578;
}
.feedback-item h3 {
  margin: 8px 0;
}
.feedback-item p,
.feedback-answer p {
  font-size: 13px;
  line-height: 1.7;
  margin: 7px 0;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}
.feedback-item summary {
  font-size: 12px;
  color: #65879b;
  cursor: pointer;
}
.feedback-answer {
  border: 1px solid #dee8f0;
  border-radius: 7px;
  margin: 8px 0;
  padding: 12px;
}
.feedback-answer summary {
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}
.feedback-answer-stage {
  color: #36808e;
}
.feedback-empty {
  text-align: center;
  color: #8191a2;
  padding: 35px;
  font-size: 13px;
}
@media (max-width: 1000px) {
  .feedback-page {
    grid-template-columns: 1fr;
  }
}
@media (max-width: 500px) {
  .feedback-summary {
    flex-direction: column;
  }
  .feedback-completion {
    width: 100%;
  }
}
.feedback-page {
  max-width: 1680px;
  margin: auto;
  padding: 24px;
  gap: 20px;
  grid-template-columns: minmax(340px, 0.85fr) minmax(0, 1.3fr);
  align-items: start;
}
.feedback-hero {
  grid-column: 1/-1;
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 25px 30px;
  border-radius: 16px;
  background: linear-gradient(110deg, #12364a, #235b69);
  color: #fff;
  position: relative;
  overflow: hidden;
  box-shadow: 0 10px 30px #18355412;
}
.feedback-hero:after {
  content: "";
  position: absolute;
  width: 260px;
  height: 260px;
  border: 45px solid #ffffff06;
  border-radius: 50%;
  right: 200px;
  top: -170px;
  pointer-events: none;
}
.feedback-eyebrow {
  font-size: 11px;
  letter-spacing: 2px;
  color: #b9d8df;
}
.feedback-hero h1 {
  font-size: 27px;
  margin: 10px 0;
  font-weight: 650;
  letter-spacing: 1px;
}
.feedback-hero p {
  font-size: 13px;
  color: #c4dbe3;
  margin: 0;
}
.feedback-hero-status {
  font-size: 13px;
  background: #ffffff10;
  border: 1px solid #ffffff24;
  border-radius: 12px;
  padding: 15px 22px;
}
.feedback-hero-status small {
  display: block;
  font-size: 11px;
  color: #bbd5dd;
  margin: 8px 0 0 13px;
}
.feedback-status-dot {
  display: inline-block;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #8cdbbd;
  margin-right: 8px;
}
.feedback-metrics {
  grid-column: 1/-1;
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 14px;
}
.feedback-metrics > div {
  background: #fff;
  border: 1px solid #e1e9ef;
  border-radius: 12px;
  padding: 16px 22px;
  border-top: 3px solid #87b5c0;
}
.feedback-metrics > div:last-child {
  border-top-color: #c38a79;
}
.feedback-metrics span {
  font-size: 12px;
  color: #748797;
  display: block;
}
.feedback-metrics strong {
  font-size: 28px;
  display: block;
  margin-top: 8px;
  font-weight: 650;
  color: #23495d;
}
.feedback-metrics small {
  font-size: 12px;
  font-weight: 400;
  color: #8495a3;
  margin-left: 9px;
}
.feedback-card {
  background: #fff;
  border-color: #e0e9ef;
  padding: 22px;
  border-radius: 14px;
  box-shadow: 0 4px 18px #15384c04;
}
.feedback-card h2 {
  font-size: 16px;
  display: flex;
  gap: 10px;
  align-items: center;
}
.feedback-card h2:before {
  content: "";
  width: 4px;
  height: 16px;
  border-radius: 4px;
  background: #568e9d;
}
.feedback-patient {
  background: linear-gradient(120deg, #eff7f8, #f8fbfd);
  border-color: #dce9ed;
}
.feedback-patient :deep(.case-image-placeholder) {
  width: 80px;
  height: 80px;
  flex: none;
  border-radius: 12px;
}
.feedback-patient :deep(img) {
  width: 80px;
  height: 80px;
  border-radius: 12px;
}
.feedback-ring {
  width: 145px;
  height: 145px;
  padding: 10px;
}
.feedback-ring strong {
  font-size: 35px;
}
.feedback-counts > span:nth-child(1) {
  background: #e9f5f0;
  color: #327a66;
}
.feedback-counts > span:nth-child(2) {
  background: #fff3e7;
  color: #a07238;
}
.feedback-counts > span:nth-child(3) {
  background: #fbeef0;
  color: #ae5063;
}
.feedback-dimension {
  display: grid;
  grid-template-columns: 1fr auto;
  border: 0;
  background: #f7fafc;
  padding: 12px 14px;
  gap: 10px;
}
.feedback-dimension progress {
  grid-column: 1/-1;
  width: 100%;
  height: 5px;
  accent-color: #5a9caa;
  border: 0;
}
.feedback-stage {
  padding: 14px;
  background: #fbfcfe;
  border-color: #e3ebf0;
  transition:
    background 0.15s,
    border-color 0.15s;
}
.feedback-stage:hover {
  background: #edf6f7;
  border-color: #94bac3;
}
.feedback-stage.active {
  box-shadow: inset 3px 0 #448a98;
}
.feedback-stage strong {
  color: #347a83;
}
.feedback-detail {
  min-height: 700px;
}
.feedback-detail header {
  padding-bottom: 6px;
}
.feedback-tabs {
  gap: 8px;
}
.feedback-tabs button {
  font-weight: 600;
}
.feedback-item {
  padding: 15px 12px;
  margin-top: 8px;
  border: 1px solid #e5edf2;
  border-radius: 9px;
  background: #fcfdff;
}
.feedback-item h3 {
  font-size: 14px;
}
.feedback-item p {
  color: #536b80;
  line-height: 1.75;
}
.feedback-badge {
  border-radius: 20px;
  padding: 3px 9px;
}
.feedback-answer {
  background: #f9fbfd;
  border-color: #e3ebf1;
}
.feedback-answer summary {
  color: #2e7186;
}
.feedback-review-tip {
  border: 1px solid #dae8ed;
  background: #eff7f9;
  border-radius: 12px;
  padding: 16px 20px;
  font-size: 12px;
  color: #517487;
}
.feedback-review-tip p {
  line-height: 1.8;
  margin: 7px 0 0;
}
.feedback-review-tip b {
  color: #2d6173;
}
@media (max-width: 1000px) {
  .feedback-page {
    grid-template-columns: 1fr;
  }
  .feedback-metrics {
    grid-template-columns: repeat(2, 1fr);
  }
  .feedback-hero {
    gap: 15px;
  }
  .feedback-hero-status {
    flex-shrink: 0;
  }
}
@media (max-width: 600px) {
  .feedback-page {
    padding: 12px;
  }
  .feedback-hero {
    flex-direction: column;
    align-items: flex-start;
    padding: 22px;
  }
  .feedback-hero h1 {
    font-size: 23px;
  }
  .feedback-metrics {
    gap: 8px;
  }
  .feedback-metrics > div {
    padding: 12px;
  }
  .feedback-card {
    padding: 16px;
  }
}
.feedback-page {
  max-width: none;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  padding: 20px;
  gap: 16px;
  background: #f5f9ff;
}
.feedback-scoring {
  grid-column: 1/-1;
  display: flex;
  gap: 16px;
  align-items: center;
  padding: 24px;
  background: #eff9fc;
  border: 1px solid #b9dfe9;
  border-radius: 14px;
  color: #2f7893;
}
.feedback-scoring b {
  font-size: 18px;
}
.feedback-scoring p {
  margin: 10px 0 0;
  font-size: 14px;
}
.feedback-scoring i {
  width: 26px;
  height: 26px;
  border: 4px solid #cbe5ed;
  border-bottom-color: #37839a;
  border-radius: 50%;
  animation: feedback-spin 1s linear infinite;
}
@keyframes feedback-spin {
  to {
    transform: rotate(360deg);
  }
}
.feedback-patient {
  padding: 12px 16px;
  background: linear-gradient(110deg, #fff, #e9f1fc);
  gap: 22px;
}
.feedback-patient :deep(img),
.feedback-patient :deep(.case-image-placeholder) {
  width: 140px;
  height: 110px;
  border-radius: 9px;
}
.feedback-patient h2 {
  font-size: 21px;
}
.feedback-patient h2 small {
  font-size: 15px;
  font-weight: 400;
  color: #183554;
}
.feedback-label {
  color: #aa2541;
  background: #fae7ed;
  padding: 4px 9px;
  border-radius: 4px;
  font-weight: bold;
}
.feedback-card {
  background: linear-gradient(120deg, #fff, #f4f8fe);
  padding: 18px;
  border-radius: 14px;
}
.feedback-card h2:before {
  display: none;
}
.feedback-card h2 {
  font-size: 19px;
}
.feedback-card h2 small {
  font-size: 12px;
}
.feedback-summary {
  padding: 22px 0 26px;
  gap: 26px;
}
.feedback-ring {
  width: 180px;
  height: 180px;
  padding: 13px;
  background: conic-gradient(
    from 220deg,
    #4b9e98 0 var(--progress),
    #d7e4ef var(--progress) 80%,
    transparent 80%
  );
  box-shadow: 0 20px 22px -22px #6abdb1;
}
.feedback-ring strong {
  font-size: 38px;
}
.feedback-completion > b {
  font-size: 18px;
}
.feedback-counts {
  gap: 9px;
  margin-top: 20px;
}
.feedback-counts > span {
  font-size: 13px;
  padding: 20px 6px;
}
.feedback-counts b {
  font-size: 28px;
  margin-top: 20px;
}
.feedback-counts > span:nth-child(2) {
  background: #eaf1fc;
  color: #235084;
}
.feedback-overview > .feedback-card:first-of-type {
  display: block;
}
.feedback-dimension {
  display: inline-flex;
  width: calc(50% - 6px);
  box-sizing: border-box;
  min-height: 58px;
  border: 1px solid #cfdff0;
  background: #f5f9ff;
  margin: 5px 3px;
  padding: 12px;
  justify-content: space-between;
}
.feedback-dimension progress {
  display: none;
}
.feedback-card > h3 {
  border-top: 1px solid #dce7f0;
  padding-top: 18px;
  font-size: 19px;
}
.feedback-detail {
  min-height: 700px;
}
.feedback-detail header h2 {
  color: #a72541;
}
.feedback-tabs {
  margin: 0;
  justify-content: flex-end;
  border: 0;
}
.feedback-tabs button {
  padding: 6px 12px;
  font-size: 12px;
}
.feedback-filters {
  padding: 7px 0;
  background: #f6faff;
  border-top: 1px solid #d9e6f1;
  border-bottom: 1px solid #d9e6f1;
  gap: 8px;
}
.feedback-filters button {
  font-size: 12px;
  white-space: nowrap;
  padding: 9px 3px;
  position: relative;
}
.feedback-filters .active {
  background: #fff;
  border-color: #d3e3ef;
}
.feedback-filters .active:after {
  content: "";
  height: 3px;
  position: absolute;
  bottom: -5px;
  left: 20%;
  right: 20%;
  background: #a92440;
  border-radius: 2px;
}
.feedback-item {
  position: relative;
  border: 0;
  border-bottom: 1px solid #dce7f0;
  border-radius: 0;
  background: transparent;
  margin: 0;
  padding: 24px 12px 22px 86px;
}
.feedback-item:before {
  content: "◷";
  position: absolute;
  left: 53px;
  top: 25px;
  width: 24px;
  height: 24px;
  background: #ba792d;
  border-radius: 50%;
  color: #fff;
  text-align: center;
  line-height: 24px;
  z-index: 1;
}
.feedback-item:after {
  content: "";
  position: absolute;
  left: 65px;
  top: 52px;
  bottom: 10px;
  width: 1px;
  background: #bedbdc;
}
.feedback-item-heading > .feedback-muted {
  position: absolute;
  left: 0;
  top: 30px;
  width: 49px;
  font-size: 11px;
  overflow-wrap: anywhere;
}
.feedback-item h3 {
  display: inline;
  font-size: 15px;
}
.feedback-item-heading {
  margin-bottom: 8px;
}
.feedback-item p {
  margin-top: 20px;
  color: #233952;
}
.feedback-item details {
  font-size: 11px;
}
.feedback-review-tip {
  display: none;
}
@media (max-width: 1100px) {
  .feedback-summary {
    gap: 12px;
  }
  .feedback-ring {
    width: 130px;
    height: 130px;
  }
  .feedback-counts > span {
    font-size: 11px;
  }
  .feedback-filters {
    flex-wrap: wrap;
  }
  .feedback-filters button {
    min-width: 75px;
  }
}
@media (max-width: 850px) {
  .feedback-page {
    grid-template-columns: 1fr;
  }
  .feedback-dimension {
    width: 100%;
    margin: 5px 0;
  }
  .feedback-patient :deep(img) {
    width: 100px;
    height: 100px;
  }
}
.feedback-dimension {
  display: grid;
  grid-template-columns: 1fr auto;
  width: 100%;
  margin: 8px 0;
  padding: 15px 18px;
  gap: 12px;
  border: 1px solid #d5e3ed;
  border-radius: 10px;
  background: linear-gradient(110deg, #f8fbff, #f0f7fa);
}
.feedback-dimension > span {
  font-size: 14px;
}
.feedback-dimension > b {
  font-size: 16px;
  color: #286f80;
  font-variant-numeric: tabular-nums;
}
.feedback-dimension progress,
.feedback-completion progress {
  display: block;
  grid-column: 1/-1;
  appearance: none;
  -webkit-appearance: none;
  width: 100%;
  height: 12px;
  border: 0;
  border-radius: 20px;
  overflow: hidden;
  background: #dce7ef;
}
.feedback-dimension progress::-webkit-progress-bar,
.feedback-completion progress::-webkit-progress-bar {
  background: #dce7ef;
  border-radius: 20px;
}
.feedback-dimension progress::-webkit-progress-value,
.feedback-completion progress::-webkit-progress-value {
  background: linear-gradient(90deg, #4d98aa, #62b6a8);
  border-radius: 20px;
}
.feedback-dimension progress::-moz-progress-bar,
.feedback-completion progress::-moz-progress-bar {
  background: linear-gradient(90deg, #4d98aa, #62b6a8);
  border-radius: 20px;
}
.summary-symbol {
  display: inline-flex;
  vertical-align: middle;
  justify-content: center;
  align-items: center;
  width: 27px;
  height: 27px;
  margin-right: 7px;
  border-radius: 50%;
  color: white;
  font-size: 22px;
  font-style: normal;
  font-weight: 700;
  flex: none;
}
.summary-symbol--good {
  background: #3e8876;
}
.summary-symbol--waiting {
  background: #437cb6;
}
.summary-symbol--risk {
  background: #af3e55;
}
.summary-symbol svg {
  width: 22px;
  height: 22px;
  fill: none;
  stroke: currentColor;
  stroke-width: 2;
  stroke-linecap: round;
  stroke-linejoin: round;
}
.feedback-counts > span {
  line-height: 28px;
}
.feedback-counts b {
  line-height: 1.2;
}
@media (max-width: 1150px) {
  .summary-symbol {
    display: flex;
    margin: 0 auto 8px;
  }
}
.feedback-dimension-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  margin-top: 14px;
}
.feedback-dimension-grid .feedback-dimension {
  width: auto;
  margin: 0;
  min-width: 0;
  padding: 16px;
  grid-template-columns: 1fr;
  gap: 14px;
  background: linear-gradient(130deg, #fff, #f0f7fa);
  border-color: #d7e5ee;
  box-shadow: 0 3px 10px #18355404;
}
.dimension-heading {
  display: flex;
  align-items: center;
  gap: 10px;
  font-weight: 600;
  min-height: 36px;
}
.dimension-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  flex: none;
  border-radius: 10px;
  background: #e5f2f5;
  color: #35839b;
}
.dimension-icon .case-icon {
  width: 24px;
  height: 24px;
}
.feedback-dimension-grid .feedback-dimension > b {
  font-size: 23px;
  padding-left: 46px;
}
.feedback-dimension-grid progress {
  height: 9px;
}
.feedback-detail header {
  display: block;
  padding-bottom: 12px;
  border-bottom: 1px solid #dce7f0;
}
.feedback-detail header h2 {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 0;
}
.feedback-detail header .case-icon {
  width: 27px;
  height: 27px;
  color: #39849e;
}
.feedback-stage-select {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 14px 0 8px;
  color: #71869b;
  font-size: 12px;
}
.feedback-stage-select select {
  min-width: 165px;
  max-width: 100%;
  border: 1px solid #d6e3ef;
  border-radius: 8px;
  padding: 9px 12px;
  background: #f9fcff;
  color: #23435d;
  font: inherit;
  font-size: 13px;
}
.feedback-dimension-grid .feedback-dimension:nth-child(3n + 2) .dimension-icon {
  background: #eaf0fb;
  color: #537cb4;
}
.feedback-dimension-grid .feedback-dimension:nth-child(3n) .dimension-icon {
  background: #edf5ed;
  color: #57865e;
}
@media (max-width: 480px) {
  .feedback-dimension-grid {
    grid-template-columns: 1fr;
  }
}
</style>
