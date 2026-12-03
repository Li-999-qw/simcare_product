<script setup>
import { computed, onMounted, onUnmounted, reactive, ref, watch } from "vue";
import router from "../../../router";
import { apiRequest, currentUser, logout } from "../../../shared/api/auth-api";
import ConfirmDialog from "../components/ConfirmDialog.vue";
import GroupIcon from "../components/GroupIcon.vue";
import GroupEditor from "../components/GroupEditor.vue";
import StudentPicker from "../components/StudentPicker.vue";
import PagingBar from "../components/PagingBar.vue";
import "../teaching.css";

const groups = ref({ items: [], total: 0 });
const stats = ref({ groups: 0, students: 0 });
const active = ref(null);
const members = ref({ items: [], total: 0 });
const groupPage = ref(1);
const groupSize = ref(5);
const memberPage = ref(1);
const memberSize = ref(8);
const groupKeyword = ref("");
const memberFilters = reactive({
  name: "",
  studyId: "",
  username: "",
  major: "",
});
let appliedMembers = { ...memberFilters };
const selected = ref([]);
const groupLoading = ref(false);
const memberLoading = ref(false);
const busy = ref(false);
const error = ref("");
const editorOpen = ref(false);
const editing = ref(null);
const pickerOpen = ref(false);
const confirmation = ref(null);
let groupSequence = 0;
let memberSequence = 0;
const allSelected = computed(
  () =>
    members.value.items.length > 0 &&
    members.value.items.every((user) => selected.value.includes(user.id)),
);
const initials = computed(
  () => currentUser.value?.nickName?.slice(0, 1) || "师",
);

watch(currentUser, (user) => {
  if (!user || user.permissionId !== 200) router.replace("/");
});
async function refreshStats() {
  stats.value = await apiRequest("/teaching-groups/stats");
}
async function loadGroups(preferred) {
  const ticket = ++groupSequence;
  groupLoading.value = true;
  error.value = "";
  try {
    const query = new URLSearchParams({
      keyword: groupKeyword.value,
      page: groupPage.value,
      size: groupSize.value,
    });
    const result = await apiRequest("/teaching-groups?" + query);
    if (ticket !== groupSequence) return;
    groups.value = result;
    if (!result.items.length && groupPage.value > 1) {
      groupPage.value--;
      await loadGroups(preferred);
      return;
    }
    const next =
      result.items.find(
        (group) => group.id === (preferred || active.value?.id),
      ) || (preferred ? null : result.items[0]);
    await chooseGroup(next || null);
  } catch (failure) {
    if (ticket === groupSequence) error.value = failure.message;
  } finally {
    if (ticket === groupSequence) groupLoading.value = false;
  }
}
async function chooseGroup(group) {
  active.value = group;
  memberPage.value = 1;
  selected.value = [];
  Object.keys(memberFilters).forEach((key) => {
    memberFilters[key] = "";
  });
  appliedMembers = { ...memberFilters };
  await loadMembers();
}
async function loadMembers() {
  const ticket = ++memberSequence;
  selected.value = [];
  members.value = { items: [], total: 0 };
  if (!active.value) {
    memberLoading.value = false;
    return;
  }
  const groupId = active.value.id;
  memberLoading.value = true;
  try {
    const query = new URLSearchParams({
      ...appliedMembers,
      membersOnly: true,
      page: memberPage.value,
      size: memberSize.value,
    });
    const data = await apiRequest(
      "/teaching-groups/" + groupId + "/students?" + query,
    );
    if (ticket !== memberSequence) return;
    members.value = data;
    if (!data.items.length && memberPage.value > 1) {
      memberPage.value--;
      await loadMembers();
    }
  } catch (failure) {
    if (ticket === memberSequence) error.value = failure.message;
  } finally {
    if (ticket === memberSequence) memberLoading.value = false;
  }
}
function searchGroups() {
  groupPage.value = 1;
  loadGroups();
}
function queryMembers() {
  error.value = "";
  memberPage.value = 1;
  appliedMembers = { ...memberFilters };
  loadMembers();
}
function resetMembers() {
  Object.keys(memberFilters).forEach((key) => {
    memberFilters[key] = "";
  });
  queryMembers();
}
function groupPageChange(page) {
  groupPage.value = page;
  loadGroups();
}
function groupResize(size) {
  groupSize.value = size;
  groupPage.value = 1;
  loadGroups();
}
function memberPageChange(page) {
  memberPage.value = page;
  loadMembers();
}
function memberResize(size) {
  memberSize.value = size;
  memberPage.value = 1;
  loadMembers();
}
function toggleAll() {
  selected.value = allSelected.value
    ? []
    : members.value.items.map((user) => user.id);
}
function edit(group = null) {
  editing.value = group;
  editorOpen.value = true;
}
async function saved(group) {
  editorOpen.value = false;
  if (!editing.value) {
    groupKeyword.value = "";
    groupPage.value = 1;
  }
  try {
    await Promise.all([refreshStats(), loadGroups(group.id)]);
  } catch (failure) {
    error.value = failure.message;
  }
}
async function membersChanged() {
  try {
    const id = active.value?.id;
    const [detail] = await Promise.all([
      apiRequest("/teaching-groups/" + id),
      refreshStats(),
      loadMembers(),
    ]);
    if (active.value?.id === id) active.value = detail;
    groups.value.items = groups.value.items.map((group) =>
      group.id === id ? detail : group,
    );
  } catch (failure) {
    error.value = failure.message;
  }
}
function askRemove(ids, label) {
  confirmation.value = {
    type: "members",
    ids,
    label,
    groupId: active.value.id,
  };
}
function askDelete() {
  confirmation.value = {
    type: "group",
    label: active.value.name,
    groupId: active.value.id,
  };
}
async function confirmAction() {
  const action = confirmation.value;
  if (busy.value || !action) return;
  busy.value = true;
  error.value = "";
  try {
    if (action.type === "group") {
      await apiRequest("/teaching-groups/" + action.groupId, {
        method: "DELETE",
      });
      await Promise.all([refreshStats(), loadGroups()]);
    } else {
      await apiRequest(
        "/teaching-groups/" + action.groupId + "/members/remove",
        { body: { studentIds: action.ids } },
      );
      await membersChanged();
    }
    confirmation.value = null;
  } catch (failure) {
    error.value = failure.message;
    confirmation.value = null;
  } finally {
    busy.value = false;
  }
}
async function signOut() {
  if (busy.value) return;
  busy.value = true;
  try {
    await logout();
    await router.replace("/");
  } catch (failure) {
    error.value = failure.message;
  } finally {
    busy.value = false;
  }
}
function date(value) {
  return value
    ? new Date(value)
        .toLocaleDateString("zh-CN", { timeZone: "Asia/Shanghai" })
        .replaceAll("/", "-")
    : "—";
}
onMounted(async () => {
  try {
    await Promise.all([refreshStats(), loadGroups()]);
  } catch (failure) {
    error.value = failure.message;
  }
});
onUnmounted(() => {
  groupSequence++;
  memberSequence++;
});
</script>

<template>
  <div class="teaching-shell">
    <header class="teacher-topbar">
      <div class="teacher-brand">
        <span class="medical-mark">✚</span>临床思维训练系统
      </div>
      <div class="teacher-account">
        <span class="account-avatar">{{ initials }}</span>
        <div>
          <strong>{{ currentUser?.nickName }}</strong
          ><small>教师</small>
        </div>
        <button :disabled="busy" @click="signOut">退出登录</button>
      </div>
    </header>
    <div class="teacher-layout">
      <aside class="teacher-sidebar">
        <h2><span>▣</span>教师工作台</h2>
        <div class="sidebar-active">
          <svg
            class="line-glyph"
            viewBox="0 0 32 32"
            fill="none"
            stroke="currentColor"
            stroke-width="1.6"
            aria-hidden="true"
          >
            <circle cx="16" cy="10" r="5" />
            <path
              d="M7 28v-4a9 9 0 0 1 18 0v4M5 8a4 4 0 0 0 0 8m22-8a4 4 0 0 1 0 8M2 26v-4a6 6 0 0 1 3-5m25 9v-4a6 6 0 0 0-3-5"
            />
          </svg>
          <span>我的教学组</span>
        </div>
        <RouterLink class="teacher-case-nav" to="/teacher/case-library"
          >⊞ 案例管理</RouterLink
        >
        <RouterLink class="teacher-case-nav" to="/teacher/exams"
          >▤ 考试管理</RouterLink
        ><RouterLink class="teacher-case-nav" to="/teacher/results"
          >▥ 成绩统计</RouterLink
        >
      </aside>
      <main class="teacher-main">
        <div class="teacher-breadcrumb">⌂ 教师工作台 / 我的教学组</div>
        <div class="page-heading">
          <h1>我的教学组</h1>
          <button class="purple-button" :disabled="busy" @click="edit()">
            ＋ 创建教学组
          </button>
        </div>
        <div class="stats-grid">
          <div class="stat-card">
            <GroupIcon icon-key="users" />
            <div>
              <span>我的教学组</span><strong>{{ stats.groups }}</strong>
            </div>
            <span class="stat-decoration"
              ><svg
                class="line-glyph"
                viewBox="0 0 32 32"
                fill="none"
                stroke="currentColor"
                stroke-width="1.6"
                aria-hidden="true"
              >
                <circle cx="16" cy="10" r="5" />
                <path
                  d="M7 28v-4a9 9 0 0 1 18 0v4M5 8a4 4 0 0 0 0 8m22-8a4 4 0 0 1 0 8M2 26v-4a6 6 0 0 1 3-5m25 9v-4a6 6 0 0 0-3-5"
                /></svg
            ></span>
          </div>
          <div class="stat-card">
            <GroupIcon icon-key="graduation" />
            <div>
              <span>学员总数</span
              ><strong>{{ stats.students }}<small>跨组去重</small></strong>
            </div>
            <span class="stat-decoration"
              ><svg
                class="line-glyph"
                viewBox="0 0 32 32"
                fill="none"
                stroke="currentColor"
                stroke-width="1.6"
                aria-hidden="true"
              >
                <circle cx="16" cy="10" r="5" />
                <path
                  d="M7 28v-4a9 9 0 0 1 18 0v4M5 8a4 4 0 0 0 0 8m22-8a4 4 0 0 1 0 8M2 26v-4a6 6 0 0 1 3-5m25 9v-4a6 6 0 0 0-3-5"
                /></svg
            ></span>
          </div>
          <div class="stat-card">
            <img
              class="group-icon"
              src="../../../assets/current-students.svg"
              alt=""
            />
            <div>
              <span>当前组学员</span
              ><strong>{{ active?.studentCount || 0 }}</strong>
            </div>
            <span class="stat-decoration"
              ><svg
                class="line-glyph"
                viewBox="0 0 32 32"
                fill="none"
                stroke="currentColor"
                stroke-width="1.6"
                aria-hidden="true"
              >
                <rect x="4" y="7" width="24" height="19" rx="3" />
                <circle cx="12" cy="14" r="2.6" />
                <path d="M7.5 22a4.5 4.5 0 0 1 9 0M20 13h4m-4 5h4" /></svg
            ></span>
          </div>
        </div>
        <p v-if="error" class="teacher-error" role="alert">{{ error }}</p>
        <div class="workspace-grid">
          <section class="group-list-panel teacher-panel">
            <h2>
              <span class="accent-symbol">◇</span> 我的教学组
              <small>（{{ groups.total }}）</small>
            </h2>
            <form class="group-search" @submit.prevent="searchGroups">
              <input
                v-model="groupKeyword"
                maxlength="128"
                aria-label="搜索教学组名称"
                placeholder="搜索教学组名称"
                :disabled="busy"
              /><button aria-label="搜索教学组" :disabled="busy">⌕</button>
            </form>
            <p v-if="groupLoading" class="panel-empty" role="status">
              正在加载教学组…
            </p>
            <p v-else-if="!groups.items.length" class="panel-empty">
              暂无教学组<br />点击“创建教学组”开始教学
            </p>
            <div class="group-list">
              <button
                v-for="group in groups.items"
                :key="group.id"
                class="group-item"
                :class="{ active: active?.id === group.id }"
                :disabled="busy || groupLoading"
                @click="chooseGroup(group)"
              >
                <GroupIcon :icon-key="group.iconKey" :image="group.iconImage" />
                <div>
                  <strong>{{ group.name }}</strong
                  ><span>创建于 {{ date(group.createdAt) }}</span
                  ><span>{{ group.studentCount }} 人</span>
                </div>
              </button>
            </div>
            <PagingBar
              :page="groupPage"
              :size="groupSize"
              :total="groups.total"
              :busy="busy || groupLoading"
              @change="groupPageChange"
              @resize="groupResize"
            />
          </section>
          <section class="group-detail-panel teacher-panel">
            <template v-if="active">
              <div class="group-detail-heading">
                <GroupIcon
                  :icon-key="active.iconKey"
                  :image="active.iconImage"
                />
                <div class="group-description">
                  <h2>{{ active.name }}</h2>
                  <p>
                    负责教师 {{ active.teacherName }}（当前账号）
                    <span>创建于 {{ date(active.createdAt) }}</span>
                  </p>
                  <p v-if="active.note">{{ active.note }}</p>
                </div>
                <div class="group-actions">
                  <button :disabled="busy" @click="edit(active)">
                    ✎ 编辑资料</button
                  ><button
                    class="danger-outline"
                    :disabled="busy"
                    @click="askDelete"
                  >
                    删除教学组
                  </button>
                </div>
              </div>
              <div class="table-title">
                <h2>
                  <svg
                    class="line-glyph"
                    viewBox="0 0 32 32"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="1.6"
                    aria-hidden="true"
                  >
                    <circle cx="16" cy="10" r="5" />
                    <path
                      d="M7 28v-4a9 9 0 0 1 18 0v4M5 8a4 4 0 0 0 0 8m22-8a4 4 0 0 1 0 8M2 26v-4a6 6 0 0 1 3-5m25 9v-4a6 6 0 0 0-3-5"
                    />
                  </svg>
                  学员名单 <small>（{{ active.studentCount }}）</small>
                </h2>
                <button
                  class="purple-button"
                  :disabled="busy"
                  @click="pickerOpen = true"
                >
                  ＋ 添加学员
                </button>
              </div>
              <form class="member-filters" @submit.prevent="queryMembers">
                <input
                  v-model="memberFilters.name"
                  maxlength="64"
                  placeholder="姓名"
                  aria-label="筛选姓名"
                  :disabled="busy"
                />
                <input
                  v-model="memberFilters.studyId"
                  maxlength="64"
                  placeholder="学号"
                  aria-label="筛选学号"
                  :disabled="busy"
                />
                <input
                  v-model="memberFilters.username"
                  maxlength="64"
                  placeholder="用户名"
                  aria-label="筛选用户名"
                  :disabled="busy"
                />
                <input
                  v-model="memberFilters.major"
                  maxlength="128"
                  placeholder="专业"
                  aria-label="筛选专业"
                  :disabled="busy"
                />
                <button class="outline-purple" :disabled="busy">查询</button
                ><button type="button" :disabled="busy" @click="resetMembers">
                  重置
                </button>
              </form>
              <div class="selection-bar">
                <span>已选择 {{ selected.length }} 名学员</span
                ><button
                  class="danger-text"
                  :disabled="busy || !selected.length"
                  @click="
                    askRemove(
                      [...selected],
                      '所选 ' + selected.length + ' 名学员',
                    )
                  "
                >
                  批量移出
                </button>
              </div>
              <div class="table-scroll">
                <table>
                  <thead>
                    <tr>
                      <th>
                        <input
                          type="checkbox"
                          aria-label="选择本页成员"
                          :checked="allSelected"
                          :disabled="
                            busy || memberLoading || !members.items.length
                          "
                          @change="toggleAll"
                        />
                      </th>
                      <th>姓名</th>
                      <th>学号</th>
                      <th>用户名</th>
                      <th>专业</th>
                      <th>加入时间</th>
                      <th>操作</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr v-if="memberLoading">
                      <td colspan="7" class="table-empty" role="status">
                        正在加载学员…
                      </td>
                    </tr>
                    <tr v-else-if="!members.items.length">
                      <td colspan="7" class="table-empty">
                        暂无符合条件的学员
                      </td>
                    </tr>
                    <tr
                      v-for="user in members.items"
                      :key="user.id"
                      :class="{ 'selected-row': selected.includes(user.id) }"
                    >
                      <td>
                        <input
                          v-model="selected"
                          type="checkbox"
                          :value="user.id"
                          :aria-label="'选择' + user.nickName"
                          :disabled="busy"
                        />
                      </td>
                      <td>
                        <span class="student-avatar">{{
                          user.nickName.slice(0, 1)
                        }}</span
                        >{{ user.nickName }}
                      </td>
                      <td>{{ user.studyId || "—" }}</td>
                      <td>{{ user.username }}</td>
                      <td>{{ user.major || "—" }}</td>
                      <td>{{ date(user.joinedAt) }}</td>
                      <td>
                        <button
                          class="danger-text"
                          :disabled="busy"
                          @click="askRemove([user.id], user.nickName)"
                        >
                          移出
                        </button>
                      </td>
                    </tr>
                  </tbody>
                </table>
              </div>
              <PagingBar
                :page="memberPage"
                :size="memberSize"
                :total="members.total"
                :busy="busy || memberLoading"
                @change="memberPageChange"
                @resize="memberResize"
              />
            </template>
            <div v-else class="no-group">
              <GroupIcon icon-key="users" />
              <h2>开始管理你的教学组</h2>
              <p>创建教学组，添加学生，组织临床学习。</p>
              <button class="purple-button" @click="edit()">
                ＋ 创建教学组
              </button>
            </div>
          </section>
        </div>
      </main>
    </div>
    <GroupEditor
      v-if="editorOpen"
      :group="editing"
      @close="editorOpen = false"
      @saved="saved"
    />
    <StudentPicker
      v-if="pickerOpen && active"
      :group="active"
      @close="pickerOpen = false"
      @changed="membersChanged"
    />
    <ConfirmDialog
      v-if="confirmation"
      :action="confirmation"
      :busy="busy"
      @close="confirmation = null"
      @confirm="confirmAction"
    />
  </div>
</template>

<style scoped>
.teacher-case-nav {
  display: flex;
  align-items: center;
  min-height: 48px;
  margin-top: 8px;
  padding: 10px 16px;
  border-radius: 8px;
  color: #dce3f4;
  text-decoration: none;
  font-size: 16px;
}
.teacher-case-nav:hover {
  background: #ffffff10;
}
</style>
