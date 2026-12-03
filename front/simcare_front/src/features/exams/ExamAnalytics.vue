<script setup>
import { ref, computed, watch } from "vue";
import { apiRequest } from "../../shared/api/auth-api";
import ExamIcon from "../student/ExamIcon.vue";
import AnalyticsPie from "./AnalyticsPie.vue";
import { summarize, colors, stageNames } from "./exam-analytics";
const emit = defineEmits(["loaded"]);
const props = defineProps({ examId: { type: String, default: "" } });
const payload = ref({ students: [], items: [] }),
  loading = ref(false),
  error = ref(""),
  person = ref("");
let sequence = 0;
async function load() {
  const seq = ++sequence;
  payload.value = { students: [], items: [] };
  person.value = "";
  error.value = "";
  if (!props.examId) {
    loading.value = false;
    return;
  }
  loading.value = true;
  try {
    const result = await apiRequest(
      `/exam-results/analytics?examId=${props.examId}`,
    );
    if (seq === sequence) { payload.value = result; emit("loaded", result); }
  } catch (e) {
    if (seq === sequence) error.value = e.message;
  } finally {
    if (seq === sequence) loading.value = false;
  }
}
watch(() => props.examId, load, { immediate: true });
const summary = computed(() => summarize(payload.value));
const completion = computed(() => {
  const counts = [0, 0, 0, 0];
  for (const s of payload.value.students) {
    const index =
      s.status === "COMPLETED"
        ? 0
        : s.status === "IN_PROGRESS"
          ? 1
          : s.status === "EXPIRED"
            ? 2
            : 3;
    counts[index]++;
  }
  return ["已提交", "进行中", "已截止未提交", "未开始"].map((name, i) => ({
    name,
    value: counts[i],
    color: colors[i],
  }));
});
const losses = computed(() =>
  summary.value.dimensions.map((d) => ({
    name: d.id,
    value: d.lost,
    color: d.color,
  })),
);
const bins = computed(() => {
  const students = summary.value.students;
  const max = Math.max(10, ...students.map((s) => Number(s.aiScore)));
  const step = Math.max(1, Math.ceil(max / 5));
  return Array.from({ length: 5 }, (_, i) => ({
    label: `${i * step}–${(i + 1) * step}`,
    count: students.filter(
      (s) =>
        Number(s.aiScore) >= i * step &&
        (i === 4
          ? Number(s.aiScore) <= (i + 1) * step
          : Number(s.aiScore) < (i + 1) * step),
    ).length,
  }));
});
const dimensions = computed(() => summary.value.dimensions);
function point(index, ratio = 1) {
  const n = Math.max(3, dimensions.value.length),
    angle = (index / n) * Math.PI * 2 - Math.PI / 2;
  return [
    210 + 125 * ratio * Math.cos(angle),
    170 + 125 * ratio * Math.sin(angle),
  ];
}
function polygon(ratio) {
  return Array.from({ length: Math.max(3, dimensions.value.length) }, (_, i) =>
    point(i, ratio).join(","),
  ).join(" ");
}
const radar = computed(() =>
  dimensions.value
    .map((d, i) => point(i, d.max ? d.score / d.max : 0).join(","))
    .join(" "),
);
const comparison = computed(() =>
  dimensions.value
    .map((d, i) => {
      const rows = summary.value.items.filter(
        (r) => r.dimension === d.id && r.attemptId === person.value,
      );
      const max = rows.reduce((n, r) => n + Number(r.maxScore), 0);
      return point(
        i,
        max ? rows.reduce((n, r) => n + Number(r.score), 0) / max : 0,
      ).join(",");
    })
    .join(" "),
);
const maxDimension = computed(() =>
  Math.max(1, ...dimensions.value.map((d) => d.averageMax)),
);
function f(n) {
  return Number(n || 0).toFixed(2);
}
</script>
<template>
  <section class="exam-analytics">
    <header class="analytics-intro">
      <div>
        <span class="analytics-eyebrow">ASSESSMENT INSIGHTS</span>
        <h2>考试分析</h2>
        <p>从整体表现到诊疗能力，发现教学重点</p>
      </div>
      <button :disabled="loading || !examId" @click="load">
        {{ loading ? "正在更新…" : "刷新分析" }}
      </button>
    </header>
    <p v-if="error" class="results-error" role="alert">{{ error }}</p>
    <div v-if="loading" class="analytics-placeholder" role="status">
      正在整理评分数据…
    </div>
    <template v-else>
      <p class="analytics-scope">
        当前考试 · {{ payload.students.length }} 人应考 ·
        {{ summary.students.length }}
        份已完成评分答卷参与得分分析。得分保留实际分值，未评分不计为零分。
      </p>
      <div class="analytics-grid">
        <article class="analytics-card chart-completion">
          <header>
            <span class="chart-symbol"><ExamIcon name="check" /></span>
            <div>
              <h3>考试完成情况</h3>
              <p>覆盖当前考试全部应考学生</p>
            </div>
          </header>
          <AnalyticsPie :entries="completion" donut />
        </article>
        <article class="analytics-card chart-distribution">
          <header>
            <span class="chart-symbol"><ExamIcon name="list" /></span>
            <div>
              <h3>成绩分布</h3>
              <p>横轴为实际分数区间，末区间包含上限</p>
            </div>
          </header>
          <div v-if="summary.students.length" class="analytics-histogram">
            <div v-for="b in bins" :key="b.label">
              <strong>{{ b.count }} 人</strong
              ><i
                :style="{
                  height: `${Math.max(2, (b.count / Math.max(1, ...bins.map((x) => x.count))) * 170)}px`,
                }"
              /><span>{{ b.label }}</span>
            </div>
          </div>
          <p v-else class="analytics-placeholder">暂无已完成评分的答卷</p>
        </article>
        <article class="analytics-card chart-radar">
          <header>
            <span class="chart-symbol"><ExamIcon name="search" /></span>
            <div>
              <h3>评分维度雷达图</h3>
              <p>各轴按本维度满分比例绘制；悬停查看实际均分</p>
            </div>
          </header>
          <select v-model="person" aria-label="雷达图对比学生">
            <option value="">全班平均表现</option>
            <option
              v-for="s in summary.students"
              :key="s.attemptId"
              :value="s.attemptId"
            >
              对比：{{ s.studentName }} · {{ s.studyId }}
            </option></select
          ><svg
            v-if="dimensions.length"
            class="analytics-radar"
            viewBox="0 0 420 340"
            role="img"
            aria-label="评分维度雷达图"
          >
            <polygon
              v-for="level in [0.25, 0.5, 0.75, 1]"
              :key="level"
              :points="polygon(level)"
              fill="none"
              stroke="#31465c"
            />
            <line
              v-for="(d, i) in dimensions"
              :key="d.id"
              x1="210"
              y1="170"
              :x2="point(i)[0]"
              :y2="point(i)[1]"
              stroke="#31465c"
            />
            <polygon
              :points="radar"
              fill="#66cbb730"
              stroke="#66cbb7"
              stroke-width="2.5"
            />
            <polygon
              v-if="person"
              :points="comparison"
              fill="#bd9aed20"
              stroke="#bd9aed"
              stroke-width="2"
            />
            <g v-for="(d, i) in dimensions" :key="d.id">
              <circle
                :cx="point(i, d.max ? d.score / d.max : 0)[0]"
                :cy="point(i, d.max ? d.score / d.max : 0)[1]"
                r="5"
                :fill="d.color"
              />
              <text
                :x="point(i, 1.2)[0]"
                :y="point(i, 1.2)[1]"
                text-anchor="middle"
                fill="#bfd0e3"
                font-size="11"
              >
                {{ d.id }}
              </text>
              <title>
                {{ d.id }}：均分 {{ f(d.average) }} / {{ f(d.averageMax) }}
              </title>
            </g>
          </svg>
          <p v-else class="analytics-placeholder">暂无维度评分数据</p>
          <p class="analytics-legend">
            ● 全班平均 <span v-if="person">● 所选学生</span>
          </p>
        </article>
        <article class="analytics-card chart-dimensions">
          <header>
            <span class="chart-symbol"><ExamIcon name="clipboard" /></span>
            <div>
              <h3>各维度平均得分</h3>
              <p>实际平均得分 / 本维度平均满分</p>
            </div>
          </header>
          <div class="analytics-bars">
            <div v-for="d in dimensions" :key="d.id" class="dimension-bar">
              <span
                >{{ d.id
                }}<strong
                  >{{ f(d.average) }}
                  <small>/ {{ f(d.averageMax) }}</small></strong
                ></span
              >
              <div
                :style="{ width: `${(d.averageMax / maxDimension) * 100}%` }"
              >
                <i
                  :style="{
                    width: `${d.max ? (d.score / d.max) * 100 : 0}%`,
                    background: d.color,
                  }"
                />
              </div>
            </div>
            <p v-if="!dimensions.length" class="analytics-placeholder">
              暂无维度评分数据
            </p>
          </div>
        </article>
        <article class="analytics-card chart-losses">
          <header>
            <span class="chart-symbol"><ExamIcon name="info" /></span>
            <div>
              <h3>维度失分占比</h3>
              <p>累计失分的构成；受各维度分值权重影响</p>
            </div>
          </header>
          <AnalyticsPie
            v-if="losses.some((d) => d.value > 0)"
            :entries="losses"
          />
          <p v-else class="analytics-placeholder">
            {{
              summary.students.length
                ? "已评分答卷暂无失分"
                : "暂无已完成评分的答卷"
            }}
          </p>
        </article>
        <article class="analytics-card chart-stages">
          <header>
            <span class="chart-symbol"><ExamIcon name="clock" /></span>
            <div>
              <h3>各阶段平均得分</h3>
              <p>四个诊疗阶段的实际均分与满分</p>
            </div>
          </header>
          <div class="analytics-bars">
            <div v-for="s in summary.stages" :key="s.id" class="stage-bar">
              <span
                >{{ stageNames[s.stage]
                }}<strong
                  >{{ f(s.average) }}
                  <small>/ {{ f(s.averageMax) }}</small></strong
                ></span
              >
              <div>
                <i
                  :style="{
                    width: `${s.max ? (s.score / s.max) * 100 : 0}%`,
                    background: s.color,
                  }"
                />
              </div>
            </div>
            <p v-if="!summary.stages.length" class="analytics-placeholder">
              暂无阶段评分数据
            </p>
          </div>
        </article>
        <article class="analytics-card analytics-wide">
          <header>
            <span class="chart-symbol"><ExamIcon name="edit" /></span>
            <div>
              <h3>高频失分项 · TOP 8</h3>
              <p>按未获满分人数占比排序，辅助安排重点教学</p>
            </div>
          </header>
          <div class="analytics-top">
            <div
              v-for="(r, i) in summary.rules
                .filter((r) => r.lost > 0)
                .slice(0, 8)"
              :key="r.id"
              class="analytics-rank"
            >
              <b>{{ String(i + 1).padStart(2, "0") }}</b
              ><span
                >{{ r.name
                }}<small
                  >{{ stageNames[r.stage] }} · {{ r.dimension }}</small
                ></span
              ><strong
                >{{ r.missed }} / {{ r.count }} 人<small
                  >{{ ((r.missed / r.count) * 100).toFixed(1) }}%
                  未获满分</small
                ></strong
              >
            </div>
          </div>
          <p
            v-if="!summary.rules.some((r) => r.lost > 0)"
            class="analytics-placeholder"
          >
            暂无失分项
          </p>
        </article>
      </div>
    </template>
  </section>
</template>
<style scoped>
.exam-analytics {
  color: #dae6f4;
}
.analytics-intro,
.analytics-card header {
  display: flex;
  align-items: center;
  gap: 12px;
  justify-content: space-between;
}
.analytics-intro h2 {
  margin: 0;
}
.analytics-intro p,
.analytics-card p,
.analytics-scope {
  color: #8ea6bd;
  font-size: 12px;
  line-height: 1.6;
}
.analytics-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}
.analytics-card {
  background: linear-gradient(135deg, #162839, #111f2e);
  border: 1px solid #2c4053;
  border-radius: 16px;
  padding: 22px;
  min-width: 0;
}
.analytics-card header {
  justify-content: flex-start;
  margin-bottom: 18px;
}
.analytics-card h3 {
  margin: 0;
  font-size: 16px;
}
.analytics-card header p {
  margin: 6px 0 0;
}
.chart-symbol {
  display: grid;
  place-items: center;
  width: 38px;
  height: 38px;
  background: #29374e;
  color: #b5a3ee;
  border-radius: 11px;
  font-size: 24px;
}
.analytics-wide {
  grid-column: 1/-1;
}
.analytics-placeholder {
  display: grid;
  place-items: center;
  min-height: 220px;
  color: #8ea6bd;
}
.analytics-histogram {
  height: 240px;
  display: flex;
  align-items: flex-end;
  justify-content: space-around;
  gap: 16px;
  padding: 20px;
}
.analytics-histogram > div {
  display: flex;
  flex: 1;
  align-items: center;
  flex-direction: column;
  gap: 10px;
  font-size: 12px;
}
.analytics-histogram i {
  width: 65%;
  background: linear-gradient(#91a5f7, #596cbd);
  border-radius: 7px 7px 0 0;
}
.analytics-radar {
  display: block;
  width: 100%;
  max-height: 300px;
}
.analytics-legend {
  color: #66cbb7 !important;
  text-align: center;
}
.analytics-legend span {
  color: #bd9aed;
  margin-left: 18px;
}
.analytics-bars {
  display: flex;
  flex-direction: column;
  gap: 20px;
  padding-top: 10px;
}
.analytics-bars .dimension-bar {
  border: 0 !important;
  background: none !important;
  padding: 0 !important;
  text-align: left;
}
.analytics-bars span {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  font-size: 13px;
  margin-bottom: 10px;
}
.analytics-bars strong {
  color: #e2edf9;
}
.analytics-bars small {
  color: #8ea6bd;
}
.analytics-bars .dimension-bar > div,
.stage-bar > div {
  height: 12px;
  background: #293d51;
  border-radius: 6px;
  overflow: hidden;
}
.analytics-bars i {
  height: 100%;
  display: block;
  border-radius: 6px;
}
.analytics-top {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}
.analytics-top .analytics-rank {
  display: flex;
  align-items: center;
  text-align: left;
  gap: 14px;
  background: #142332 !important;
  border-color: #2c4053 !important;
}
.analytics-top b {
  color: #9b8dd4;
  font-size: 20px;
}
.analytics-top span {
  flex: 1;
}
.analytics-top small {
  display: block;
  color: #8ea6bd;
  margin-top: 6px;
  font-size: 11px;
}
.analytics-top strong {
  font-size: 13px;
  text-align: right;
}
.exam-analytics :deep(.analytics-pie) {
  display: flex;
  align-items: center;
  gap: 20px;
  min-height: 245px;
}
.exam-analytics :deep(.analytics-pie svg) {
  width: 48%;
  max-width: 240px;
  flex-shrink: 0;
}
.exam-analytics :deep(.analytics-pie ul) {
  list-style: none;
  margin: 0;
  padding: 0;
  flex: 1;
}
.exam-analytics :deep(.analytics-pie li) {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 15px 0;
  font-size: 12px;
  flex-wrap: wrap;
}
.exam-analytics :deep(.analytics-pie li i) {
  width: 8px;
  height: 8px;
  border-radius: 50%;
}
.exam-analytics :deep(.analytics-pie strong) {
  margin-left: auto;
}
.exam-analytics :deep(.analytics-pie small) {
  color: #8ea6bd;
}
@media (max-width: 1000px) {
  .analytics-grid {
    grid-template-columns: 1fr;
  }
  .analytics-top {
    grid-template-columns: 1fr;
  }
}

.analytics-intro {
  padding: 22px 26px;
  background:
    radial-gradient(ellipse at 80% 10%, #63518130, transparent 65%),
    linear-gradient(110deg, #1a3042, #142231);
  border: 1px solid #344659;
  border-radius: 18px;
  position: relative;
  overflow: hidden;
}
.analytics-eyebrow {
  font-size: 10px;
  letter-spacing: 2.5px;
  color: #b3a2dc;
  display: block;
  margin-bottom: 9px;
}
.analytics-intro h2 {
  font-size: 23px;
  letter-spacing: 1px;
}
.analytics-intro p {
  margin-bottom: 0;
}
.analytics-scope {
  padding: 0 4px;
  margin: 16px 0 22px;
}
.analytics-grid {
  grid-template-columns: repeat(12, minmax(0, 1fr));
  gap: 18px;
  align-items: stretch;
}
.chart-radar {
  grid-column: span 5;
  order: 2;
  background:
    radial-gradient(ellipse at center, #31665b25, transparent 70%), #142332;
}
.chart-dimensions {
  grid-column: span 7;
  order: 3;
}
.chart-completion {
  grid-column: span 5;
  order: 0;
}
.chart-distribution {
  grid-column: span 7;
  order: 1;
}
.chart-losses {
  grid-column: span 5;
  order: 4;
}
.chart-stages {
  grid-column: span 7;
  order: 5;
}
.analytics-wide {
  order: 6;
}
.analytics-card {
  border-radius: 18px;
  padding: 24px;
  box-shadow: 0 8px 24px #030b1414;
  border-color: #2b4053;
}
.analytics-card header {
  padding-bottom: 14px;
  border-bottom: 1px solid #88abc012;
  margin-bottom: 16px;
}
.chart-symbol {
  width: 34px;
  height: 34px;
  flex-shrink: 0;
  background: #8da6ee12;
  color: #9baded;
  border: 1px solid #9baded20;
}
.chart-radar .chart-symbol,
.chart-completion .chart-symbol {
  color: #78d5bf;
  background: #78d5bf12;
  border-color: #78d5bf20;
}
.chart-losses .chart-symbol,
.analytics-wide .chart-symbol {
  color: #e8b66e;
  background: #e8b66e12;
  border-color: #e8b66e20;
}
.analytics-bars {
  gap: 22px;
  padding: 14px 2px;
}
.dimension-bar {
  padding: 0;
  text-align: left;
}
.dimension-bar > div {
  height: 12px;
  background: #293d51;
  border-radius: 8px;
  overflow: hidden;
}
.analytics-bars span {
  font-size: 14px;
}
.analytics-bars strong {
  font-size: 17px;
  font-variant-numeric: tabular-nums;
}
.analytics-bars small {
  font-size: 12px;
  font-weight: 400;
}
.analytics-histogram {
  background: repeating-linear-gradient(
    to top,
    transparent 0,
    transparent 49px,
    #8faccc12 50px
  );
  border-bottom: 1px solid #3b5064;
  padding-bottom: 12px;
  margin-top: 20px;
  height: 230px;
}
.analytics-histogram i {
  max-width: 64px;
  background: linear-gradient(180deg, #9baaf2, #6479c6);
  box-shadow: 0 0 22px #8aa8ff16;
}
.analytics-rank {
  border: 1px solid #2b4053;
  border-radius: 12px;
  padding: 16px;
  display: flex;
  gap: 14px;
  align-items: center;
}
.analytics-top {
  gap: 12px 18px;
}
.analytics-top b {
  font-size: 16px;
  background: #9b8dd412;
  border-radius: 8px;
  padding: 9px;
}
.analytics-top strong {
  color: #e8bf87;
}
.analytics-top span {
  font-size: 14px;
}
.chart-stages .analytics-bars {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
}
.stage-bar {
  background: #8aa8ff05;
  border: 1px solid #8aa8ff16;
  border-radius: 12px;
  padding: 20px 16px;
}
.stage-bar span {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.stage-bar strong {
  font-size: 25px;
}
.stage-bar > div {
  height: 8px;
  margin-top: 16px;
}
@media (max-width: 1100px) {
  .analytics-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .chart-radar,
  .chart-dimensions,
  .chart-completion,
  .chart-distribution,
  .chart-losses,
  .chart-stages {
    grid-column: span 1;
  }
  .chart-stages .analytics-bars {
    grid-template-columns: 1fr;
  }
  .analytics-card {
    padding: 18px;
  }
}
@media (max-width: 800px) {
  .analytics-grid {
    grid-template-columns: 1fr;
  }
  .analytics-wide {
    grid-column: span 1;
  }
  .analytics-top {
    grid-template-columns: 1fr;
  }
  .analytics-intro {
    padding: 18px;
  }
  .analytics-intro h2 {
    font-size: 20px;
  }
}
</style>
