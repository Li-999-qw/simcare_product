<script setup>
import { onMounted, onUnmounted, ref } from "vue";
import { useRouter } from "vue-router";
import CaseModal from "./CaseModal.vue";
import TeacherFrame from "./TeacherFrame.vue";
import CaseImage from "./CaseImage.vue";
import { caseApi } from "./case-api";
import "./cases.css";
const router = useRouter(),
  keyword = ref(""),
  applied = ref(""),
  page = ref(1),
  size = ref(10),
  result = ref({
    items: [],
    total: 0,
    stats: { total: 0, published: 0, unpublished: 0 },
  }),
  loading = ref(false),
  busy = ref(false),
  error = ref(""),
  deleting = ref(null);
let sequence = 0;
async function load() {
  const seq = ++sequence;
  loading.value = true;
  error.value = "";
  try {
    const data = await caseApi(
      "?" +
        new URLSearchParams({
          keyword: applied.value,
          page: page.value,
          size: size.value,
        }),
    );
    if (seq !== sequence) return;
    if (!data.items.length && page.value > 1) {
      page.value--;
      return load();
    }
    result.value = data;
  } catch (e) {
    if (seq === sequence) error.value = e.message;
  } finally {
    if (seq === sequence) loading.value = false;
  }
}
function search(reset = false) {
  if (reset) keyword.value = "";
  applied.value = keyword.value;
  page.value = 1;
  load();
}
async function publish(item) {
  busy.value = true;
  error.value = "";
  try {
    await caseApi("/" + item.id + "/publication", {
      method: "PUT",
      body: { published: !item.published, version: item.version },
    });
    await load();
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
async function remove() {
  busy.value = true;
  try {
    await caseApi("/" + deleting.value.id, { method: "DELETE" });
    deleting.value = null;
    await load();
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
const date = (value) =>
  value
    ? new Date(value).toLocaleString("zh-CN", {
        timeZone: "Asia/Shanghai",
        year: "numeric",
        month: "2-digit",
        day: "2-digit",
        hour: "2-digit",
        minute: "2-digit",
        hour12: false,
      })
    : "—";
onMounted(load);
onUnmounted(() => sequence++);
</script>
<template>
  <TeacherFrame
    ><div class="teacher-breadcrumb">⌂ 教师工作台 / 案例管理</div>
    <div class="page-heading">
      <h1>案例管理</h1>
      <button
        class="purple-button"
        @click="router.push('/teacher/case-library/new')"
      >
        ＋ 新建案例
      </button>
    </div>
    <div class="case-stat-grid">
      <article
        v-for="(label, key) in {
          total: '案例总数',
          published: '已发布',
          unpublished: '未发布',
        }"
        :key="key"
      >
        <span class="case-stat-icon">{{
          key === "total" ? "⊞" : key === "published" ? "▱" : "▤"
        }}</span>
        <div>
          <span>{{ label }}</span
          ><strong>{{ result.stats[key] }}</strong>
        </div>
        <span class="stat-watermark">{{
          key === "published" ? "✓" : "▤"
        }}</span>
      </article>
    </div>
    <section class="case-table-panel">
      <form class="case-search" @submit.prevent="search()">
        <label for="case-search">案例名称</label
        ><input
          id="case-search"
          v-model="keyword"
          maxlength="200"
          placeholder="请输入案例名称"
        /><button :disabled="loading">查询</button
        ><button type="button" @click="search(true)">重置</button>
      </form>
      <p v-if="error" role="alert" class="case-error">
        {{ error }} <button @click="load">重试</button>
      </p>
      <p v-if="loading" role="status">正在加载案例…</p>
      <div class="case-table-scroll">
        <table>
          <thead>
            <tr>
              <th>案例封面</th>
              <th>案例名称</th>
              <th>案例简介</th>
              <th>创建时间</th>
              <th>修改时间</th>
              <th>发布</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="item in result.items" :key="item.id">
              <td>
                <div class="case-cover"><CaseImage :image="item.cover" /></div>
              </td>
              <td>
                <strong>{{ item.name }}</strong>
              </td>
              <td>
                <p class="case-overview">{{ item.overview }}</p>
              </td>
              <td class="case-time">
                <span
                  v-for="part in date(item.createdAt).split(' ')"
                  :key="part"
                  >{{ part }}</span
                >
              </td>
              <td class="case-time">
                <span
                  v-for="part in date(item.updatedAt).split(' ')"
                  :key="part"
                  >{{ part }}</span
                >
              </td>
              <td>
                <button
                  class="publication-switch"
                  :class="{ on: item.published }"
                  role="switch"
                  :aria-checked="!!item.published"
                  :aria-label="item.name + '发布状态'"
                  :disabled="busy"
                  @click="publish(item)"
                >
                  <i /></button
                ><small>{{ item.published ? "已发布" : "未发布" }}</small>
              </td>
              <td>
                <div class="case-actions">
                  <button
                    @click="router.push('/teacher/case-library/' + item.id)"
                  >
                    ♢ 编辑</button
                  ><button
                    @click="
                      router.push(
                        '/teacher/case-library/' + item.id + '?preview=1',
                      )
                    "
                  >
                    ◎ 预览</button
                  ><button class="danger" @click="deleting = item">
                    ♜ 删除
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
        <div
          v-if="!loading && !error && !result.items.length"
          class="case-empty"
        >
          暂无案例，点击“新建案例”开始编写
        </div>
      </div>
      <footer class="case-pagination">
        <span>共 {{ result.total }} 条</span>
        <div>
          <button
            :disabled="page <= 1 || loading"
            @click="
              page--;
              load();
            "
          >
            ‹</button
          ><span
            >{{ page }} /
            {{ Math.max(1, Math.ceil(result.total / size)) }}</span
          ><button
            :disabled="page * size >= result.total || loading"
            @click="
              page++;
              load();
            "
          >
            ›</button
          ><select
            v-model="size"
            aria-label="每页案例数"
            @change="
              page = 1;
              load();
            "
          >
            <option :value="10">10条/页</option>
            <option :value="20">20条/页</option>
            <option :value="50">50条/页</option>
          </select>
        </div>
      </footer>
    </section>
    <CaseModal
      v-if="deleting"
      label="删除案例"
      :busy="busy"
      @close="deleting = null"
    >
      <section class="case-confirm" aria-labelledby="delete-case-title">
        <h2 id="delete-case-title">删除案例</h2>
        <p>确认删除“{{ deleting.name }}”？</p>
        <p v-if="error" role="alert">{{ error }}</p>
        <footer>
          <button :disabled="busy" @click="deleting = null">取消</button
          ><button class="danger" :disabled="busy" @click="remove">
            {{ busy ? "删除中…" : "确认删除" }}
          </button>
        </footer>
      </section>
    </CaseModal></TeacherFrame
  >
</template>
