<script setup>
import { ref, computed, onMounted, onUnmounted } from "vue";
import { useRoute, onBeforeRouteLeave } from "vue-router";
import TeacherFrame from "../cases/TeacherFrame.vue";
import ExamStageTimeline from "./ExamStageTimeline.vue";
import ExamReceptionRecords from "./ExamReceptionRecords.vue";
import FullText from "./FullText.vue";
import ExamIcon from "../student/ExamIcon.vue";
import { apiRequest } from "../../shared/api/auth-api";
import "./exam-results.css";
const route = useRoute(),
  data = ref(null),
  active = ref(0),
  error = ref(""),
  loading = ref(false);
const receptionRecords = ref(null);
const manualMode = computed(() => Boolean(route.meta.manualScoring));
const drafts = ref({}),
  version = ref(0),
  saving = ref(false),
  success = ref(""),
  dirty = ref(false);
const itemKey = (stage, item) => `${stage.index}:${item.id}`;
const allItems = computed(() =>
  stages.value.flatMap((s) =>
    s.items.map((item) => ({ stage: s, item, key: itemKey(s, item) })),
  ),
);
const completedCount = computed(
  () =>
    allItems.value.filter(
      (r) =>
        drafts.value[r.key]?.score !== "" && drafts.value[r.key]?.score != null,
    ).length,
);
const manualTotal = computed(() =>
  allItems.value
    .reduce((n, r) => n + (Number(drafts.value[r.key]?.score) || 0), 0)
    .toFixed(2),
);
function closeWindow() {
  window.close();
}
function changed() {
  dirty.value = true;
  success.value = "";
}
async function submitManual() {
  if (saving.value) return;
  error.value = "";
  success.value = "";
  const invalid = allItems.value.find((r) => {
    const value = drafts.value[r.key]?.score;
    return (
      value === "" ||
      value == null ||
      !Number.isFinite(Number(value)) ||
      Number(value) < 0 ||
      Number(value) > Number(r.item.maxScore) ||
      !/^\d+(\.\d{1,2})?$/.test(String(value))
    );
  });
  if (invalid) {
    active.value = stages.value.indexOf(invalid.stage);
    error.value = `请填写“${invalid.item.name}”的有效得分（0 至 ${invalid.item.maxScore}，最多两位小数）。`;
    return;
  }
  if (!allItems.value.length) return;
  saving.value = true;
  try {
    const result = await apiRequest(`/exam-results/${route.params.id}/manual`, {
      body: {
        version: version.value,
        items: allItems.value.map((r) => ({
          stage: r.stage.index,
          id: r.item.id,
          score: drafts.value[r.key].score,
          remark: drafts.value[r.key].remark,
        })),
      },
    });
    version.value = result.version;
    dirty.value = false;
    success.value = "评分提交成功，教师评分已单独保存。";
  } catch (e) {
    error.value = e.message;
  } finally {
    saving.value = false;
  }
}
function beforeUnload(e) {
  if (dirty.value) {
    e.preventDefault();
    e.returnValue = "";
  }
}
onBeforeRouteLeave(
  () => !dirty.value || window.confirm("评分尚未提交，确定离开此页面？"),
);
onMounted(() => window.addEventListener("beforeunload", beforeUnload));
onUnmounted(() => window.removeEventListener("beforeunload", beforeUnload));
const stages = computed(() => data.value?.feedback?.stages || []),
  stage = computed(() => stages.value[active.value]);
const total = computed(() =>
  stages.value.length && stages.value.every((s) => s.status === "SUCCEEDED")
    ? stages.value
        .flatMap((s) => s.items)
        .reduce((n, i) => n + Number(i.score || 0), 0)
        .toFixed(2)
    : "评分中",
);
async function load() {
  loading.value = true;
  error.value = "";
  try {
    data.value = await apiRequest(
      `/exam-results/${route.params.id}${manualMode.value ? "/manual" : ""}`,
    );
    if (manualMode.value) {
      const existing = new Map(
        (data.value.manual?.items || []).map((i) => [`${i.stage}:${i.id}`, i]),
      );
      drafts.value = Object.fromEntries(
        allItems.value.map((r) => [
          r.key,
          {
            score: existing.get(r.key)?.score ?? "",
            remark: existing.get(r.key)?.remark || "",
          },
        ]),
      );
      version.value = data.value.manual?.version || 0;
      dirty.value = false;
    }
  } catch (e) {
    error.value = e.message;
  } finally {
    loading.value = false;
  }
}
async function focusEvidence(id) {
  await receptionRecords.value?.reveal(id);
  const target = document.getElementById("answer-" + id);
  if (!target) return;
  let parent = target.parentElement;
  while (parent) {
    if (parent.tagName === "DETAILS") parent.open = true;
    parent = parent.parentElement;
  }
  target.scrollIntoView({ behavior: "smooth", block: "center" });
  target.focus({ preventScroll: true });
}
onMounted(load);
</script>
<template>
  <component
    :is="manualMode ? 'div' : TeacherFrame"
    class="results-shell"
    :class="{ 'scoring-window': manualMode }"
    ><section
      class="results-page result-detail"
      :class="{ 'manual-mode': manualMode }"
    >
      <header class="results-heading">
        <div>
          <router-link
            class="back-results"
            :to="{
              path: '/teacher/results',
              query: { examId: route.query.examId },
            }"
            >← 返回成绩统计</router-link
          >
          <h1>{{ manualMode ? "自主评分" : "答卷与评分详情" }}</h1>
        </div>
        <button v-if="!manualMode" :disabled="loading" @click="load">
          <ExamIcon name="reset" />刷新评分
        </button>
        <button v-else @click="closeWindow">关闭窗口</button>
      </header>
      <p v-if="error" role="alert" class="results-error">{{ error }}</p>
      <p v-if="success" role="status" class="manual-success">{{ success }}</p>
      <div v-if="loading && !data" class="results-panel results-empty">
        正在读取答卷…
      </div>
      <template v-if="data"
        ><div class="results-panel student-result">
          <div class="student-result-avatar">
            {{ data.student.studentName?.slice(0, 1) }}
          </div>
          <div>
            <h2>
              {{ data.student.studentName
              }}<small>{{ data.student.studyId || "未填写学号" }}</small>
            </h2>
            <p>{{ data.student.groupName }} · {{ data.student.name }}</p>
            <span
              >{{ data.student.caseName }} · 提交于
              {{ data.student.submittedAt }} · 用时
              {{ Math.floor(data.student.usedSeconds / 60) }}分{{
                data.student.usedSeconds % 60
              }}秒</span
            >
          </div>
          <div v-if="manualMode" class="result-total">
            <span>教师评分合计</span><strong>{{ manualTotal }}</strong>
          </div>
          <div class="result-total">
            <span>AI总得分</span><strong>{{ total }}</strong>
          </div>
        </div>
        <nav class="result-stages" aria-label="答卷阶段">
          <button
            v-for="(s, i) in stages"
            :key="s.index"
            :class="{ active: active === i }"
            @click="active = i"
          >
            <span>{{ i + 1 }}</span
            >{{ s.name
            }}<small>{{
              s.status === "SUCCEEDED"
                ? s.items
                    .reduce((n, r) => n + Number(r.score || 0), 0)
                    .toFixed(2) + " 分"
                : s.status === "FAILED"
                  ? "评分异常"
                  : "评分中"
            }}</small>
          </button>
        </nav>
        <ExamStageTimeline
          v-if="stage"
          :key="'timeline-' + stage.index"
          :answers="stage.answers"
          :stage-name="stage.name"
        />
        <div v-if="stage" class="detail-columns">
          <section class="results-panel process-panel">
            <div class="results-section-title">
              <h2>
                <ExamIcon name="clipboard" />{{
                  manualMode ? "考试过程" : "答题记录"
                }}
              </h2>
              <span class="results-count">{{ stage.answers.length }} 条</span>
            </div>
            <ExamReceptionRecords
              ref="receptionRecords"
              :key="stage.index"
              :answers="stage.answers"
              :stage-index="stage.index"
              :stage-name="stage.name"
            />
          </section>
          <section class="results-panel grading-panel">
            <div class="results-section-title">
              <h2>
                <ExamIcon name="list" />{{
                  manualMode ? "教师评分与 AI 评价" : "评分明细"
                }}
              </h2>
              <span class="results-count"
                >{{ stage.items.length }} 个评分项</span
              >
            </div>
            <p v-if="stage.status !== 'SUCCEEDED'" class="scoring-notice">
              {{
                stage.status === "FAILED"
                  ? "AI 评分异常，可参考考试记录进行教师评分。"
                  : "AI 评分尚未完成。"
              }}
            </p>
            <div class="grading-table-wrap">
              <table class="grading-table">
                <colgroup>
                  <col style="width: 20%" />
                  <col style="width: 13%" />
                  <col style="width: 12%" />
                  <col style="width: 15%" />
                  <col v-if="manualMode" style="width: 15%" />
                  <col v-if="manualMode" style="width: 25%" />
                </colgroup>
                <thead>
                  <tr>
                    <th>评分项 / 维度</th>
                    <th>评分标准</th>
                    <th>AI 得分</th>
                    <th>AI 评分依据</th>
                    <th v-if="manualMode">教师得分</th>
                    <th v-if="manualMode">教师评语</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-if="!stage.items.length">
                    <td :colspan="manualMode ? 6 : 4" class="detail-empty">
                      本阶段未配置评分项。
                    </td>
                  </tr>
                  <tr v-for="(item, i) in stage.items" :key="item.id">
                    <td>
                      <small class="dimension-label">{{ item.dimension }}</small
                      ><FullText :text="`${i + 1}. ${item.name}`" /><small
                        class="dimension-label"
                        >满分 {{ item.maxScore }}</small
                      >
                    </td>
                    <td>
                      <FullText
                        :text="
                          [
                            item.detail,
                            item.full ? '满分：' + item.full : '',
                            item.partial ? '部分得分：' + item.partial : '',
                            item.zero ? '零分：' + item.zero : '',
                          ]
                            .filter(Boolean)
                            .join('\n') || '未配置评分说明'
                        "
                      />
                    </td>
                    <td>
                      <strong
                        class="ai-score"
                        :class="{
                          low: item.score != null && Number(item.score) === 0,
                        }"
                        >{{
                          item.score == null
                            ? "待评"
                            : `${Number(item.score)}/${Number(item.maxScore)}`
                        }}</strong
                      >
                    </td>
                    <td>
                      <FullText :text="item.reason || '等待 AI 评价'" />
                      <div
                        v-if="item.evidenceIds?.length"
                        class="evidence-links"
                      >
                        <button
                          v-for="id in item.evidenceIds"
                          :key="id"
                          @click="focusEvidence(id)"
                        >
                          {{ id }}
                        </button>
                      </div>
                    </td>
                    <td v-if="manualMode">
                      <input
                        v-if="drafts[itemKey(stage, item)]"
                        v-model="drafts[itemKey(stage, item)].score"
                        :aria-label="'教师得分：' + item.name"
                        type="number"
                        min="0"
                        :max="item.maxScore"
                        step="0.01"
                        placeholder="得分"
                        :disabled="saving"
                        @input="changed"
                      />
                    </td>
                    <td v-if="manualMode">
                      <textarea
                        v-if="drafts[itemKey(stage, item)]"
                        v-model="drafts[itemKey(stage, item)].remark"
                        :aria-label="'评语：' + item.name"
                        :title="drafts[itemKey(stage, item)].remark"
                        rows="2"
                        maxlength="2000"
                        placeholder="选填评语"
                        :disabled="saving"
                        @input="changed"
                      />
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>
          </section>
        </div>
        <div v-else class="results-panel results-empty">
          暂无已保存的阶段记录。
        </div>
        <footer v-if="manualMode" class="manual-submit-bar">
          <div>
            <strong
              >已评分 {{ completedCount }} / {{ allItems.length }} 项</strong
            ><span>{{
              version
                ? "已提交评分，可修改后再次提交"
                : "请完成全部阶段的评分项后提交"
            }}</span>
          </div>
          <div>
            <span
              >教师评分合计 <b>{{ manualTotal }}</b></span
            ><button
              class="results-primary"
              :disabled="saving || loading || !allItems.length"
              @click="submitManual"
            >
              {{ saving ? "正在提交…" : "提交评分" }}
            </button>
          </div>
        </footer>
      </template>
    </section></component
  >
</template>
<style scoped>
.back-results {
  display: block;
  color: #c0b4e4;
  text-decoration: none;
  margin-bottom: 16px;
}
.student-result {
  display: flex;
  align-items: center;
  gap: 18px;
  padding: 24px;
}
.student-result-avatar {
  display: grid;
  place-items: center;
  width: 56px;
  height: 56px;
  border-radius: 16px;
  background: #7456c02a;
  color: #c1a2ff;
  font-size: 24px;
}
.student-result h2 small {
  font-size: 13px;
  color: #8b99ad;
  margin-left: 15px;
  font-weight: 400;
}
.student-result p {
  margin: 8px 0;
  color: #9aadc4;
}
.student-result span {
  font-size: 12px;
  color: #8a98ab;
}
.result-total {
  margin-left: auto;
  text-align: right;
  display: flex;
  flex-direction: column;
  gap: 6px;
  flex-shrink: 0;
}
.result-total strong {
  font-size: 30px;
  color: #bea7e9;
}
.result-stages {
  display: flex;
  gap: 12px;
  margin: 20px 0;
}
.result-stages button {
  flex: 1;
  gap: 10px;
  border-radius: 12px;
}
.result-stages button > span {
  background: #33415a;
  border-radius: 50%;
  width: 26px;
  height: 26px;
  display: grid;
  place-items: center;
}
.result-stages button small {
  font-size: 12px;
  opacity: 0.75;
}
.result-stages button.active {
  background: #7860b0;
  color: #fff;
  border-color: #bea7e9;
}
.result-stages button.active > span {
  background: #ffffff24;
}
.detail-columns {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 20px;
  align-items: start;
}
.detail-columns h2 {
  display: flex;
  align-items: center;
  gap: 8px;
}
.answer-list,
.score-list {
  padding: 4px 20px 20px;
  max-height: calc(100vh - 240px);
  overflow: auto;
}
.answer-list article,
.score-list article {
  padding: 16px 0;
  border-bottom: 1px solid #2c3f53;
  scroll-margin-top: 20px;
}
.answer-list article:focus {
  outline: 2px solid #bfa9dc;
  background: #3c2d56;
}
.answer-list article header {
  display: flex;
  gap: 10px;
  align-items: center;
}
.answer-list header span {
  background: #332b4e;
  color: #c3a9e9;
  border-radius: 5px;
  font-size: 11px;
  padding: 2px 6px;
}
.detail-columns h3 {
  color: #dce5f4;
  font-size: 14px;
}
.detail-columns article p {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  line-height: 1.8;
  font-size: 13px;
  color: #9eafc5;
  margin: 10px 0 0;
}
.score-list header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 14px;
}
.score-list header small {
  font-size: 11px;
  color: #91a0b3;
}
.score-list header strong {
  color: #86cfb6;
  font-size: 20px;
  white-space: nowrap;
}
.score-list header strong.low {
  color: #dfa1b5;
}
.score-list details {
  margin-top: 12px;
  font-size: 12px;
  color: #8a77ac;
}
.evidence-links {
  display: flex;
  gap: 6px;
  align-items: center;
  margin-top: 10px;
  font-size: 11px;
  color: #99a5b4;
}
.evidence-links button {
  font-size: 11px;
  padding: 2px 6px;
  border-radius: 5px;
}
.scoring-notice {
  padding: 12px;
  background: #a67a3024;
  color: #d9b36f;
  border-radius: 8px;
  font-size: 13px;
}
.detail-empty {
  color: #95a3b5;
  text-align: center;
  padding: 50px 10px;
}
@media (max-width: 1000px) {
  .detail-columns {
    grid-template-columns: 1fr;
  }
  .result-stages {
    flex-wrap: wrap;
  }
  .result-stages button {
    flex-basis: 40%;
  }
  .student-result {
    flex-wrap: wrap;
  }
  .answer-list,
  .score-list {
    max-height: none;
  }
}
.results-shell .result-stages button.active {
  background: linear-gradient(115deg, #8060c4, #62469c);
  color: #fff;
  border-color: #9676c9;
}
.results-shell .result-stages button.active small {
  color: #e6daf9;
  opacity: 1;
}
.results-shell .detail-columns h2:before {
  display: none;
}

.manual-mode {
  padding-bottom: 26px;
}
.manual-inputs {
  display: grid;
  grid-template-columns: 150px 1fr;
  gap: 16px;
  margin-top: 16px;
  padding: 16px;
  background: #8c6aca0d;
  border: 1px solid #8c6aca35;
  border-radius: 12px;
}
.manual-inputs label {
  display: flex;
  flex-direction: column;
  gap: 8px;
  font-size: 13px;
  color: #d1c2ee;
}
.manual-inputs label span {
  font-size: 11px;
  color: #90a3bb;
}
.manual-inputs textarea {
  resize: vertical;
  min-height: 72px;
  width: 100%;
  box-sizing: border-box;
  background: #142234;
  color: #e4eaf5;
  border: 1px solid #3c4f65;
  border-radius: 8px;
  padding: 10px;
  font: inherit;
}
.manual-inputs input {
  width: 100%;
  box-sizing: border-box;
}
.manual-submit-bar {
  position: sticky;
  bottom: 12px;
  z-index: 5;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-top: 24px;
  padding: 18px 22px;
  border: 1px solid #8066ab70;
  border-radius: 14px;
  background: #192a3bf5;
  box-shadow: 0 -6px 28px #0003;
  backdrop-filter: blur(10px);
}
.manual-submit-bar > div {
  display: flex;
  align-items: center;
  gap: 16px;
}
.manual-submit-bar > div:first-child {
  align-items: flex-start;
  flex-direction: column;
  gap: 5px;
}
.manual-submit-bar span {
  font-size: 12px;
  color: #a1b0c5;
}
.manual-submit-bar b {
  font-size: 24px;
  color: #c7aff3;
  margin-left: 8px;
}
.manual-success {
  background: #5fbda31a;
  border: 1px solid #5fbda350;
  color: #8fd9bd;
  padding: 14px 20px;
  border-radius: 10px;
}
.ai-caption {
  color: #c3a9e9;
}
.manual-mode .result-total {
  margin-left: 22px;
}
.manual-mode .result-total:first-of-type {
  margin-left: auto;
}
@media (max-width: 800px) {
  .manual-inputs {
    grid-template-columns: 1fr;
  }
  .manual-submit-bar {
    flex-wrap: wrap;
  }
  .manual-submit-bar > div {
    flex-wrap: wrap;
  }
}

.scoring-window {
  background: #0c1723;
  min-height: 100vh;
  padding: 28px;
  box-sizing: border-box;
}
.scoring-window .result-detail {
  max-width: 1900px;
  margin: auto;
}
.scoring-window .detail-columns {
  grid-template-columns: minmax(0, 1.25fr) minmax(500px, 0.95fr);
  gap: 18px;
}
.grading-table-wrap {
  overflow: auto;
  max-height: calc(100vh - 360px);
  min-height: 230px;
}
.grading-table {
  width: 100%;
  min-width: 500px;
  table-layout: fixed;
  border-collapse: collapse;
}
.results-shell .results-page .grading-table th,
.results-shell .results-page .grading-table td {
  position: static;
  right: auto;
  min-width: 0;
  width: auto;
  max-width: none;
  box-shadow: none;
  padding: 14px 12px;
  white-space: normal;
  vertical-align: top;
  border-bottom: 1px solid #304258;
  background: transparent;
  font-size: 13px;
}
.results-shell .results-page .grading-table th {
  position: sticky;
  top: 0;
  z-index: 2;
  background: #203247;
  font-weight: 500;
  color: #9cafc7;
}
.grading-table tbody tr:hover {
  background: #ac8ce608;
}
.dimension-label {
  display: block;
  color: #93a4bb;
  font-size: 11px;
  margin: 4px 0 8px;
}
.ai-score {
  color: #82d4b8;
  font-size: 18px;
}
.ai-score.low {
  color: #e2a0b2;
}
.results-shell .results-page .grading-table input {
  box-sizing: border-box;
  min-width: 0;
  width: 100%;
  padding: 9px 6px;
}
.grading-table textarea {
  box-sizing: border-box;
  width: 100%;
  resize: vertical;
  min-height: 64px;
  background: #142234;
  color: #e4eaf5;
  border: 1px solid #3c4f65;
  border-radius: 8px;
  padding: 9px;
  font: inherit;
}
.grading-table .evidence-links {
  flex-wrap: wrap;
}
.scoring-window .manual-submit-bar {
  position: static;
}
.scoring-window .results-heading h1 {
  margin: 12px 0;
  font-size: 28px;
}
.scoring-window .student-result {
  padding: 18px 22px;
}
@media (max-width: 1150px) {
  .scoring-window .detail-columns {
    grid-template-columns: 1fr;
  }
  .grading-table-wrap {
    max-height: none;
  }
  .scoring-window {
    padding: 18px;
  }
}

.scoring-window .process-panel {
  order: 1;
  min-width: 0;
}
.scoring-window .grading-panel {
  order: 2;
  min-width: 0;
}
.scoring-window .grading-table th,
.scoring-window .grading-table td {
  padding: 12px 8px !important;
  font-size: 12px !important;
}
.scoring-window .grading-table .ai-score {
  font-size: 15px;
  white-space: nowrap;
}
.scoring-window .grading-table th:nth-child(2),
.scoring-window .grading-table th:nth-child(4) {
  font-size: 11px !important;
}
.scoring-window .grading-table td:nth-child(2),
.scoring-window .grading-table td:nth-child(4) {
  font-size: 11px !important;
  color: #a5b4c9;
}
.scoring-window .grading-table textarea {
  font-size: 12px;
}
.scoring-window .grading-table input {
  font-size: 13px;
}
.scoring-window .detail-columns > .results-panel {
  overflow: hidden;
}
@media (max-width: 1150px) {
  .scoring-window .process-panel {
    order: 0;
  }
  .scoring-window .grading-panel {
    order: 1;
  }
}
</style>
