<script setup>
import ModelConfigPage from "./ModelConfigPage.vue";
import AccountPage from "./AccountPage.vue";
import { useRoute } from "vue-router";
const route = useRoute();
import { ref, computed, onMounted, watch } from "vue";
import router from "../../router";
import { apiRequest, currentUser, logout } from "../../shared/api/auth-api";
const labels = { PENDING: "待审核", APPROVED: "已通过", REJECTED: "已拒绝" };
const status = ref("PENDING"),
  keyword = ref(""),
  query = ref(""),
  page = ref(1),
  size = ref(10),
  rows = ref([]),
  total = ref(0),
  pending = ref(0),
  selected = ref(null),
  loading = ref(false),
  saving = ref(false),
  error = ref(""),
  menu = ref(false);
const pages = computed(() => Math.max(1, Math.ceil(total.value / size.value)));
let sequence = 0;
const date = new Intl.DateTimeFormat("sv-SE", {
  timeZone: "Asia/Shanghai",
  year: "numeric",
  month: "2-digit",
  day: "2-digit",
  hour: "2-digit",
  minute: "2-digit",
});
function time(v) {
  return date.format(new Date(v));
}
async function load() {
  const ticket = ++sequence;
  loading.value = true;
  error.value = "";
  rows.value = [];
  selected.value = null;
  try {
    const params = new URLSearchParams({
      status: status.value,
      keyword: query.value,
      page: page.value,
      size: size.value,
    });
    const result = await apiRequest("/admin/reviews?" + params);
    if (ticket !== sequence) return;
    total.value = result.total;
    pending.value = result.pending;
    if (page.value > pages.value) {
      page.value = pages.value;
      await load();
      return;
    }
    rows.value = result.items;
    selected.value = result.items[0] || null;
  } catch (e) {
    if (ticket === sequence) error.value = e.message;
  } finally {
    if (ticket === sequence) loading.value = false;
  }
}
function search() {
  query.value = keyword.value.trim();
  page.value = 1;
  load();
}
function tab(s) {
  status.value = s;
  search();
}
async function decide(s) {
  if (!selected.value || saving.value) return;
  saving.value = true;
  try {
    await apiRequest("/admin/reviews/" + selected.value.id + "/" + s, {
      method: "POST",
    });
    await load();
  } catch (e) {
    await load();
    error.value = e.message;
  } finally {
    saving.value = false;
  }
}
async function signOut() {
  try {
    await logout();
  } catch (e) {
    error.value = e.message;
  }
}
watch(currentUser, (u) => {
  if (!u || u.permissionId !== 300) router.replace("/");
});
onMounted(load);
</script>
<template>
  <div class="review">
    <header>
      <b><span>✚</span> 临床思维训练系统</b>
      <div>
        <button @click="menu = !menu">◉ 管理员 ﹀</button
        ><button v-if="menu" @click="signOut">退出登录</button>
      </div>
    </header>
    <div class="layout">
      <aside>
        <strong>管理员工作台</strong>
        <router-link
          to="/admin/reviews"
          class="admin-link"
          :class="{ nav: route.path === '/admin/reviews' }"
        >
          ♧ 注册审核 <em>{{ pending }}</em>
        </router-link>
        <router-link
          to="/admin/accounts"
          class="admin-link"
          :class="{ nav: route.path === '/admin/accounts' }"
          >♧ 账号管理</router-link
        >
      <router-link to="/admin/model-config" class="admin-link" :class="{nav: route.path === '/admin/model-config'}">⚙ 模型配置</router-link></aside>
      <AccountPage v-if="route.path === '/admin/accounts'" @changed="load" />
      <ModelConfigPage v-else-if="route.path === '/admin/model-config'" />
      <main v-else>
        <h1>教师注册审核</h1>
        <p v-if="error" role="alert">{{ error }}</p>
        <div class="panels">
          <section class="list">
            <nav>
              <button
                v-for="(label, key) in labels"
                :key="key"
                :class="{ active: key === status }"
                :disabled="saving"
                @click="tab(key)"
              >
                {{ label }}
                <template v-if="key === 'PENDING'">{{ pending }}</template>
              </button>
            </nav>
            <form @submit.prevent="search">
              <input
                v-model="keyword"
                aria-label="查询申请"
                maxlength="128"
                placeholder="姓名 / 用户名 / 工号"
              /><button class="purple" :disabled="saving">查询</button>
            </form>
            <div class="scroll">
              <table>
                <thead>
                  <tr>
                    <th>姓名</th>
                    <th>用户名</th>
                    <th>工号</th>
                    <th>申请时间</th>
                  </tr>
                </thead>
                <tbody>
                  <tr
                    v-for="u in rows"
                    :key="u.id"
                    :class="{ chosen: selected?.id === u.id }"
                    @click="!saving && (selected = u)"
                  >
                    <td>
                      <button :disabled="saving" @click.stop="selected = u">
                        <i>{{ u.name.slice(0, 1) }}</i
                        >{{ u.name }}
                      </button>
                    </td>
                    <td>{{ u.username }}</td>
                    <td>{{ u.staff || "—" }}</td>
                    <td>{{ time(u.created).slice(5) }}</td>
                  </tr>
                </tbody>
              </table>
              <p v-if="!rows.length">
                {{ loading ? "正在加载…" : "暂无符合条件的申请" }}
              </p>
            </div>
            <footer>
              共{{ total }}条
              <div>
                <button
                  :disabled="page <= 1 || saving"
                  @click="
                    page--;
                    load();
                  "
                >
                  ‹
                </button>
                <span class="page-count">{{ page }} / {{ pages }}</span>
                <button
                  :disabled="page >= pages || saving"
                  @click="
                    page++;
                    load();
                  "
                >
                  ›
                </button>
                <select
                  v-model="size"
                  :disabled="saving"
                  aria-label="每页数量"
                  @change="
                    page = 1;
                    load();
                  "
                >
                  <option v-for="n in [10, 20, 50]" :key="n" :value="n">
                    {{ n }}条/页
                  </option>
                </select>
              </div>
            </footer>
          </section>
          <section class="detail">
            <h2>
              申请详情 <small v-if="selected">● {{ labels[status] }}</small>
            </h2>
            <template v-if="selected"
              ><div class="identity">
                <i>{{ selected.name.slice(0, 1) }}</i
                ><b>{{ selected.name }}</b
                ><em>教师</em>
              </div>
              <dl>
                <template
                  v-for="[label, value] in [
                    ['用户名', selected.username],
                    ['工号', selected.staff],
                    ['专业', selected.major],
                    ['联系电话', selected.phone],
                    ['申请时间', time(selected.created)],
                    ['备注', selected.note],
                  ]"
                  :key="label"
                  ><dt>{{ label }}</dt>
                  <dd>{{ value || "—" }}</dd></template
                >
              </dl>
              <footer v-if="status === 'PENDING'">
                <button
                  class="approve"
                  :disabled="saving"
                  @click="decide('APPROVED')"
                >
                  ✓ 通过</button
                ><button
                  class="reject"
                  :disabled="saving"
                  @click="decide('REJECTED')"
                >
                  × 拒绝
                </button>
              </footer></template
            >
            <p v-else>暂无申请详情</p>
          </section>
        </div>
      </main>
    </div>
  </div>
</template>
<style scoped>
.admin-link {
  display: flex;
  align-items: center;
  gap: 8px;
  color: inherit;
  text-decoration: none;
  text-align: left;
  padding: 9px 14px;
  margin-top: 6px;
}
.review {
  min-height: 100dvh;
  background: #090919;
  color: #efedf8;
  font:
    16px/1.5 "Microsoft YaHei",
    sans-serif;
}
.review * {
  box-sizing: border-box;
}
.review header,
.review footer,
.review h2,
.identity,
.review form {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.review header {
  height: 6.8vh;
  min-height: 58px;
  padding: 0 2.5%;
  background: #101022;
  border-bottom: 1px solid #28263c;
}
.review header b {
  font-size: 20px;
}
.review header span {
  color: #bd7aff;
  padding-right: 18px;
  border-right: 1px solid #a79eaf;
  margin-right: 14px;
}
.review button,
.review select,
.review input {
  font: inherit;
  color: inherit;
  background: #181829;
  border: 1px solid #414057;
  border-radius: 7px;
  min-height: 0;
  padding: 6px 14px;
}
.review button {
  cursor: pointer;
}
.review button:disabled {
  opacity: 0.5;
}
.layout {
  display: grid;
  grid-template-columns: 13% 1fr;
}
.review aside {
  background: #101026;
  border-right: 1px solid #242238;
  padding: 26px 12px;
  min-height: 93.2vh;
}
.review aside strong {
  display: block;
  margin: 0 12px 22px;
}
.nav,
.purple {
  background: linear-gradient(#7945db, #5728ba) !important;
}
.nav {
  padding: 9px 14px;
  border-radius: 7px;
  text-align: center;
}
.review em {
  font-size: 13px;
  font-style: normal;
  padding: 2px 8px;
  background: #8f65d83b;
  border-radius: 5px;
}
.review main {
  padding: 2.6vh 1.7vw 3vh;
  min-width: 0;
}
.review h1 {
  font-size: 28px;
  margin: 0 0 2vh 18px;
  color: #fff;
}
.panels {
  display: grid;
  grid-template-columns: minmax(0, 59fr) minmax(0, 41fr);
  gap: 1.2vw;
}
.panels section {
  height: 77vh;
  min-height: 420px;
  display: flex;
  flex-direction: column;
  border-radius: 11px;
  border: 1px solid #3a394f;
  background: linear-gradient(140deg, #101020, #101022);
  padding: 0 18px;
}
.review nav,
.review h2 {
  border-bottom: 1px solid #403c50;
  margin: 0;
  min-height: 58px;
}
.review nav {
  display: flex;
  align-items: stretch;
}
.review nav button {
  border: 0;
  background: none;
  border-radius: 0;
  padding: 0 16px;
}
.review nav .active {
  color: #c58aff;
  border-bottom: 3px solid #ae6af4;
}
.review form {
  gap: 16px;
  margin: 18px 0;
}
.review input {
  flex: 1;
  min-width: 0;
  height: 38px;
}
.scroll {
  overflow: auto;
  flex: 1;
}
.review table {
  width: 100%;
  border-collapse: collapse;
  text-align: left;
  font-size: 14px;
}
.review th,
.review td {
  padding: 9px 6px;
}
.review th {
  background: #1d1d30;
}
.review td {
  border-bottom: 1px solid #353247;
}
.review td button {
  background: none;
  border: 0;
  padding: 0;
}
.review tbody tr {
  cursor: pointer;
}
.review tr.chosen {
  background: #392056;
}
.review i {
  display: inline-grid;
  place-items: center;
  width: 30px;
  height: 30px;
  background: linear-gradient(130deg, #9c65cf, #55327f);
  border-radius: 50%;
  font-style: normal;
  margin-right: 10px;
}
.review footer {
  padding: 16px 0;
  margin-top: auto;
  border-top: 1px solid #373449;
}
.page-count {
  white-space: nowrap;
  flex: none;
  font-variant-numeric: tabular-nums;
}
.review footer select {
  width: auto;
  flex: none;
}
.review footer div {
  display: flex;
  align-items: center;
  gap: 8px;
}
.review h2 {
  font-size: 23px;
}
.review small {
  color: #e7b95c;
  font-size: 15px;
}
.identity {
  justify-content: flex-start;
  gap: 12px;
  margin: 22px 8px;
}
.identity i {
  width: 54px;
  height: 54px;
  font-size: 24px;
}
.identity b {
  font-size: 21px;
}
.review dl {
  display: grid;
  grid-template-columns: 28% 1fr;
  gap: 16px 5px;
  margin: 0 10px;
  overflow: auto;
}
.review dd {
  margin: 0;
  overflow-wrap: anywhere;
}
.detail footer {
  justify-content: flex-end;
  gap: 15px;
}
.detail footer button {
  min-width: 100px;
}
.review .approve {
  background: #008c76;
}
.review .reject {
  border-color: #d75f5a;
  color: #ff7971;
}
.review p {
  color: #aaa3bf;
}
.review [role="alert"] {
  color: #ffaca6;
}
@media (max-width: 850px) {
  .layout {
    display: block;
  }
  .review aside {
    min-height: 0;
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 8px;
  }
  .review aside strong {
    margin: 0;
  }
  .panels {
    grid-template-columns: 1fr;
  }
  .panels section {
    height: auto;
    min-height: 320px;
  }
  .scroll {
    max-height: 440px;
  }
  .review main {
    padding: 16px 10px;
  }
  .review footer div {
    gap: 4px;
  }
}
</style>
