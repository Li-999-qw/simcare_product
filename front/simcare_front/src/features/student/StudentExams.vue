<script setup>
import { computed, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { apiRequest } from "../../shared/api/auth-api";
import ExamIcon from "./ExamIcon.vue";
import campus from "../../assets/huaxi-hospital.jpg";
const router = useRouter();
const items = ref([]),
  total = ref(0),
  page = ref(1),
  keyword = ref("");
const loading = ref(false),
  error = ref(""),
  entering = ref(null),
  confirming = ref(null);
const status = ref("");
const stats = ref(null);
const summaryCards = [
  { key: "available", name: "待完成考试", icon: "clipboard", tone: "green" },
  { key: "completed", name: "已完成考试", icon: "check", tone: "blue" },
  { key: "inProgress", name: "进行中考试", icon: "clock", tone: "orange" },
  { key: "dueThisWeek", name: "本周截止", icon: "calendar", tone: "red" },
];
const pages = computed(() => Math.max(1, Math.ceil(total.value / 10)));
const labels = {
  AVAILABLE: "未开始",
  IN_PROGRESS: "进行中",
  COMPLETED: "已完成",
  EXPIRED: "已截止",
};
let sequence = 0;
async function load(next = 1) {
  const request = ++sequence;
  loading.value = true;
  error.value = "";
  try {
    const data = await apiRequest(
      `/student/exams?keyword=${encodeURIComponent(keyword.value.trim())}&page=${next}&size=10&status=${status.value}`,
    );
    if (request !== sequence) return;
    items.value = data.items;
    stats.value = data.stats || null;
    total.value = data.total;
    page.value = next;
  } catch (e) {
    if (request === sequence) error.value = e.message;
  } finally {
    if (request === sequence) loading.value = false;
  }
}
async function enter(exam) {
  if (entering.value) return;
  entering.value = exam.id;
  error.value = "";
  try {
    const session = await apiRequest(`/student/exams/${exam.id}/start`, {
      method: "POST",
    });
    await router.push(`/student/exams/${exam.id}/practice/${session.caseId}`);
  } catch (e) {
    error.value = e.message;
  } finally {
    entering.value = null;
    confirming.value = null;
  }
}
onMounted(() => load());
</script>
<template>
  <section
    class="student-exams"
    aria-labelledby="my-exams-title"
    :style="{ '--campus': `url(${campus})` }"
  >
    <header class="task-hero">
      <nav class="breadcrumb" aria-label="面包屑">
        <RouterLink to="/student" aria-label="返回学生工作台">首页</RouterLink
        ><ExamIcon name="chevron" /><span>学习任务</span>
      </nav>
      <h1>学习任务</h1>
      <p>查看教师安排的案例考试，掌握考试进度，按时完成临床思维考核。</p>
    </header>
    <div class="exam-statistics" aria-label="考试统计">
      <article
        v-for="card in summaryCards"
        :key="card.key"
        class="stat-card"
        :class="card.tone"
      >
        <div class="stat-inner">
          <span class="stat-icon"><ExamIcon :name="card.icon" /></span>
          <div>
            <h3>{{ card.name }}</h3>
            <strong>{{ stats?.[card.key] ?? "—" }}</strong>
          </div>
        </div>
      </article>
    </div>
    <div class="exam-panel">
      <div class="panel-heading">
        <h2 id="my-exams-title"><ExamIcon name="list" />我的考试</h2>
        <span class="exam-kind"><ExamIcon name="edit" />考试考核</span>
      </div>
      <form class="exam-search" @submit.prevent="load(1)">
        <div class="search-field">
          <ExamIcon name="search" /><input
            id="student-exam-search"
            v-model="keyword"
            aria-label="考试名称"
            maxlength="100"
            placeholder="搜索考试名称或案例名称"
          />
        </div>
        <label class="status-filter"
          >状态<select v-model="status" aria-label="考试状态" @change="load(1)">
            <option value="">全部状态</option>
            <option v-for="(label, code) in labels" :key="code" :value="code">
              {{ label }}
            </option>
          </select></label
        >
        <button :disabled="loading" class="query-button">查询</button
        ><button
          type="button"
          class="reset-button"
          :disabled="loading"
          @click="
            keyword = '';
            status = '';
            load(1);
          "
        >
          <ExamIcon name="reset" />重置
        </button>
      </form>
      <p v-if="error" class="exam-error" role="alert">
        {{ error }} <button @click="load(page)">重试</button>
      </p>
      <div class="exam-table-wrap" :aria-busy="loading">
        <table>
          <thead>
            <tr>
              <th>考试名称</th>
              <th>教学组 / 教师</th>
              <th>考试案例</th>
              <th>考试时长</th>
              <th>状态</th>
              <th>AI评分</th>
              <th>发布日期</th>
              <th>截止日期</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="loading">
              <td colspan="9" class="empty">正在加载考试…</td>
            </tr>
            <tr v-else-if="!items.length">
              <td colspan="9" class="empty">
                <ExamIcon name="clipboard" /><strong>暂无考试</strong
                ><span>老师为您所在的教学组创建考试后，将显示在这里。</span>
              </td>
            </tr>
            <tr v-for="item in loading ? [] : items" :key="item.id">
              <td>
                <div class="exam-name">
                  <span class="row-icon"><ExamIcon name="clipboard" /></span
                  ><strong>{{ item.name }}</strong>
                </div>
              </td>
              <td>
                <b class="group-name">{{ item.groupName }}</b
                ><small>{{ item.teacherName }}</small>
              </td>
              <td>{{ item.caseName }}</td>
              <td class="duration">{{ item.duration }} 分钟</td>
              <td>
                <span class="exam-status" :class="item.status"
                  ><ExamIcon
                    :name="
                      item.status === 'COMPLETED'
                        ? 'check'
                        : item.status === 'IN_PROGRESS'
                          ? 'clock'
                          : item.status === 'EXPIRED'
                            ? 'info'
                            : 'hourglass'
                    "
                  />{{ labels[item.status] }}</span
                >
              </td>
              <td class="ai-score">
                <strong v-if="item.aiScoreStatus === 'SUCCEEDED'">{{
                  Number(item.aiScore).toFixed(2)
                }}</strong>
                <span
                  v-else-if="item.status === 'COMPLETED'"
                  class="score-pending"
                  >{{
                    item.aiScoreStatus === "FAILED" ? "评分异常" : "评分中…"
                  }}</span
                >
                <span v-else>—</span>
              </td>
              <td class="date">{{ item.publishedDate || "—" }}</td>
              <td class="date">{{ item.endDate }}</td>
              <td>
                <button
                  class="enter-exam"
                  :class="{ outline: item.status === 'COMPLETED' }"
                  :disabled="!!entering || item.status === 'EXPIRED'"
                  @click="
                    item.status === 'AVAILABLE'
                      ? (confirming = item)
                      : enter(item)
                  "
                >
                  {{
                    entering === item.id
                      ? "正在进入…"
                      : item.status === "COMPLETED"
                        ? "查看结果"
                        : item.status === "IN_PROGRESS"
                          ? "继续考试"
                          : item.status === "EXPIRED"
                            ? "已截止"
                            : "进入考试"
                  }}
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <footer class="exam-pagination">
        <span>共 {{ total }} 场考试 · 每页 10 条</span>
        <div>
          <button
            class="secondary"
            :disabled="loading || page <= 1"
            @click="load(page - 1)"
          >
            上一页</button
          ><span class="page-number">{{ page }} / {{ pages }}</span
          ><button
            class="secondary"
            :disabled="loading || page >= pages"
            @click="load(page + 1)"
          >
            下一页
          </button>
        </div>
      </footer>
    </div>
    <div
      v-if="confirming"
      class="exam-confirm-backdrop"
      @click.self="!entering && (confirming = null)"
    >
      <section
        class="exam-confirm"
        role="dialog"
        aria-modal="true"
        aria-labelledby="exam-confirm-title"
      >
        <div class="confirm-heading">
          <span class="confirm-emblem"><ExamIcon name="edit" /></span>
          <div>
            <span class="confirm-eyebrow">EXAMINATION</span>
            <h3 id="exam-confirm-title">准备开始考试</h3>
          </div>
          <button
            class="confirm-close"
            type="button"
            aria-label="关闭考试确认"
            :disabled="!!entering"
            @click="confirming = null"
          >
            <svg viewBox="0 0 24 24" aria-hidden="true">
              <path d="m6 6 12 12M18 6 6 18" />
            </svg>
          </button>
        </div>
        <div class="confirm-content">
          <div class="confirm-exam">
            <span class="confirm-label">本次考试</span>
            <h4>{{ confirming.name }}</h4>
            <p>{{ confirming.caseName }}</p>
          </div>
          <div class="confirm-facts">
            <div>
              <span><ExamIcon name="clock" />考试时长</span
              ><strong>{{ confirming.duration }}<small>分钟</small></strong>
            </div>
            <div>
              <span><ExamIcon name="calendar" />截止日期</span
              ><strong class="confirm-date">{{ confirming.endDate }}</strong>
            </div>
          </div>
          <div class="confirm-reminder">
            <ExamIcon name="info" />
            <div>
              <strong>开始后即计时</strong>
              <p>中途退出不会暂停，截止后无法继续作答。</p>
            </div>
          </div>
          <p class="confirm-note">
            <ExamIcon name="clipboard" /><span
              >本次考试仅保留一份答卷，未完成时可返回列表继续考试。</span
            >
          </p>
        </div>
        <footer class="confirm-actions">
          <button
            class="secondary"
            :disabled="!!entering"
            @click="confirming = null"
          >
            暂不开始
          </button>
          <button
            class="confirm-start"
            :disabled="!!entering"
            @click="enter(confirming)"
          >
            {{ entering ? "正在进入…" : "开始考试"
            }}<ExamIcon v-if="!entering" name="chevron" />
          </button>
        </footer>
      </section>
    </div>
  </section>
</template>
<style scoped>
.ai-score {
  white-space: nowrap;
  color: #398478;
}
.ai-score strong {
  font-size: 17px;
}
.score-pending {
  font-size: 13px;
  color: #aa813d;
}
.student-exams {
  position: relative;
  color: #233b43;
  background: linear-gradient(135deg, #f4f8fb, #eef4f7 60%, #edf5f3);
  padding: 0 28px 32px;
  min-height: calc(100dvh - 90px);
  isolation: isolate;
  font-size: 14px;
}
.student-exams * {
  box-sizing: border-box;
}
.task-hero {
  position: relative;
  padding: 24px 10px 35px;
  overflow: hidden;
}
.student-exams:before {
  content: "";
  position: absolute;
  z-index: -1;
  top: 0;
  right: 0;
  width: 64%;
  height: 300px;
  background-image:
    linear-gradient(90deg, #f4f8fb 0%, #f4f8fb22 65%),
    linear-gradient(0deg, #eff5f7, transparent 85%), var(--campus);
  background-position:
    center,
    center,
    center 43%;
  background-size: cover;
  opacity: 0.65;
}
.breadcrumb {
  display: flex;
  gap: 12px;
  align-items: center;
  color: #7a8c94;
  font-size: 13px;
}
.breadcrumb a {
  color: #627a83;
  text-decoration: none;
}
.breadcrumb svg {
  width: 15px;
  height: 15px;
}
.task-hero h1 {
  font-size: 32px;
  line-height: 1.2;
  display: flex;
  gap: 14px;
  align-items: center;
  margin: 28px 0 14px;
  letter-spacing: 1px;
  color: #172f39;
}
.task-hero h1:before {
  content: "";
  width: 6px;
  height: 34px;
  background: #439c87;
  border-radius: 6px;
}
.task-hero p {
  color: #6b7c85;
  font-size: 15px;
  margin: 0;
  max-width: 680px;
  line-height: 1.7;
}
.exam-statistics {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 22px;
}
.stat-card {
  border: 1px solid #ffffffcc;
  padding: 10px;
  background: #ffffffbd;
  border-radius: 17px;
  box-shadow: 0 6px 18px #668c9b06;
}
.stat-inner {
  display: flex;
  align-items: center;
  gap: 18px;
  padding: 18px;
  border-radius: 12px;
  background: var(--tint);
}
.green {
  --accent: #429a86;
  --tint: #eaf6f2;
  --icon-bg: #dff1eb;
}
.blue {
  --accent: #548de0;
  --tint: #eef5fd;
  --icon-bg: #e2efff;
}
.orange {
  --accent: #db9a42;
  --tint: #fcf6ed;
  --icon-bg: #fbefda;
}
.red {
  --accent: #cd6868;
  --tint: #fcf0f2;
  --icon-bg: #fae4e7;
}
.stat-icon {
  display: grid;
  place-items: center;
  width: 57px;
  height: 57px;
  border-radius: 50%;
  background: var(--icon-bg);
  color: var(--accent);
  flex: none;
}
.stat-icon svg {
  width: 32px;
  height: 32px;
}
.stat-card h3 {
  font-weight: 500;
  font-size: 15px;
  margin: 0 0 3px;
  color: #41545e;
}
.stat-card strong {
  font-size: 32px;
  line-height: 1.1;
  color: var(--accent);
  font-weight: 650;
}
.exam-panel {
  background: #ffffffed;
  border: 1px solid #e6eef1;
  border-radius: 19px;
  padding: 24px;
  box-shadow: 0 12px 32px #66899a10;
}
.panel-heading {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 24px;
}
.panel-heading h2 {
  font-size: 23px;
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 0;
  color: #243b47;
}
.panel-heading h2 svg {
  color: #489d8a;
  width: 25px;
  height: 25px;
}
.exam-kind {
  display: flex;
  gap: 8px;
  align-items: center;
  border: 1px solid #d8ece5;
  border-radius: 24px;
  background: #ebf5f0;
  color: #438d79;
  padding: 9px 19px;
  font-size: 13px;
}
.exam-kind svg {
  width: 17px;
  height: 17px;
}
.exam-search {
  display: flex;
  gap: 14px;
  align-items: center;
  margin-bottom: 22px;
}
.search-field {
  display: flex;
  align-items: center;
  gap: 10px;
  border: 1px solid #dde6eb;
  background: #fff;
  border-radius: 12px;
  padding: 0 14px;
  min-width: 140px;
  width: 360px;
  max-width: 40%;
}
.search-field svg {
  color: #9eafb8;
  flex: none;
  width: 19px;
  height: 19px;
}
.search-field input {
  border: 0;
  outline: 0;
  background: transparent;
  padding: 12px 0;
  font: inherit;
  color: #253e49;
  width: 100%;
  min-width: 0;
}
.search-field:focus-within {
  border-color: #66aa97;
  box-shadow: 0 0 0 3px #4c9c8512;
}
.search-field input::placeholder {
  color: #96a5ad;
}
.status-filter {
  display: flex;
  align-items: center;
  gap: 12px;
  white-space: nowrap;
  color: #586e79;
  font-weight: 500;
}
.status-filter select {
  border: 1px solid #dde6eb;
  border-radius: 12px;
  padding: 11px 35px 11px 16px;
  background: #fff;
  color: #405965;
  font: inherit;
  min-width: 135px;
}
button {
  cursor: pointer;
  border: 1px solid #4c9c88;
  background: linear-gradient(120deg, #4fa48f, #368c79);
  color: #fff;
  border-radius: 10px;
  padding: 10px 18px;
  font: inherit;
  font-weight: 500;
  white-space: nowrap;
  transition:
    box-shadow 0.15s,
    background 0.15s;
}
button:hover:not(:disabled) {
  box-shadow: 0 3px 10px #32897424;
}
button:focus-visible,
select:focus-visible,
a:focus-visible {
  outline: 3px solid #81b7aa;
  outline-offset: 3px;
}
button:disabled {
  cursor: not-allowed;
  opacity: 0.45;
}
.reset-button,
.secondary,
button.outline {
  background: #fff;
  border-color: #dbe5e9;
  color: #526c78;
}
.reset-button {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 7px;
}
.reset-button svg {
  width: 17px;
  height: 17px;
  color: #479b85;
}
.exam-table-wrap {
  height: 710px;
  overflow: auto;
  border: 1px solid #edf1f4;
  border-radius: 12px;
}
table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}
th {
  text-align: left;
  background: #f3f7f8;
  color: #526772;
  font-weight: 600;
  padding: 15px 16px;
  white-space: nowrap;
  position: sticky;
  top: 0;
  z-index: 1;
}
td {
  height: 66px;
  padding: 12px 16px;
  border-bottom: 1px solid #edf2f4;
  color: #435b67;
}
tbody tr:hover {
  background: #f8fcfa;
}
th:first-child {
  width: 23%;
}
th:nth-child(2) {
  width: 18%;
}
th:nth-child(3) {
  width: 19%;
}
.exam-name {
  display: flex;
  align-items: center;
  gap: 11px;
  color: #263e49;
  min-width: 140px;
}
.exam-name strong {
  font-weight: 600;
}
.row-icon {
  background: #e7f5ef;
  color: #4a9e8a;
  width: 33px;
  height: 38px;
  border-radius: 9px;
  display: grid;
  place-items: center;
  flex: none;
}
.row-icon svg {
  width: 21px;
  height: 21px;
}
.group-name {
  font-weight: 500;
}
td small {
  display: block;
  color: #8a9ba3;
  margin-top: 4px;
  font-size: 12px;
}
.date,
.duration {
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}
.exam-status {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  border-radius: 20px;
  padding: 6px 10px;
  font-size: 12px;
  white-space: nowrap;
  background: #edf1f4;
  color: #8999a4;
}
.exam-status svg {
  width: 15px;
  height: 15px;
}
.AVAILABLE {
  background: #edf3ff;
  color: #5d8bcf;
}
.IN_PROGRESS {
  background: #fff4e5;
  color: #cf933d;
}
.COMPLETED {
  background: #e7f5ef;
  color: #419b83;
}
.enter-exam {
  font-size: 12px;
  padding: 8px 13px;
  min-width: 83px;
}
.empty {
  text-align: center;
  height: 580px;
  color: #91a3ad;
}
.empty svg {
  display: block;
  margin: 0 auto 16px;
  width: 42px;
  height: 42px;
  color: #9cbeaf;
}
.empty strong,
.empty span {
  display: block;
  margin: 9px;
}
.exam-pagination {
  padding-top: 20px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  color: #8a9ca6;
  font-size: 12px;
}
.exam-pagination div {
  display: flex;
  gap: 14px;
  align-items: center;
}
.page-number {
  color: #518c7d;
  min-width: 45px;
  text-align: center;
}
.exam-error {
  color: #b45151;
  background: #fff3f3;
  padding: 12px;
  border-radius: 10px;
}
.exam-confirm-backdrop {
  position: fixed;
  inset: 0;
  background: #102b3666;
  z-index: 1000;
  display: grid;
  place-items: center;
  padding: 20px;
  backdrop-filter: blur(3px);
}
.exam-confirm {
  background: #fff;
  border: 1px solid #ffffffb3;
  border-radius: 22px;
  width: min(500px, 100%);
  max-height: calc(100dvh - 40px);
  overflow: auto;
  box-shadow: 0 24px 90px #153f3940;
  color: #29413f;
}
.confirm-heading {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 25px 28px 23px;
  background: linear-gradient(115deg, #f0f8f4, #fff);
  border-bottom: 1px solid #e8efec;
}
.confirm-emblem {
  width: 48px;
  height: 48px;
  display: grid;
  place-items: center;
  flex: none;
  border-radius: 15px;
  background: linear-gradient(145deg, #e0f2e9, #edf8f3);
  border: 1px solid #d6e9df;
  color: #3a927b;
}
.confirm-emblem svg {
  width: 25px;
  height: 25px;
}
.confirm-eyebrow {
  display: block;
  color: #87a298;
  font-size: 10px;
  letter-spacing: 2px;
  margin-bottom: 5px;
}
.exam-confirm h3 {
  margin: 0;
  font-size: 22px;
  font-weight: 650;
  letter-spacing: 0.3px;
  line-height: 1.3;
}
.confirm-close {
  align-self: flex-start;
  margin-left: auto;
  padding: 6px;
  display: grid;
  place-items: center;
  width: 29px;
  height: 29px;
  border: 0;
  background: transparent;
  color: #91a39d;
  border-radius: 8px;
}
.confirm-close svg {
  width: 18px;
  height: 18px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.7;
  stroke-linecap: round;
}
.confirm-close:hover:not(:disabled) {
  background: #eaf3ee;
  box-shadow: none;
}
.confirm-content {
  padding: 23px 28px 22px;
}
.confirm-label {
  font-size: 12px;
  color: #8b9e96;
}
.confirm-exam h4 {
  font-size: 19px;
  font-weight: 600;
  line-height: 1.5;
  margin: 7px 0 4px;
  overflow-wrap: anywhere;
}
.confirm-exam p {
  margin: 0;
  color: #7f9289;
  font-size: 13px;
  line-height: 1.6;
  overflow-wrap: anywhere;
}
.confirm-facts {
  display: grid;
  grid-template-columns: 1fr 1fr;
  margin: 20px 0;
  border: 1px solid #e2ece6;
  background: #f7faf8;
  border-radius: 12px;
  padding: 17px 0;
}
.confirm-facts > div {
  padding: 0 20px;
}
.confirm-facts > div + div {
  border-left: 1px solid #e0eae4;
}
.confirm-facts span {
  display: flex;
  gap: 7px;
  align-items: center;
  color: #84998e;
  font-size: 12px;
}
.confirm-facts svg {
  width: 15px;
  height: 15px;
  color: #70a28c;
}
.confirm-facts strong {
  display: block;
  font-size: 27px;
  font-weight: 650;
  color: #347f6a;
  margin-top: 8px;
  line-height: 1.2;
  font-variant-numeric: tabular-nums;
}
.confirm-facts small {
  font-size: 12px;
  font-weight: 400;
  margin-left: 7px;
  color: #8a9c93;
}
.confirm-facts .confirm-date {
  font-size: 18px;
  line-height: 1.8;
  color: #48665a;
  white-space: nowrap;
}
.confirm-reminder {
  display: flex;
  gap: 10px;
  padding: 13px 14px;
  background: #fff8ed;
  border: 1px solid #f3e7d0;
  border-radius: 11px;
}
.confirm-reminder > svg {
  width: 18px;
  height: 18px;
  flex: none;
  color: #bc9655;
  margin-top: 1px;
}
.confirm-reminder strong {
  font-size: 13px;
  font-weight: 600;
  color: #94743e;
}
.confirm-reminder p {
  font-size: 12px;
  color: #a08a67;
  line-height: 1.7;
  margin: 4px 0 0;
}
.confirm-note {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  color: #8d9e95;
  font-size: 12px;
  line-height: 1.8;
  margin: 16px 0 0;
}
.confirm-note svg {
  width: 15px;
  height: 15px;
  flex: none;
  margin-top: 3px;
  color: #95aca0;
}
.confirm-actions {
  display: flex;
  justify-content: flex-end;
  gap: 11px;
  padding: 17px 28px;
  background: #fcfdfc;
  border-top: 1px solid #edf2ee;
}
.confirm-actions button {
  padding: 10px 21px;
  font-size: 13px;
  min-height: 40px;
  border-radius: 9px;
}
.confirm-actions .secondary {
  border-color: #dfe8e2;
  color: #7a8f83;
}
.confirm-start {
  display: flex;
  align-items: center;
  gap: 15px;
  box-shadow: 0 4px 10px #458c7820;
}
.confirm-start svg {
  width: 15px;
  height: 15px;
}
@media (max-width: 480px) {
  .confirm-heading {
    padding: 20px;
    gap: 10px;
  }
  .exam-confirm h3 {
    font-size: 20px;
  }
  .confirm-content {
    padding: 20px;
  }
  .confirm-facts > div {
    padding: 0 13px;
  }
  .confirm-facts .confirm-date {
    font-size: 16px;
  }
  .confirm-actions {
    padding: 15px 20px;
  }
  .confirm-actions button {
    flex: 1;
    justify-content: center;
  }
}
@media (min-width: 1600px) {
  .student-exams {
    padding: 0 40px 36px;
  }
  .task-hero {
    padding-top: 30px;
    padding-bottom: 40px;
  }
  .task-hero h1 {
    font-size: 36px;
  }
  .exam-panel {
    padding: 28px;
  }
  .stat-inner {
    padding: 22px;
  }
  .exam-table-wrap {
    height: 730px;
  }
  td {
    height: 68px;
    font-size: 14px;
  }
}
@media (max-width: 1100px) {
  .exam-statistics {
    gap: 10px;
  }
  .stat-inner {
    padding: 14px;
    gap: 12px;
  }
  .stat-icon {
    width: 42px;
    height: 42px;
  }
  .stat-icon svg {
    width: 26px;
    height: 26px;
  }
  .stat-card h3 {
    font-size: 13px;
  }
  table {
    min-width: 1080px;
  }
}
@media (max-width: 650px) {
  .student-exams {
    padding: 0 14px 24px;
  }
  .student-exams:before {
    width: 100%;
    opacity: 0.2;
  }
  .task-hero {
    padding: 20px 0 25px;
  }
  .task-hero h1 {
    font-size: 27px;
  }
  .task-hero p {
    font-size: 13px;
  }
  .exam-statistics {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .stat-card {
    padding: 6px;
  }
  .stat-inner {
    padding: 12px;
    gap: 9px;
  }
  .stat-card strong {
    font-size: 26px;
  }
  .exam-panel {
    padding: 15px;
  }
  .panel-heading h2 {
    font-size: 20px;
  }
  .exam-search {
    flex-wrap: wrap;
    gap: 10px;
  }
  .search-field {
    width: 100%;
    max-width: none;
  }
  .status-filter select {
    min-width: 100px;
    padding-right: 12px;
  }
  .exam-search button {
    padding: 10px 12px;
  }
  .reset-button {
    margin-left: auto;
  }
  .exam-pagination {
    gap: 10px;
    flex-wrap: wrap;
  }
  .exam-kind {
    padding: 7px 10px;
  }
}
</style>
