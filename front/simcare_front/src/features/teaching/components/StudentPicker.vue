<script setup>
import { computed, onMounted, onUnmounted, reactive, ref } from "vue";
import { apiRequest } from "../../../shared/api/auth-api";
import PagingBar from "./PagingBar.vue";
const props = defineProps({ group: { type: Object, required: true } });
const emit = defineEmits(["close", "changed"]);
const dialog = ref(null);
const loading = ref(false);
const saving = ref(false);
const error = ref("");
const selected = ref([]);
const result = ref({ items: [], total: 0 });
const page = ref(1);
const size = ref(8);
const filters = reactive({ name: "", studyId: "", username: "", major: "" });
let applied = { ...filters };
let sequence = 0;
const eligible = computed(() =>
  result.value.items.filter((user) => !user.joined),
);
const allSelected = computed(
  () =>
    eligible.value.length > 0 &&
    eligible.value.every((user) => selected.value.includes(user.id)),
);
async function load() {
  const ticket = ++sequence;
  loading.value = true;
  error.value = "";
  selected.value = [];
  result.value = { items: [], total: 0 };
  try {
    const query = new URLSearchParams({
      ...applied,
      page: page.value,
      size: size.value,
    });
    const data = await apiRequest(
      "/teaching-groups/" + props.group.id + "/students?" + query,
    );
    if (ticket === sequence) result.value = data;
  } catch (failure) {
    if (ticket === sequence) error.value = failure.message;
  } finally {
    if (ticket === sequence) loading.value = false;
  }
}
function query() {
  page.value = 1;
  applied = { ...filters };
  load();
}
function reset() {
  Object.keys(filters).forEach((key) => {
    filters[key] = "";
  });
  query();
}
function changePage(value) {
  page.value = value;
  load();
}
function resize(value) {
  size.value = value;
  page.value = 1;
  load();
}
function selectAll() {
  selected.value = allSelected.value
    ? []
    : eligible.value.map((user) => user.id);
}
function toggle(id) {
  selected.value = selected.value.includes(id)
    ? selected.value.filter((value) => value !== id)
    : [...selected.value, id];
}
function close() {
  if (!saving.value) emit("close");
}
async function add(ids) {
  if (!ids.length || saving.value) return;
  saving.value = true;
  error.value = "";
  try {
    await apiRequest("/teaching-groups/" + props.group.id + "/members", {
      body: { studentIds: ids },
    });
    emit("changed");
    await load();
  } catch (failure) {
    error.value = failure.message;
  } finally {
    saving.value = false;
  }
}
onMounted(() => {
  dialog.value.showModal();
  load();
});
onUnmounted(() => {
  sequence++;
});
</script>
<template>
  <dialog
    ref="dialog"
    class="teacher-dialog students-dialog"
    aria-labelledby="student-picker-title"
    @cancel.prevent="close"
  >
    <div class="dialog-heading">
      <div>
        <h2 id="student-picker-title">
          <span class="accent-symbol"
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
              /></svg></span
          >添加学生
        </h2>
        <p>加入教学组：{{ group.name }}</p>
      </div>
      <button
        class="close-button"
        aria-label="关闭"
        :disabled="saving"
        @click="close"
      >
        ×
      </button>
    </div>
    <form class="student-filters" @submit.prevent="query">
      <label
        >姓名<input
          v-model="filters.name"
          maxlength="64"
          placeholder="请输入姓名"
          :disabled="saving"
      /></label>
      <label
        >学号<input
          v-model="filters.studyId"
          maxlength="64"
          placeholder="请输入学号"
          :disabled="saving"
      /></label>
      <label
        >用户名<input
          v-model="filters.username"
          maxlength="64"
          placeholder="请输入用户名"
          :disabled="saving"
      /></label>
      <label
        >专业<input
          v-model="filters.major"
          maxlength="128"
          placeholder="请输入专业"
          :disabled="saving"
      /></label>
      <button class="purple-button" :disabled="saving">查询</button
      ><button type="button" :disabled="saving" @click="reset">重置</button>
    </form>
    <div class="table-title">
      <h3>
        学生列表 <small>共{{ result.total }}名学生</small>
      </h3>
      <span>已选{{ selected.length }}人</span>
    </div>
    <p v-if="error" class="teacher-error" role="alert">{{ error }}</p>
    <div class="table-scroll">
      <table>
        <thead>
          <tr>
            <th>
              <input
                type="checkbox"
                aria-label="选择本页未加入学生"
                :checked="allSelected"
                :disabled="saving || loading || !eligible.length"
                @change="selectAll"
              />
            </th>
            <th>姓名</th>
            <th>学号</th>
            <th>用户名</th>
            <th>专业</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-if="loading">
            <td colspan="6" class="table-empty" role="status">正在加载学生…</td>
          </tr>
          <tr v-else-if="!result.items.length">
            <td colspan="6" class="table-empty">没有符合条件的学生</td>
          </tr>
          <tr
            v-for="user in result.items"
            :key="user.id"
            :class="{ 'selected-row': selected.includes(user.id) }"
          >
            <td>
              <input
                type="checkbox"
                :aria-label="'选择' + user.nickName"
                :checked="user.joined || selected.includes(user.id)"
                :disabled="user.joined || saving"
                @change="toggle(user.id)"
              />
            </td>
            <td>
              <span class="student-avatar">{{ user.nickName.slice(0, 1) }}</span
              >{{ user.nickName }}
            </td>
            <td>{{ user.studyId || "—" }}</td>
            <td>{{ user.username }}</td>
            <td>{{ user.major || "—" }}</td>
            <td>
              <span v-if="user.joined" class="joined-label">已加入</span
              ><button
                v-else
                class="outline-purple join-button"
                :disabled="saving"
                :aria-label="'加入' + user.nickName"
                @click="add([user.id])"
              >
                ＋ 加入
              </button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
    <PagingBar
      :page="page"
      :size="size"
      :total="result.total"
      :busy="saving || loading"
      @change="changePage"
      @resize="resize"
    />
    <div class="dialog-actions">
      <span>已选择{{ selected.length }}名学生</span
      ><button :disabled="saving" @click="close">取消</button
      ><button
        class="purple-button"
        :disabled="saving || !selected.length"
        @click="add([...selected])"
      >
        {{ saving ? "加入中…" : "加入所选（" + selected.length + "）" }}
      </button>
    </div>
  </dialog>
</template>
