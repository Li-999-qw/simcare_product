<script setup>
import { computed, onMounted, ref } from "vue";
import { apiRequest } from "../../shared/api/auth-api";
import { averageDimensions } from "./student-result-summary";
import ExamIcon from "./ExamIcon.vue";
const data = ref({ exams: [], dimensions: [] }),
  loading = ref(true),
  error = ref(""),
  selectedCase = ref("");
const colors = ["#438f80", "#568ed1", "#e8ac56", "#ab8ecb"];
const labels = {
  AVAILABLE: "未开始",
  IN_PROGRESS: "进行中",
  COMPLETED: "已完成",
  EXPIRED: "已截止",
};
async function load() {
  loading.value = true;
  error.value = "";
  try {
    data.value = await apiRequest("/student/exams/results");
  } catch (e) {
    error.value = e.message;
  } finally {
    loading.value = false;
  }
}
onMounted(load);
const cases = computed(() => [
  ...new Map(
    (data.value.exams || []).map((e) => [
      String(e.caseId),
      { id: String(e.caseId), name: e.caseName },
    ]),
  ).values(),
]);
const exams = computed(() =>
  (data.value.exams || []).filter(
    (e) => !selectedCase.value || String(e.caseId) === selectedCase.value,
  ),
);
const graded = computed(() =>
  exams.value.filter((e) => e.aiScoreStatus === "SUCCEEDED"),
);
const average = computed(() =>
  graded.value.length
    ? graded.value.reduce((n, e) => n + Number(e.aiScore), 0) /
      graded.value.length
    : null,
);
const highest = computed(() =>
  graded.value.length
    ? Math.max(...graded.value.map((e) => Number(e.aiScore)))
    : null,
);
const cards = computed(() => [
  {
    label: "已完成考试",
    value: exams.value.filter((e) => e.status === "COMPLETED").length,
    unit: "场",
    icon: "check",
  },
  { label: "平均得分", value: format(average.value), unit: "分", icon: "list" },
  {
    label: "最高得分",
    value: format(highest.value),
    unit: "分",
    icon: "clipboard",
  },
  {
    label: "等待 AI 评分",
    value: exams.value.filter((e) => e.aiScoreStatus === "PENDING").length,
    unit: "场",
    icon: "clock",
  },
]);
function format(n) {
  return n == null ? "—" : Number(n).toFixed(1).replace(/\.0$/, "");
}
const completion = computed(() =>
  ["COMPLETED", "IN_PROGRESS", "AVAILABLE", "EXPIRED"].map((key, i) => ({
    label: labels[key],
    value: exams.value.filter((e) => e.status === key).length,
    color: colors[i],
  })),
);
const pie = computed(() => {
  let start = 0;
  return exams.value.length
    ? "conic-gradient(" +
        completion.value
          .map((e) => {
            const end = start + (e.value / exams.value.length) * 100;
            const part = `${e.color} ${start}% ${end}%`;
            start = end;
            return part;
          })
          .join(",") +
        ")"
    : "#e7efec";
});
const recent = computed(() =>
  [...graded.value]
    .sort((a, b) => (a.submittedAt || "").localeCompare(b.submittedAt || ""))
    .slice(-8),
);
const ceiling = 100;
function point(e, i) {
  return [
    50 +
      (recent.value.length === 1 ? 270 : (i * 540) / (recent.value.length - 1)),
    190 - (Number(e.aiScore) / ceiling) * 155,
  ];
}
const trend = computed(() =>
  recent.value.map((e, i) => point(e, i).join(",")).join(" "),
);
const dimensions = computed(() =>
  averageDimensions(
    data.value.dimensions || [],
    new Set(graded.value.map((e) => String(e.id))),
  ),
);
function radial(i, ratio = 1) {
  const angle =
    (i / Math.max(3, dimensions.value.length)) * Math.PI * 2 - Math.PI / 2;
  return [
    180 + 110 * ratio * Math.cos(angle),
    145 + 110 * ratio * Math.sin(angle),
  ];
}
function ring(r) {
  return Array.from({ length: Math.max(3, dimensions.value.length) }, (_, i) =>
    radial(i, r).join(","),
  ).join(" ");
}
const radar = computed(() =>
  dimensions.value
    .map((d, i) =>
      radial(i, d.max ? Math.min(1, d.score / d.max) : 0).join(","),
    )
    .join(" "),
);
</script>
<template>
  <section class="student-results">
    <header class="result-hero">
      <div>
        <RouterLink class="eyebrow" to="/student">← 返回学生工作台</RouterLink>
        <h1>成绩统计</h1>
        <p>回顾每一次考试，了解自己的临床思维能力。</p>
      </div>
      <button :disabled="loading" @click="load">
        <ExamIcon name="reset" />刷新数据
      </button>
    </header>
    <div class="case-filter">
      <label for="results-case">案例筛选</label
      ><select id="results-case" v-model="selectedCase" :disabled="loading">
        <option value="">全部案例</option>
        <option v-for="c in cases" :key="c.id" :value="c.id">
          {{ c.name }}
        </option></select
      ><span>各项统计随案例同步更新</span>
    </div>
    <p v-if="error" role="alert" class="error">
      {{ error }} <button @click="load">重试</button>
    </p>
    <div v-if="loading" role="status" class="loading">
      正在整理你的考试成绩…
    </div>
    <template v-else>
      <div class="score-overview">
        <article
          v-for="(card, i) in cards"
          :key="card.label"
          :style="{ '--tone': colors[i] }"
        >
          <span class="card-icon"><ExamIcon :name="card.icon" /></span>
          <div>
            <p>{{ card.label }}</p>
            <strong>{{ card.value }}</strong
            ><small>{{ card.unit }}</small>
          </div>
        </article>
      </div>
      <div class="chart-grid">
        <article class="chart-panel trend-panel">
          <header>
            <div>
              <h2>考试得分趋势</h2>
              <small>最近 {{ recent.length }} 场已评分考试 · 原始得分</small>
            </div>
            <span class="tag">AI 评分</span>
          </header>
          <svg
            v-if="recent.length"
            viewBox="0 0 640 235"
            role="img"
            aria-label="最近考试得分趋势"
          >
            <g v-for="n in [0, 1, 2, 3, 4]" :key="n">
              <line
                x1="50"
                x2="600"
                :y1="190 - (n * 155) / 4"
                :y2="190 - (n * 155) / 4"
                stroke="#e2ece8"
                stroke-dasharray="4 4"
              />
              <text x="38" :y="194 - (n * 155) / 4" text-anchor="end">
                {{ n * 25 }}
              </text>
            </g>
            <polyline
              :points="trend"
              fill="none"
              stroke="#438f80"
              stroke-width="3"
            />
            <g v-for="(e, i) in recent" :key="e.id">
              <circle
                :cx="point(e, i)[0]"
                :cy="point(e, i)[1]"
                r="5"
                fill="#438f80"
                tabindex="0"
              >
                <title>
                  {{ e.name }}：{{ format(e.aiScore) }} /
                  {{ format(e.aiMaxScore) }} 分
                </title>
              </circle>
              <text
                :x="point(e, i)[0]"
                :y="point(e, i)[1] - 12"
                text-anchor="middle"
              >
                {{ format(e.aiScore) }}
              </text>
              <text :x="point(e, i)[0]" y="218" text-anchor="middle">
                {{ e.submittedAt?.slice(5, 10) || "—" }}
              </text>
            </g>
          </svg>
          <div v-else class="chart-empty">
            完成考试并获得评分后，这里将展示成绩趋势
          </div>
        </article>
        <article class="chart-panel">
          <header>
            <div>
              <h2>考试完成情况</h2>
              <small>当前案例筛选范围内的考试</small>
            </div>
          </header>
          <div class="completion-content">
            <div
              class="donut"
              :style="{ background: pie }"
              role="img"
              :aria-label="
                completion.map((e) => e.label + e.value + '场').join('，')
              "
            >
              <div>
                <strong>{{ exams.length }}</strong
                ><span>考试总数</span>
              </div>
            </div>
            <ul class="legend">
              <li v-for="e in completion" :key="e.label">
                <i :style="{ background: e.color }" /><span>{{ e.label }}</span
                ><b>{{ e.value }}</b>
              </li>
            </ul>
          </div>
        </article>
        <article class="chart-panel dimension-panel">
          <header>
            <div>
              <h2>评分维度分析 · 平均分</h2>
              <small
                >按考试计算维度平均分，跨阶段同维度先合计；未评分考试不计入</small
              >
            </div>
          </header>
          <div v-if="dimensions.length" class="dimension-content">
            <svg
              viewBox="0 0 360 300"
              role="img"
              aria-label="各评分维度得分率雷达图"
            >
              <polygon
                v-for="r in [0.25, 0.5, 0.75, 1]"
                :key="r"
                :points="ring(r)"
                fill="none"
                stroke="#d8e7e1"
              />
              <line
                v-for="(d, i) in dimensions"
                :key="d.name"
                x1="180"
                y1="145"
                :x2="radial(i)[0]"
                :y2="radial(i)[1]"
                stroke="#d8e7e1"
              />
              <polygon
                :points="radar"
                fill="#438f8033"
                stroke="#438f80"
                stroke-width="2"
              />
              <g v-for="(d, i) in dimensions" :key="d.name">
                <circle
                  :cx="radial(i, d.max ? d.score / d.max : 0)[0]"
                  :cy="radial(i, d.max ? d.score / d.max : 0)[1]"
                  r="4"
                  fill="#438f80"
                >
                  <title>
                    {{ d.name }}：{{ format(d.score) }} / {{ format(d.max) }}
                  </title>
                </circle>
                <text
                  :x="radial(i, 1.2)[0]"
                  :y="radial(i, 1.2)[1]"
                  text-anchor="middle"
                >
                  {{ d.name }}
                </text>
              </g>
            </svg>
            <div class="dimension-list">
              <div v-for="(d, i) in dimensions" :key="d.name">
                <div>
                  <span
                    ><i :style="{ background: colors[i % 4] }" />{{
                      d.name
                    }}</span
                  ><b
                    >{{ format(d.score) }}
                    <small>/ {{ format(d.max) }}</small></b
                  >
                </div>
                <div class="bar">
                  <span
                    :style="{
                      width: (d.max ? (d.score / d.max) * 100 : 0) + '%',
                      background: colors[i % 4],
                    }"
                  />
                </div>
              </div>
            </div>
          </div>
          <div v-else class="chart-empty">暂无已完成的维度评分</div>
        </article>
      </div>
    </template>
  </section>
</template>
<style scoped>
.case-filter {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 14px;
  margin-bottom: 22px;
  padding: 16px 20px;
  background: #fff;
  border: 1px solid #dfebe6;
  border-radius: 12px;
  font-size: 14px;
}
.case-filter select {
  min-width: 220px;
  max-width: 100%;
}
.case-filter span {
  color: #91a09e;
  font-size: 12px;
}
.student-results {
  padding: 28px 4vw 48px;
  background: linear-gradient(135deg, #eef7f3, #f5f8fc);
  color: #263e45;
  min-height: 75vh;
}
.result-hero {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 0 0 26px;
}
.eyebrow {
  color: #478f80;
  font-size: 13px;
  letter-spacing: 2px;
}
.result-hero h1 {
  font-size: 30px;
  margin: 6px 0 10px;
}
.result-hero p {
  color: #7b8d92;
  margin: 0;
  font-size: 14px;
}
.student-results button,
.student-results select,
.student-results input {
  font: inherit;
  font-size: 13px;
  box-sizing: border-box;
  border: 1px solid #d9e6e1;
  border-radius: 9px;
  padding: 9px 13px;
  background: white;
  color: #40675f;
}
.student-results button {
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  gap: 7px;
}
.student-results button:disabled {
  opacity: 0.45;
  cursor: default;
}
.student-results button:hover:not(:disabled) {
  border-color: #438f80;
  background: #edf7f3;
}
.student-results button svg {
  width: 16px;
  height: 16px;
}
.score-overview {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 18px;
  margin-bottom: 22px;
}
.score-overview article {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 23px;
  background: white;
  border: 1px solid #e0eae6;
  border-radius: 16px;
  box-shadow: 0 6px 24px #36695806;
}
.card-icon {
  width: 52px;
  height: 52px;
  display: grid;
  place-items: center;
  border-radius: 15px;
  background: color-mix(in srgb, var(--tone) 12%, white);
  color: var(--tone);
}
.card-icon svg {
  width: 28px;
  height: 28px;
}
.score-overview p {
  font-size: 13px;
  margin: 0 0 5px;
  color: #7d8d94;
}
.score-overview strong {
  font-size: 29px;
  color: var(--tone);
}
.score-overview small {
  margin-left: 8px;
  color: #94a1a3;
}
.chart-grid {
  display: grid;
  grid-template-columns: 1.4fr 1fr;
  gap: 20px;
}
.chart-panel,
.records-panel {
  background: #fff;
  border: 1px solid #dfebe6;
  border-radius: 16px;
  padding: 22px;
  box-shadow: 0 6px 26px #305b4b05;
  min-width: 0;
}
.chart-panel header,
.records-panel > header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}
.student-results h2 {
  font-size: 17px;
  margin: 0 0 6px;
}
.chart-panel small,
.records-panel header small {
  font-size: 12px;
  color: #91a09e;
}
.tag {
  font-size: 12px;
  background: #ecf6f2;
  color: #528b7d;
  padding: 6px 10px;
  border-radius: 20px;
  white-space: nowrap;
}
.trend-panel svg {
  display: block;
  width: 100%;
  height: 235px;
  margin-top: 12px;
}
.chart-panel svg text {
  font-size: 11px;
  fill: #78938b;
}
.completion-content {
  display: flex;
  align-items: center;
  justify-content: space-around;
  gap: 20px;
  min-height: 247px;
}
.donut {
  width: 160px;
  height: 160px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  flex-shrink: 0;
}
.donut > div {
  width: 120px;
  height: 120px;
  border-radius: 50%;
  background: white;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
}
.donut strong {
  font-size: 30px;
}
.donut span {
  font-size: 12px;
  color: #91a09e;
}
.legend {
  list-style: none;
  padding: 0;
  margin: 0;
  min-width: 120px;
}
.legend li {
  display: flex;
  align-items: center;
  gap: 9px;
  font-size: 13px;
  margin: 17px 0;
}
.legend i,
.dimension-list i {
  display: inline-block;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  margin-right: 6px;
}
.legend b {
  margin-left: auto;
}
.dimension-panel {
  grid-column: 1/-1;
}
.dimension-panel select {
  max-width: 280px;
}
.dimension-content {
  display: grid;
  grid-template-columns: 1fr 1.6fr;
  align-items: center;
  gap: 36px;
}
.dimension-content svg {
  width: 100%;
  height: 300px;
}
.dimension-list {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 24px;
}
.dimension-list > div > div:first-child {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  font-size: 13px;
  margin-bottom: 10px;
}
.bar {
  height: 8px;
  background: #eef3f1;
  border-radius: 6px;
  overflow: hidden;
}
.bar span {
  display: block;
  height: 100%;
  border-radius: 6px;
}
.records-panel {
  margin-top: 22px;
}
.filters {
  display: flex;
  gap: 12px;
  margin: 22px 0;
}
.filters label {
  display: flex;
  align-items: center;
  border: 1px solid #d9e6e1;
  border-radius: 9px;
  padding-left: 12px;
  background: white;
}
.filters label svg {
  width: 18px;
  color: #97aaa4;
}
.filters input {
  border: 0;
  width: 260px;
}
.table-scroll {
  overflow: auto;
  height: 620px;
}
table {
  width: 100%;
  min-width: 820px;
  border-collapse: collapse;
  font-size: 13px;
  text-align: left;
}
th {
  background: #f1f7f4;
  color: #6d8981;
  padding: 14px;
  font-weight: 500;
}
td {
  padding: 15px 14px;
  border-bottom: 1px solid #edf2ef;
  max-width: 240px;
  overflow-wrap: anywhere;
}
td > small {
  display: block;
  color: #97a6a3;
  margin-top: 5px;
}
td .earned {
  color: #438f80;
  font-size: 18px;
}
.earned small {
  font-size: 12px;
  color: #91a09e;
}
.status {
  display: inline-block;
  border-radius: 16px;
  padding: 5px 10px;
  background: #eef2f4;
  color: #85929c;
  white-space: nowrap;
}
.status.COMPLETED {
  background: #e8f5ef;
  color: #438f80;
}
.status.IN_PROGRESS {
  background: #fff4e4;
  color: #be934b;
}
.status.AVAILABLE {
  background: #edf4ff;
  color: #568ed1;
}
td a {
  color: #438f80;
}
.records-panel footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-top: 18px;
  color: #91a09e;
  font-size: 12px;
}
.records-panel footer > div {
  display: flex;
  align-items: center;
  gap: 16px;
}
.chart-empty {
  min-height: 230px;
  display: grid;
  place-items: center;
  text-align: center;
  color: #9caea6;
  font-size: 14px;
}
.empty-row {
  text-align: center;
  height: 240px;
  color: #96a7a0;
}
.error {
  background: #fff0ed;
  padding: 14px;
  border-radius: 10px;
  color: #b45449;
}
.loading {
  text-align: center;
  padding: 100px;
  color: #7c9990;
}
@media (max-width: 1000px) {
  .score-overview {
    grid-template-columns: repeat(2, 1fr);
  }
  .chart-grid {
    grid-template-columns: 1fr;
  }
  .dimension-content {
    grid-template-columns: 1fr;
  }
  .dimension-list {
    padding-bottom: 15px;
  }
}
@media (max-width: 600px) {
  .student-results {
    padding: 20px 16px;
  }
  .result-hero p {
    max-width: 240px;
  }
  .score-overview {
    gap: 10px;
  }
  .score-overview article {
    padding: 15px;
    gap: 10px;
  }
  .card-icon {
    width: 38px;
    height: 38px;
  }
  .score-overview strong {
    font-size: 24px;
  }
  .chart-panel,
  .records-panel {
    padding: 16px;
  }
  .chart-panel header {
    flex-wrap: wrap;
  }
  .dimension-list {
    grid-template-columns: 1fr;
  }
  .filters {
    flex-wrap: wrap;
  }
  .filters label {
    width: 100%;
  }
  .filters input {
    width: 100%;
  }
  .completion-content {
    gap: 12px;
  }
  .result-hero h1 {
    font-size: 26px;
  }
}
</style>
