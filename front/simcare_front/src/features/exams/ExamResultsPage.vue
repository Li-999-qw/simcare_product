<script setup>
import { ref, computed, onMounted, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { openExamWindow } from "./exam-records";
import ExamAnalytics from "./ExamAnalytics.vue";
const activeTab = ref(useRoute().query.tab === "analytics" ? "analytics" : "students");
import TeacherFrame from "../cases/TeacherFrame.vue";
import ExamIcon from "../student/ExamIcon.vue";
import { apiRequest } from "../../shared/api/auth-api";
import "./exam-results.css";
const route = useRoute(),
  router = useRouter(),
  exams = ref([]),
  examId = ref(String(route.query.examId || "")),
  group = ref(""),
  caseId = ref(""),
  until = ref(""),
  examSearch = ref(""),
  keyword = ref(""),
  status = ref(""),
  sort = ref("name"),
  page = ref(1),
  data = ref(null),
  loading = ref(false),
  exporting = ref(false),
  error = ref("");
const groups = computed(() => [
  ...new Map(
    exams.value.map((e) => [e.groupId, { id: e.groupId, name: e.groupName }]),
  ).values(),
]);
const cases = computed(() => [
  ...new Map(
    exams.value.map((e) => [e.caseId, { id: e.caseId, name: e.caseName }]),
  ).values(),
]);
const choices = computed(() =>
  exams.value.filter(
    (e) =>
      (!group.value || e.groupId === group.value) &&
      (!caseId.value || e.caseId === caseId.value) &&
      (!until.value || e.endDate <= until.value) &&
      e.name.includes(examSearch.value.trim()),
  ),
);
const pages = computed(() =>
  Math.max(1, Math.ceil((data.value?.total || 0) / 10)),
);
const labels = {
  NOT_STARTED: "未开始",
  IN_PROGRESS: "进行中",
  EXPIRED: "已截止",
  COMPLETED: "已提交",
  PENDING: "评分中",
  FAILED: "评分异常",
  SUCCEEDED: "评分完成",
};
const cards = [
  ["expected", "应考人数", "clipboard"],
  ["submitted", "已提交人数", "check"],
  ["pending", "评分中人数", "clock"],
  ["average", "平均分", "list"],
  ["highest", "最高分", "edit"],
  ["lowest", "最低分", "info"],
];
let seq = 0;
function query() {
  return new URLSearchParams({
    examId: examId.value,
    keyword: keyword.value,
    status: status.value,
    sort: sort.value,
  }).toString();
}
async function load(next = 1) {
  const current = ++seq;
  page.value = next;
  error.value = "";
  if (!examId.value) {
    data.value = null;
    return;
  }
  if (activeTab.value === "analytics") { loading.value = false; return; }
  loading.value = true;
  try {
    const result = await apiRequest(
      `/exam-results?${query()}&page=${next}&size=10`,
    );
    if (current === seq) data.value = result;
  } catch (e) {
    if (current === seq) {
      error.value = e.message;
      data.value = null;
    }
  } finally {
    if (current === seq) loading.value = false;
  }
}
function openManual(id) {
  if (
    !openExamWindow(
      router.resolve({
        path: `/teacher/results/${id}/manual`,
        query: { examId: examId.value },
      }).href,
    )
  )
    error.value = "新窗口被浏览器拦截，请允许弹出窗口后重试。";
}
watch(activeTab, (tab) => { if(tab === "students") load(1); });
function analyticsLoaded(result) { data.value = {exam: exams.value.find(e => e.id === examId.value) || {}, stats: result.stats || {}, items: [], total: 0}; }
function choose() {
  data.value = null;
  router.replace({ query: { examId: examId.value } });
  load(1);
}
function filterExams() {
  if (!choices.value.some((e) => e.id === examId.value)) {
    examId.value = choices.value[0]?.id || "";
    choose();
  }
}
function reset() {
  group.value = "";
  caseId.value = "";
  until.value = "";
  examSearch.value = "";
  keyword.value = "";
  status.value = "";
  sort.value = "name";
  load(1);
}
function number(value) {
  return value == null ? "—" : Number(value).toFixed(2);
}
function duration(value) {
  return value == null ? "—" : `${Math.floor(value / 60)}分${value % 60}秒`;
}
async function download() {
  if (!examId.value || exporting.value) return;
  exporting.value = true;
  error.value = "";
  try {
    const file = await apiRequest(`/exam-results/export?${query()}`);
    const bytes = Uint8Array.from(window.atob(file.content), (c) =>
      c.charCodeAt(0),
    );
    const url = window.URL.createObjectURL(
      new window.Blob([bytes], {
        type: "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
      }),
    );
    const link = document.createElement("a");
    link.href = url;
    link.download = file.name;
    link.click();
    window.setTimeout(() => window.URL.revokeObjectURL(url), 1000);
  } catch (e) {
    error.value = e.message;
  } finally {
    exporting.value = false;
  }
}
onMounted(async () => {
  try {
    exams.value = await apiRequest("/exam-results/exams");
    if (!exams.value.some((e) => e.id === examId.value))
      examId.value = exams.value[0]?.id || "";
    await load();
  } catch (e) {
    error.value = e.message;
  }
});
</script>
<template>
  <TeacherFrame class="results-shell"
    ><section class="results-page">
      <header class="results-heading">
        <div>
          <p>教师工作台 / 成绩统计</p>
          <h1>成绩统计</h1>
          <span>查看考试完成情况，追踪学生各阶段表现</span>
        </div>
        <button
          class="results-primary"
          :disabled="!data || exporting || loading"
          @click="download"
        >
          <ExamIcon name="list" />{{ exporting ? "正在导出…" : "导出成绩" }}
        </button>
      </header>
      <div class="results-panel exam-picker">
        <div class="picker-title">
          <ExamIcon name="clipboard" />
          <h2>选择考试</h2>
        </div>
        <div class="results-filters">
          <label
            >教学组<select v-model="group" @change="filterExams">
              <option value="">全部教学组</option>
              <option v-for="g in groups" :key="g.id" :value="g.id">
                {{ g.name }}
              </option>
            </select></label
          >
          <label
            >案例<select v-model="caseId" @change="filterExams">
              <option value="">全部案例</option>
              <option v-for="c in cases" :key="c.id" :value="c.id">
                {{ c.name }}
              </option>
            </select></label
          >
          <label
            >结束日期不晚于<input
              v-model="until"
              type="date"
              @change="filterExams" /></label
          ><label
            >检索考试<input
              v-model="examSearch"
              placeholder="考试名称"
              @input="filterExams"
          /></label>
          <label class="wide"
            >当前考试<select v-model="examId" @change="choose">
              <option v-if="!choices.length" value="">暂无匹配的考试</option>
              <option v-for="e in choices" :key="e.id" :value="e.id">
                {{ e.name }} · {{ e.groupName }}
              </option>
            </select></label
          >
        </div>
      </div>
      <p v-if="error" role="alert" class="results-error">{{ error }}</p>
      <div class="results-stats">
        <article v-for="([key, title, icon], index) in cards" :key="key">
          <span class="stat-icon" :class="'tone-' + index"
            ><ExamIcon :name="icon"
          /></span>
          <div>
            <span>{{ title }}</span
            ><strong>{{
              loading
                ? "—"
                : key === "average" || key === "highest" || key === "lowest"
                  ? number(data?.stats[key])
                  : (data?.stats[key] ?? "—")
            }}</strong>
          </div>
        </article>
      </div>
      <nav class="results-tabs" aria-label="成绩统计视图">
        <button
          :class="{ active: activeTab === 'analytics' }"
          @click="activeTab = 'analytics'"
        >
          考试分析</button
        ><button
          :class="{ active: activeTab === 'students' }"
          @click="activeTab = 'students'"
        >
          学生成绩
        </button>
      </nav>
      <ExamAnalytics v-if="activeTab === 'analytics'" :exam-id="examId" @loaded="analyticsLoaded" />
      <div v-else class="results-panel">
        <div class="results-section-title">
          <div>
            <h2>学生成绩</h2>
            <p>
              {{ data?.exam?.name || "请选择考试"
              }}<span v-if="data"> · {{ data.exam.caseName }}</span>
            </p>
          </div>
          <span v-if="data" class="results-count"
            >评分完成 {{ data.stats.graded }} 人<span v-if="data.stats.failed">
              · 异常 {{ data.stats.failed }} 人</span
            ></span
          >
        </div>
        <form class="results-search" @submit.prevent="load(1)">
          <input
            v-model="keyword"
            aria-label="姓名或学号"
            placeholder="搜索学生姓名 / 学号"
            maxlength="100"
          /><select v-model="status" aria-label="考试状态" @change="load(1)">
            <option value="">全部状态</option>
            <option v-for="(label, key) in labels" :key="key" :value="key">
              {{ label }}
            </option></select
          ><select v-model="sort" aria-label="排序" @change="load(1)">
            <option value="name">按姓名排序</option>
            <option value="scoreDesc">成绩从高到低</option>
            <option value="scoreAsc">成绩从低到高</option>
            <option value="timeDesc">最新提交优先</option>
            <option value="timeAsc">最早提交优先</option></select
          ><button class="results-primary" :disabled="loading || !examId">
            查询</button
          ><button type="button" @click="reset">重置</button>
        </form>
        <div class="results-table-wrap">
          <table class="student-results-table">
            <thead>
              <tr>
                <th>学生姓名</th>
                <th>学号</th>
                <th>教学组</th>
                <th>考试名称</th>
                <th>案例</th>
                <th>考试状态</th>
                <th>提交时间</th>
                <th>答题用时</th>
                <th>AI评分</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-if="loading">
                <td colspan="10" class="results-empty">正在加载成绩…</td>
              </tr>
              <tr v-else-if="!data?.items.length">
                <td colspan="10" class="results-empty">
                  <ExamIcon name="clipboard" />
                  <p>
                    {{
                      examId
                        ? "暂无匹配的学生记录"
                        : "暂无考试，请先在考试管理中创建考试"
                    }}
                  </p>
                </td>
              </tr>
              <tr
                v-for="r in loading ? [] : data?.items || []"
                :key="r.studentId"
              >
                <td>
                  <strong :title="r.studentName">{{ r.studentName }}</strong>
                </td>
                <td :title="r.studyId">{{ r.studyId || "—" }}</td>
                <td>{{ data.exam.groupName }}</td>
                <td>{{ data.exam.name }}</td>
                <td>{{ data.exam.caseName }}</td>
                <td>
                  <span class="result-badge" :class="r.status">{{
                    labels[r.status]
                  }}</span>
                </td>
                <td class="nowrap">{{ r.submittedAt || "—" }}</td>
                <td class="nowrap">{{ duration(r.usedSeconds) }}</td>
                <td class="result-score">
                  <strong v-if="r.aiScoreStatus === 'SUCCEEDED'">{{
                    number(r.aiScore)
                  }}</strong
                  ><span v-else>{{
                    r.status === "COMPLETED"
                      ? labels[r.aiScoreStatus] || "评分中"
                      : "—"
                  }}</span>
                </td>
                <td class="nowrap">
                  <router-link
                    v-if="r.status === 'COMPLETED' && r.attemptId"
                    class="result-detail-link"
                    :to="`/teacher/results/${r.attemptId}?examId=${examId}`"
                    >查看详情 →</router-link
                  ><a
                    v-if="r.status === 'COMPLETED' && r.attemptId"
                    class="manual-score-link"
                    :href="`/teacher/results/${r.attemptId}/manual?examId=${examId}`"
                    @click.prevent="openManual(r.attemptId)"
                    >自主评分</a
                  ><span v-if="r.status !== 'COMPLETED'">—</span>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <footer class="results-pagination">
          <span>共 {{ data?.total || 0 }} 条记录</span>
          <div>
            <button :disabled="loading || page <= 1" @click="load(page - 1)">
              上一页</button
            ><span>{{ page }} / {{ pages }}</span
            ><button
              :disabled="loading || page >= pages"
              @click="load(page + 1)"
            >
              下一页
            </button>
          </div>
        </footer>
      </div>
      <p class="results-note">
        应考人数按当前教学组成员及已作答学生统计；均分、最高分和最低分仅统计所选考试评分完成的答卷。
      </p>
    </section></TeacherFrame
  >
</template>
