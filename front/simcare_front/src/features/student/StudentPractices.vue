<script setup>
import { computed, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { apiRequest } from "../../shared/api/auth-api";
import ExamIcon from "./ExamIcon.vue";
const router = useRouter(),
  items = ref([]),
  total = ref(0),
  page = ref(1),
  keyword = ref(""),
  loading = ref(false),
  error = ref(""),
  entering = ref(""),
  covers = ref({});
const pages = computed(() => Math.max(1, Math.ceil(total.value / 9)));
let sequence = 0;
async function load(next = 1) {
  const current = ++sequence;
  loading.value = true;
  error.value = "";
  try {
    const data = await apiRequest(
      `/student/practices?keyword=${encodeURIComponent(keyword.value.trim())}&page=${next}&size=9`,
    );
    if (current !== sequence) return;
    items.value = data.items;
    total.value = data.total;
    page.value = next;
    for (const item of data.items) {
      if (item.cover && !covers.value[item.id])
        apiRequest(`/student/practices/cases/${item.id}/cover`)
          .then((image) => {
            covers.value[item.id] = image;
          })
          .catch(() => {});
    }
  } catch (e) {
    if (current === sequence) error.value = e.message;
  } finally {
    if (current === sequence) loading.value = false;
  }
}
async function enter(item) {
  if (entering.value) return;
  entering.value = item.id;
  error.value = "";
  try {
    const session = await apiRequest(
      `/student/practices/cases/${item.id}/start`,
      { method: "POST" },
    );
    await router.push(
      `/student/practices/${session.sessionId}/practice/${session.caseId}`,
    );
  } catch (e) {
    error.value = e.message;
  } finally {
    entering.value = "";
  }
}
onMounted(() => load());
</script>
<template>
  <section class="my-practices" aria-labelledby="practice-title">
    <router-link class="breadcrumb" to="/student">首页</router-link
    ><span class="breadcrumb"> › 学习任务 › 我的练习</span>
    <div class="practice-heading">
      <div>
        <h1 id="practice-title">我的练习</h1>
      </div>
    </div>
    <form class="practice-search" @submit.prevent="load(1)">
      <label for="practice-keyword"><ExamIcon name="clipboard" />查找案例</label
      ><input
        id="practice-keyword"
        v-model="keyword"
        maxlength="100"
        placeholder="输入案例名称"
      /><button :disabled="loading">搜索</button
      ><button
        type="button"
        class="reset"
        @click="
          keyword = '';
          load(1);
        "
      >
        重置
      </button>
    </form>
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <div v-if="loading" class="empty" role="status">正在加载练习案例…</div>
    <div v-else-if="!items.length" class="empty">
      <ExamIcon name="clipboard" />
      <h2>暂无可练习的案例</h2>
      <p>加入教学组后，可在这里查看该组教师发布的案例。</p>
      <button @click="load(1)">刷新列表</button>
    </div>
    <div v-else class="practice-grid">
      <button
        v-for="item in items"
        :key="item.id"
        class="practice-card"
        :disabled="!!entering"
        @click="enter(item)"
      >
        <div class="cover">
          <img
            v-if="covers[item.id]"
            :src="covers[item.id]"
            :alt="item.name"
            loading="lazy"
          />
          <div v-else class="placeholder">
            <ExamIcon name="clipboard" /><span>临床案例练习</span>
          </div>
        </div>
        <div class="card-content">
          <span class="subject">{{ item.subject || "临床医学" }}</span>
          <h2>{{ item.name }}</h2>
          <p class="teacher">
            所属教师：{{ item.teacherName || "教学组教师" }}
          </p>
          <p class="overview">
            {{
              item.overview ||
              "通过模拟问诊、临床判断与诊疗处置，完成完整的临床思维训练。"
            }}
          </p>
          <div class="enter">
            <span>{{ entering === item.id ? "正在进入…" : "进入案例" }}</span
            ><span aria-hidden="true">→</span>
          </div>
        </div>
      </button>
    </div>
    <footer class="practice-pagination">
      <div>
        <button :disabled="loading || page <= 1" @click="load(page - 1)">
          上一页</button
        ><span>{{ page }} / {{ pages }}</span
        ><button :disabled="loading || page >= pages" @click="load(page + 1)">
          下一页
        </button>
      </div>
    </footer>
  </section>
</template>
<style scoped>
.my-practices {
  min-height: calc(100vh - 140px);
  padding: 30px 4vw 40px;
  background: linear-gradient(115deg, #e4f2ef, #f5f9f6);
  color: #203f43;
}
.breadcrumb {
  color: #688380;
  font-size: 14px;
  text-decoration: none;
}
.practice-heading {
  display: flex;
  justify-content: space-between;
  align-items: end;
  gap: 24px;
  margin: 18px 0;
}
.practice-heading h1 {
  font-size: 30px;
  margin: 8px 0 12px;
  color: #203f43;
}
.practice-search {
  display: flex;
  gap: 10px;
  align-items: center;
  margin-bottom: 25px;
}
.practice-search label {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  margin-right: 8px;
}
.practice-search svg {
  width: 20px;
  height: 20px;
}
.practice-search input {
  width: 320px;
  max-width: 45%;
  border: 1px solid #ccdfda;
  background: #ffffffda;
  border-radius: 10px;
  padding: 11px 15px;
  font: inherit;
  color: inherit;
}
.my-practices button {
  font: inherit;
  cursor: pointer;
}
.practice-search button,
.empty button,
.practice-pagination button {
  border: 1px solid #bdd6ce;
  border-radius: 9px;
  padding: 10px 20px;
  background: #fff;
  color: #386e66;
}
.practice-search button:not(.reset) {
  background: #438e7f;
  color: white;
  border-color: #438e7f;
}
.practice-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 300px));
  align-items: start;
  gap: 20px;
}
.practice-card {
  padding: 0;
  text-align: left;
  background: white;
  border: 1px solid #cbded9;
  border-radius: 16px;
  overflow: hidden;
  color: inherit;
  box-shadow: 0 14px 30px #234d4310;
  transition:
    transform 0.2s,
    box-shadow 0.2s;
}
.practice-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 18px 32px #234d4325;
  border-color: #69a697;
}
.practice-card:focus-visible {
  outline: 3px solid #438e7f;
  outline-offset: 4px;
}
.cover {
  aspect-ratio: 1.8;
  background: #deebe7;
  overflow: hidden;
}
.cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}
.placeholder {
  height: 100%;
  display: flex;
  flex-direction: column;
  gap: 14px;
  align-items: center;
  justify-content: center;
  color: #719c91;
  background: radial-gradient(ellipse at 60% 20%, #f4faf7, #dbece5);
}
.placeholder svg {
  width: 64px;
  height: 64px;
}
.card-content {
  padding: 16px 18px;
}
.subject {
  color: #397f73;
  font-weight: 600;
  font-size: 14px;
}
.card-content h2 {
  font-size: 18px;
  line-height: 1.45;
  margin: 8px 0;
  color: #1b3e43;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.teacher {
  font-size: 14px;
  color: #627e84;
  margin: 8px 0;
}
.overview {
  color: #78908f;
  font-size: 13px;
  line-height: 1.6;
  margin: 10px 0 14px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  min-height: 42px;
}
.enter {
  display: flex;
  align-items: center;
  justify-content: space-between;
  color: #32776b;
  font-weight: 600;
  padding-top: 10px;
  border-top: 1px solid #edf3f0;
}
.enter span:last-child {
  font-size: 29px;
  line-height: 1;
}
.practice-pagination {
  display: flex;
  justify-content: flex-end;
  align-items: center;
  gap: 15px;
  margin-top: 30px;
  color: #6b8582;
  font-size: 14px;
}
.practice-pagination div {
  display: flex;
  gap: 18px;
  align-items: center;
}
.my-practices button:disabled {
  cursor: default;
  opacity: 0.6;
}
.empty {
  padding: 80px 20px;
  text-align: center;
  background: #ffffffa0;
  border: 1px dashed #bdd6ce;
  border-radius: 20px;
  color: #6a8780;
}
.empty svg {
  width: 48px;
  height: 48px;
}
.error {
  color: #b23d49;
  background: #fff0f2;
  padding: 14px;
  border-radius: 10px;
}
@media (max-width: 1000px) {
  .practice-grid {
    grid-template-columns: repeat(auto-fill, minmax(240px, 300px));
  }
}
@media (max-width: 640px) {
  .practice-grid {
    grid-template-columns: minmax(0, 300px);
  }
  .practice-heading {
    display: block;
  }
  .practice-search {
    flex-wrap: wrap;
  }
  .practice-search label {
    width: 100%;
  }
  .practice-heading h1 {
    font-size: 30px;
  }
  .practice-search input {
    max-width: none;
    flex: 1;
    min-width: 120px;
  }
  .practice-pagination {
    flex-direction: column;
  }
  .my-practices {
    padding: 24px 5vw;
  }
}
</style>
