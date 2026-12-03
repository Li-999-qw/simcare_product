<script setup>
import { computed, onMounted, reactive, ref } from "vue";
import { apiRequest } from "../../shared/api/auth-api";
import AccountDialog from "./AccountDialog.vue";
import GroupIcon from "../teaching/components/GroupIcon.vue";
const clock = new Intl.DateTimeFormat("sv-SE", {
  timeZone: "Asia/Shanghai",
  year: "numeric",
  month: "2-digit",
  day: "2-digit",
  hour: "2-digit",
  minute: "2-digit",
});
const emit = defineEmits(["changed"]);
const empty = { role: "", name: "", username: "", studyId: "" };
const filters = reactive({ ...empty });
let query = { ...empty };
const page = ref(1),
  size = ref(10),
  total = ref(0),
  stats = ref({}),
  rows = ref([]),
  target = ref(null),
  remove = ref(false),
  busy = ref(false),
  opening = ref(false),
  error = ref("");
const pages = computed(() => Math.max(1, Math.ceil(total.value / size.value)));
const numbers = computed(() =>
  Array.from(
    { length: Math.min(pages.value, 5) },
    (_, i) => Math.max(1, Math.min(page.value - 2, pages.value - 4)) + i,
  ),
);
let sequence = 0;
async function load() {
  const ticket = ++sequence;
  busy.value = true;
  error.value = "";
  try {
    const params = new URLSearchParams({
      ...query,
      page: page.value,
      size: size.value,
    });
    if (!query.role) params.delete("role");
    const data = await apiRequest("/admin/accounts?" + params);
    if (ticket !== sequence) return;
    total.value = data.total;
    stats.value = data.stats;
    if (page.value > pages.value) {
      page.value = pages.value;
      await load();
      return;
    }
    rows.value = data.items;
  } catch (e) {
    if (ticket === sequence) {
      error.value = e.message;
      rows.value = [];
    }
  } finally {
    if (ticket === sequence) busy.value = false;
  }
}
function search() {
  query = { ...filters };
  page.value = 1;
  load();
}
function move(n) {
  page.value = n;
  load();
}
async function open(row, deleting) {
  if (opening.value) return;
  opening.value = true;
  error.value = "";
  try {
    remove.value = deleting;
    target.value = deleting
      ? row
      : await apiRequest("/admin/accounts/" + row.id);
  } catch (e) {
    error.value = e.message;
  } finally {
    opening.value = false;
  }
}
async function saved() {
  target.value = null;
  await load();
  emit("changed");
}
onMounted(load);
</script>
<template>
  <main class="accounts">
    <h1>账号管理</h1>
    <div class="cards">
      <div
        v-for="[key, label, icon] in [
          ['total', '账号总数', 'users'],
          ['students', '学生人数', 'graduation'],
          ['teachers', '教师人数', 'stethoscope'],
        ]"
        :key="key"
      >
        <GroupIcon :icon-key="icon" />
        <section>
          {{ label }}<b>{{ stats[key] ?? "—" }}</b>
        </section>
      </div>
    </div>
    <form class="filters" @submit.prevent="search">
      <label
        >角色<select v-model="filters.role">
          <option value="">全部角色</option>
          <option value="100">学生</option>
          <option value="200">教师</option>
        </select></label
      ><label
        >姓名<input
          v-model="filters.name"
          maxlength="64"
          placeholder="请输入姓名" /></label
      ><label
        >用户名<input
          v-model="filters.username"
          maxlength="64"
          placeholder="请输入用户名" /></label
      ><label
        >学号 / 工号<input
          v-model="filters.studyId"
          maxlength="64"
          placeholder="请输入编号" /></label
      ><button class="primary">查询</button
      ><button
        type="button"
        @click="
          Object.assign(filters, empty);
          search();
        "
      >
        重置
      </button>
    </form>
    <p v-if="error" role="alert">{{ error }}</p>
    <section class="account-list">
      <h2>账号列表</h2>
      <div class="table-scroll">
        <table>
          <thead>
            <tr>
              <th
                v-for="h in [
                  '姓名',
                  '角色',
                  '用户名',
                  '学号 / 工号',
                  '专业',
                  '联系电话',
                  '创建时间',
                  '操作',
                ]"
                :key="h"
              >
                {{ h }}
              </th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id">
              <td>
                <i>{{ row.name.slice(0, 1) }}</i
                >{{ row.name }}
              </td>
              <td>
                <span class="badge" :class="{ student: row.roleId === 100 }">{{
                  row.roleId === 100 ? "学生" : "教师"
                }}</span>
              </td>
              <td>{{ row.username }}</td>
              <td>{{ row.studyId || "—" }}</td>
              <td>{{ row.major || "—" }}</td>
              <td>{{ row.phone || "—" }}</td>
              <td>
                {{
                  row.createdAt ? clock.format(new Date(row.createdAt)) : "—"
                }}
              </td>
              <td>
                <button :disabled="opening || busy" @click="open(row, false)">
                  ✎ 修改</button
                ><button
                  class="delete"
                  :disabled="opening || busy"
                  @click="open(row, true)"
                >
                  删除
                </button>
              </td>
            </tr>
          </tbody>
        </table>
        <p v-if="!rows.length">
          {{ busy ? "正在加载…" : "暂无符合条件的账号" }}
        </p>
      </div>
      <footer>
        共{{ total }}条
        <div>
          <button :disabled="busy || page === 1" @click="move(page - 1)">
            ‹</button
          ><button
            v-for="n in numbers"
            :key="n"
            :class="{ primary: n === page }"
            @click="move(n)"
          >
            {{ n }}</button
          ><button :disabled="busy || page >= pages" @click="move(page + 1)">
            ›</button
          ><select v-model="size" aria-label="每页数量" @change="move(1)">
            <option v-for="n in [10, 20, 50]" :key="n" :value="n">
              {{ n }}条/页
            </option>
          </select>
        </div>
      </footer>
    </section>
    <AccountDialog
      v-if="target"
      :account="target"
      :remove="remove"
      @close="target = null"
      @saved="saved"
    />
  </main>
</template>
<style scoped>
.accounts {
  padding: 28px 1.6vw;
  min-width: 0;
}
.accounts h1 {
  font-size: 28px;
  margin: 0 0 18px 10px;
  color: #f6f3ff;
}
.cards {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 15px;
}
.cards > div,
.filters,
.account-list {
  background: linear-gradient(120deg, #151627, #101020);
  border: 1px solid #414055;
  border-radius: 10px;
}
.cards > div {
  display: flex;
  align-items: center;
  gap: 28px;
  padding: 16px 3vw;
  min-height: 99px;
}
.cards b {
  display: block;
  font-size: 30px;
}
.filters {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 16px;
  margin: 18px 0;
  flex-wrap: wrap;
}
.filters label {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: 1;
  white-space: nowrap;
}
.accounts input,
.accounts select,
.accounts button {
  font: inherit;
  color: inherit;
  background: #1c1c30;
  border: 1px solid #4d4c60;
  border-radius: 6px;
  padding: 6px 12px;
  min-height: 0;
}
.filters input,
.filters select {
  min-width: 76px;
  width: 100%;
  height: 38px;
}
.accounts button {
  cursor: pointer;
}
.accounts .primary {
  background: linear-gradient(#8741eb, #5c29bb);
}
.account-list {
  padding: 14px;
  display: flex;
  flex-direction: column;
  min-height: 62vh;
}
.account-list h2 {
  margin: 0 0 12px;
  font-size: 21px;
}
.table-scroll {
  overflow: auto;
}
.account-list table {
  width: 100%;
  border-collapse: collapse;
  text-align: left;
  white-space: nowrap;
  font-size: 15px;
}
.account-list th,
.account-list td {
  padding: 7px 10px;
  border-bottom: 1px solid #343348;
}
.account-list th {
  background: #202035;
}
.account-list i {
  display: inline-grid;
  place-items: center;
  width: 29px;
  height: 29px;
  background: linear-gradient(#9460c9, #57317f);
  border-radius: 50%;
  font-style: normal;
  margin-right: 12px;
}
.badge {
  background: #592770;
  color: #e0b8ef;
  padding: 2px 9px;
  border-radius: 4px;
}
.badge.student {
  background: #164a53;
  color: #b7e5e6;
}
.account-list td button {
  background: none;
  border: 0;
  color: #d6a4f6;
}
.account-list .delete {
  color: #ff837c;
}
.accounts footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: auto;
  padding-top: 18px;
}
.accounts footer div {
  display: flex;
  gap: 6px;
  align-items: center;
  flex-wrap: wrap;
}
.accounts footer select {
  width: auto;
}
.accounts [role="alert"] {
  color: #ffaaaa;
}
@media (max-width: 700px) {
  .cards > div {
    padding: 10px;
    gap: 4px;
    min-height: 75px;
  }
  .cards img {
    display: none;
  }
  .cards {
    gap: 6px;
  }
  .filters label {
    flex-basis: 43%;
  }
  .accounts footer {
    flex-wrap: wrap;
  }
  .accounts {
    padding: 16px 10px;
  }
}
</style>
