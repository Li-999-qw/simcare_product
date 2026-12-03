<script setup>
import { ref, computed, onMounted } from "vue";
import TeacherFrame from "../cases/TeacherFrame.vue";
import CaseModal from "../cases/CaseModal.vue";
import CaseIcon from "../cases/CaseIcon.vue";
import { apiRequest } from "../../shared/api/auth-api";
import "../cases/cases.css";
const rows = ref([]),
  total = ref(0),
  page = ref(1),
  keyword = ref(""),
  loading = ref(false),
  busy = ref(false),
  error = ref(""),
  formError = ref(""),
  editing = ref(null),
  deleting = ref(null),
  groups = ref([]),
  cases = ref([]),
  groupSearch = ref(""),
  caseSearch = ref("");
const pages = computed(() => Math.max(1, Math.ceil(total.value / 10)));
let sequence = 0;
async function load() {
  const token = ++sequence;
  loading.value = true;
  error.value = "";
  try {
    const r = await apiRequest(
      `/exams?keyword=${encodeURIComponent(keyword.value)}&page=${page.value}&size=10`,
    );
    if (token !== sequence) return;
    rows.value = r.items;
    total.value = r.total;
    if (page.value > pages.value) {
      page.value = pages.value;
      return load();
    }
  } catch (e) {
    if (token === sequence) error.value = e.message;
  } finally {
    if (token === sequence) loading.value = false;
  }
}
async function options(kind) {
  try {
    const query = kind === "groups" ? groupSearch.value : caseSearch.value;
    const list = await apiRequest(
      `/exams/options/${kind}?keyword=${encodeURIComponent(query)}`,
    );
    if (kind === "groups") groups.value = list;
    else cases.value = list;
  } catch (e) {
    formError.value = e.message;
  }
}
async function open(row) {
  formError.value = "";
  groupSearch.value = "";
  caseSearch.value = "";
  editing.value = row
    ? {
        id: row.id,
        name: row.name,
        groupId: row.groupId,
        caseId: row.caseId,
        endDate: row.endDate,
        duration: row.duration,
      }
    : { name: "", groupId: "", caseId: "", endDate: "", duration: 60 };
  groups.value = [];
  cases.value = [];
  await Promise.all([options("groups"), options("cases")]);
  if (row) {
    if (!groups.value.some((g) => g.id === row.groupId))
      groups.value.push({ id: row.groupId, name: row.groupName });
    if (!cases.value.some((c) => c.id === row.caseId))
      cases.value.push({ id: row.caseId, name: row.caseName });
  }
}
async function save() {
  if (busy.value) return;
  busy.value = true;
  formError.value = "";
  try {
    const { id, ...body } = editing.value;
    await apiRequest("/exams" + (id ? "/" + id : ""), {
      method: id ? "PUT" : "POST",
      body,
    });
    editing.value = null;
    await load();
  } catch (e) {
    formError.value = e.message;
  } finally {
    busy.value = false;
  }
}
async function remove() {
  busy.value = true;
  formError.value = "";
  try {
    await apiRequest("/exams/" + deleting.value.id, { method: "DELETE" });
    deleting.value = null;
    await load();
  } catch (e) {
    formError.value = e.message;
  } finally {
    busy.value = false;
  }
}
function search() {
  page.value = 1;
  load();
}
function turn(n) {
  page.value = n;
  load();
}
onMounted(load);
</script>
<template>
  <TeacherFrame
    ><div class="exam-page">
      <div class="exam-heading">
        <div>
          <p>教师工作台 / 考试管理</p>
          <h1>考试管理</h1>
          <span>绑定教学组与教学案例，统一管理考试安排</span>
        </div>
        <button class="exam-primary" @click="open()">
          <CaseIcon name="clipboard" /> 新增考试
        </button>
      </div>
      <section class="exam-panel">
        <form class="exam-search" @submit.prevent="search">
          <input
            v-model="keyword"
            maxlength="100"
            placeholder="搜索考试名称"
            aria-label="搜索考试名称"
          /><button :disabled="loading">查询</button
          ><span>共 {{ total }} 场考试</span>
        </form>
        <p v-if="error" role="alert">
          {{ error }} <button @click="load">重试</button>
        </p>
        <div class="exam-table-wrap" :aria-busy="loading">
          <table>
            <thead>
              <tr>
                <th>考试名称</th>
                <th>教学组</th>
                <th>案例</th>
                <th>完成人数/总数</th>
                <th>考试时长</th>
                <th>结束日期</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-if="loading">
                <td colspan="7" class="exam-empty">正在加载考试…</td>
              </tr>
              <template v-else
                ><tr v-for="r in rows" :key="r.id">
                  <td>
                    <strong>{{ r.name }}</strong>
                  </td>
                  <td>{{ r.groupName }}</td>
                  <td>{{ r.caseName }}</td>
                  <td><span class="exam-duration">{{ r.completedCount ?? 0 }} / {{ r.participantCount ?? 0 }}</span></td>
                  <td>
                    <span class="exam-duration">{{ r.duration }} 分钟</span>
                  </td>
                  <td>{{ r.endDate }}</td>
                  <td class="exam-actions">
                    <router-link class="exam-results-link" :to="{path:'/teacher/results', query:{examId:r.id, tab:'analytics'}}"><CaseIcon name="list" />查看成绩</router-link>
                    <button @click="open(r)">
                      <CaseIcon name="edit" />修改</button
                    ><button
                      class="exam-danger"
                      @click="
                        deleting = r;
                        formError = '';
                      "
                    >
                      删除
                    </button>
                  </td>
                </tr>
                <tr v-if="!rows.length">
                  <td colspan="7" class="exam-empty">
                    暂无考试，请新增考试或调整查询条件
                  </td>
                </tr></template
              >
            </tbody>
          </table>
        </div>
        <footer class="exam-paging">
          <span>每页 10 条</span
          ><button :disabled="loading || page === 1" @click="turn(page - 1)">
            上一页</button
          ><span>{{ page }} / {{ pages }}</span
          ><button :disabled="loading || page >= pages" @click="turn(page + 1)">
            下一页
          </button>
        </footer>
      </section>
      <CaseModal
        v-if="editing"
        :label="editing.id ? '修改考试' : '新增考试'"
        :busy="busy"
        @close="editing = null"
        ><form class="exam-form" @submit.prevent="save">
          <header>
            <h2>{{ editing.id ? "修改考试" : "新增考试" }}</h2>
            <button
              type="button"
              :disabled="busy"
              aria-label="关闭"
              @click="editing = null"
            >
              ×
            </button>
          </header>
          <label
            >考试名称<input
              v-model="editing.name"
              required
              maxlength="100"
              placeholder="填写考试名称"
          /></label>
          <div class="exam-form-grid">
            <label
              >绑定教学组
              <div class="exam-picker-search">
                <input
                  v-model="groupSearch"
                  maxlength="100"
                  placeholder="输入教学组名称检索"
                /><button type="button" @click="options('groups')">检索</button>
              </div>
              <select v-model="editing.groupId" required>
                <option value="" disabled>请选择教学组</option>
                <option v-for="g in groups" :key="g.id" :value="g.id">
                  {{ g.name }}
                </option>
              </select></label
            ><label
              >绑定案例
              <div class="exam-picker-search">
                <input
                  v-model="caseSearch"
                  maxlength="100"
                  placeholder="输入案例名称检索"
                /><button type="button" @click="options('cases')">检索</button>
              </div>
              <select v-model="editing.caseId" required>
                <option value="" disabled>请选择案例</option>
                <option v-for="c in cases" :key="c.id" :value="c.id">
                  {{ c.name
                  }}{{
                    c.published == null
                      ? ""
                      : Number(c.published) === 1
                        ? "（已发布）"
                        : "（未发布）"
                  }}
                </option>
              </select></label
            ><label
              >结束日期<input
                v-model="editing.endDate"
                type="date"
                required /></label
            ><label
              >考试时长（分钟）<input
                v-model.number="editing.duration"
                type="number"
                min="1"
                max="1440"
                step="1"
                required
            /></label>
          </div>
          <p v-if="formError" role="alert">{{ formError }}</p>
          <footer>
            <button type="button" :disabled="busy" @click="editing = null">
              取消</button
            ><button class="exam-primary" :disabled="busy">
              {{ busy ? "保存中…" : "保存考试" }}
            </button>
          </footer>
        </form></CaseModal
      >
      <CaseModal
        v-if="deleting"
        label="删除考试"
        :busy="busy"
        @close="deleting = null"
        ><div class="exam-form">
          <h2>删除此考试？</h2>
          <p>{{ deleting.name }}</p>
          <p v-if="formError" role="alert">{{ formError }}</p>
          <footer>
            <button :disabled="busy" @click="deleting = null">取消</button
            ><button class="exam-danger" :disabled="busy" @click="remove">
              {{ busy ? "删除中…" : "确认删除" }}
            </button>
          </footer>
        </div></CaseModal
      >
    </div></TeacherFrame
  >
</template>
<style scoped>
.exam-page {
  color: #e7eaf8;
  font-size: 14px;
}
.exam-heading {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin: 4px 0 20px;
  gap: 20px;
}
.exam-heading p {
  font-size: 13px;
  color: #a2aec2;
  margin: 0 0 12px;
}
.exam-heading h1 {
  font-size: 28px;
  margin: 0 0 8px;
}
.exam-heading span {
  font-size: 13px;
  color: #8e9db4;
}
.exam-page button {
  font: inherit;
  cursor: pointer;
  color: #ccd0e7;
  background: #202741;
  border: 1px solid #39425e;
  border-radius: 7px;
  padding: 8px 16px;
  transition:
    background 0.15s,
    border-color 0.15s;
}
.exam-page button:hover {
  background: #303455;
  border-color: #9282ff;
}
.exam-page button:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}
.exam-page .exam-primary {
  color: #fff;
  background: linear-gradient(180deg, #9655ff, #4c27a0);
  border-color: #a67ae8;
  box-shadow:
    inset 0 1px 5px #e2c7ff33,
    0 3px 8px #0003;
  display: inline-flex;
  align-items: center;
  gap: 8px;
}
.exam-page .exam-primary .case-icon {
  color: inherit;
}
.case-icon {
  width: 18px;
  height: 18px;
  vertical-align: middle;
}
.exam-page .exam-danger {
  color: #f297b4;
  background: #d6698d12;
  border-color: #70425e;
}
.exam-panel {
  border: 1px solid #293c4e;
  border-radius: 10px;
  background: linear-gradient(125deg, #142332, #101c2b);
  overflow: hidden;
  box-shadow: 0 5px 18px #0002;
}
.exam-search {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 18px 20px;
  border-bottom: 1px solid #2b3b4e;
}
.exam-search > span {
  margin-left: auto;
  color: #92a1b9;
  font-size: 13px;
}
.exam-page input:not([type="checkbox"]),
.exam-page select {
  height: 40px;
  min-height: 0;
  min-width: 0;
  border: 1px solid #37445f;
  border-radius: 6px;
  background: #172337;
  color: #e8eafb;
  font: inherit;
  padding: 8px 12px;
  box-sizing: border-box;
  color-scheme: dark;
  outline: none;
}
.exam-page input::placeholder {
  color: #7f8da6;
}
.exam-page input:focus,
.exam-page select:focus {
  border-color: #9581f5;
  box-shadow: 0 0 0 3px #8d77ee20;
}
.exam-page .exam-search input {
  width: 300px;
}
.exam-table-wrap {
  min-height: 540px;
  overflow: auto;
}
.exam-page table {
  width: 100%;
  min-width: 850px;
  table-layout: auto;
  border-collapse: collapse;
  font-size: 14px;
  text-align: left;
}
.exam-page .exam-panel th {
  background: #1a2c40;
  color: #a5b2c9;
  font-weight: 500;
  padding: 14px 18px;
  border-bottom: 1px solid #34445c;
}
.exam-page .exam-panel td {
  color: #dce4f1;
  padding: 14px 18px;
  border-bottom: 1px solid #2a3a4c;
  max-width: 260px;
  overflow-wrap: anywhere;
}
.exam-page .exam-panel tbody tr:nth-child(even) {
  background: #ffffff02;
}
.exam-page .exam-panel tbody tr:hover {
  background: #8662e609;
}
.exam-page .exam-panel td strong {
  color: #edf0ff;
  font-weight: 500;
}
.exam-results-link { display:inline-flex; align-items:center; gap:5px; padding:5px 10px; margin-right:7px; color:#bcabe9; border:1px solid #736098; border-radius:7px; font-size:13px; text-decoration:none; background:#7461b522; }
.exam-results-link:hover { background:#7461b544; }
.exam-actions {
  white-space: nowrap;
  min-width: 270px;
}
.exam-page .exam-actions button {
  padding: 5px 10px;
  font-size: 13px;
  margin-right: 7px;
}
.exam-duration {
  background: #7461b522;
  color: #c2b1f0;
  border: 1px solid #71609b55;
  border-radius: 5px;
  padding: 4px 8px;
  white-space: nowrap;
}
.exam-page .exam-panel .exam-empty {
  text-align: center;
  color: #8697b1;
  height: 240px;
  font-size: 14px;
}
.exam-paging {
  display: flex;
  gap: 14px;
  align-items: center;
  justify-content: flex-end;
  padding: 14px 20px;
  border-top: 1px solid #2b3b4e;
  color: #a2afc5;
  font-size: 13px;
}
.exam-paging > span:first-child {
  margin-right: auto;
}
.exam-page .exam-form {
  width: min(700px, calc(100vw - 36px));
  padding: 26px 30px;
  background: linear-gradient(125deg, #242a46, #1a2038);
  color: #e7eaf8;
  border: 1px solid #4c5272;
  border-radius: 16px;
  box-shadow: 0 20px 100px #0008;
  box-sizing: border-box;
}
.exam-form header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 18px;
  margin-bottom: 22px;
  border-bottom: 1px solid #3c4562;
}
.exam-page .exam-form h2 {
  font-size: 23px;
  color: #f0f1ff;
  margin: 0;
}
.exam-page .exam-form header button {
  width: 30px;
  height: 30px;
  padding: 0;
  border: 0;
  background: transparent;
  color: #b7bdd3;
  font-size: 24px;
}
.exam-page .exam-form label {
  display: flex;
  flex-direction: column;
  gap: 9px;
  color: #c8d1e4;
  font-size: 14px;
}
.exam-form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 22px;
  margin-top: 22px;
}
.exam-picker-search {
  display: flex;
  gap: 7px;
}
.exam-picker-search input {
  width: 100%;
}
.exam-page .exam-picker-search button {
  padding: 7px 12px;
  white-space: nowrap;
  color: #c6b4f9;
  background: #8766e51a;
  border-color: #665789;
}
.exam-page .exam-form input,
.exam-page .exam-form select {
  width: 100%;
  background: #1a2037;
  border-color: #3b4564;
  height: 40px;
}
.exam-form footer {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  border-top: 1px solid #3c4562;
  margin-top: 26px;
  padding-top: 20px;
}
.exam-page [role="alert"] {
  color: #f297b4;
}
.exam-page .exam-form > p {
  color: #a8b3cd;
  margin: 20px 0;
}
.exam-page button:focus-visible {
  outline: 2px solid #b4a2ff;
  outline-offset: 3px;
}
@media (max-width: 700px) {
  .exam-form-grid {
    grid-template-columns: 1fr;
  }
  .exam-search {
    flex-wrap: wrap;
  }
  .exam-heading {
    align-items: flex-start;
  }
  .exam-page .exam-form {
    padding: 22px;
  }
  .exam-page .exam-search input {
    width: 100%;
  }
}
</style>
