<script setup>
import { ref, computed, onMounted } from "vue";
import { useRoute } from "vue-router";
import { apiRequest } from "../../shared/api/auth-api";
import { batches, recordTime, readable } from "./exam-records";
import ExamIcon from "../student/ExamIcon.vue";
import "./exam-results.css";
const route = useRoute(),
  data = ref(null),
  error = ref(""),
  loading = ref(true);
const stage = computed(() =>
  data.value?.feedback?.stages.find(
    (s) => String(s.index) === String(route.query.stage),
  ),
);
const records = computed(() =>
  batches(stage.value?.answers || []).filter(
    (b) => !route.query.batch || b.id === route.query.batch,
  ),
);
onMounted(async () => {
  try {
    data.value = await apiRequest(`/exam-results/${route.params.id}`);
  } catch (e) {
    error.value = e.message;
  } finally {
    loading.value = false;
  }
});
function close() {
  window.close();
}
</script>
<template>
  <main class="results-shell examination-window">
    <section class="results-page">
      <header class="results-heading">
        <div>
          <p>考试过程 / {{ stage?.name || "查体记录" }}</p>
          <h1>体格检查结果</h1>
          <span v-if="data"
            >{{ data.student.studentName }} · {{ data.student.studyId }} ·
            {{ data.student.name }}</span
          >
        </div>
        <button @click="close">关闭窗口</button>
      </header>
      <p v-if="error" class="results-error" role="alert">{{ error }}</p>
      <p v-else-if="loading" class="results-panel results-empty">
        正在读取查体记录…
      </p>
      <template v-else
        ><p v-if="!records.length" class="results-panel results-empty">
          未找到该阶段的查体记录。
        </p>
        <section
          v-for="batch in records"
          :key="batch.id"
          class="examination-sheet"
        >
          <header>
            <span class="examination-symbol"><ExamIcon name="check" /></span>
            <div>
              <h2>第 {{ batch.id }} 次查体</h2>
              <p>
                {{ recordTime(batch.time) }} · {{ batch.items.length }} 项检查
              </p>
            </div>
            <span class="confirmed">已确认查体</span>
          </header>
          <dl>
            <div v-for="a in batch.items" :key="a.id">
              <dt>
                <small>{{
                  [a.content?.category, a.content?.section]
                    .filter(Boolean)
                    .join(" / ")
                }}</small
                >{{ a.content?.name || a.source }}
              </dt>
              <dd>{{ readable(a.content?.value) || "未记录结果" }}</dd>
            </div>
          </dl>
          <footer>
            共 {{ batch.items.length }} 项检查结果 · 展示本次考试保存的查体记录
          </footer>
        </section></template
      >
    </section>
  </main>
</template>
<style scoped>
.examination-window {
  min-height: 100vh;
  background: #0b1724;
  padding: 36px;
  box-sizing: border-box;
}
.examination-window .results-page {
  max-width: 1200px;
}
.examination-window h1 {
  font-size: 28px;
  margin: 12px 0;
}
.examination-sheet {
  border: 1px solid #33495e;
  border-radius: 18px;
  background: #162637;
  margin: 24px 0;
  overflow: hidden;
}
.examination-sheet > header {
  display: flex;
  gap: 16px;
  align-items: center;
  padding: 24px;
  background: linear-gradient(120deg, #1c3b43, #1b2a40);
}
.examination-symbol {
  display: grid;
  place-items: center;
  width: 48px;
  height: 48px;
  border-radius: 14px;
  background: #69c9b221;
  color: #83d6be;
}
.examination-sheet h2 {
  margin: 0;
  font-size: 20px;
}
.examination-sheet header p {
  font-size: 13px;
  color: #9bafc6;
  margin: 8px 0 0;
}
.confirmed {
  margin-left: auto;
  padding: 6px 12px;
  background: #7ccbb51a;
  border-radius: 20px;
  color: #8cd8bf;
  font-size: 12px;
}
.examination-sheet dl {
  margin: 0;
  padding: 0 24px;
}
.examination-sheet dl > div {
  display: grid;
  grid-template-columns: minmax(200px, 1fr) 2fr;
  gap: 24px;
  padding: 20px 12px;
  border-bottom: 1px solid #2f4357;
  align-items: center;
}
.examination-sheet dt {
  font-size: 15px;
  color: #e0e8f4;
  font-weight: 600;
}
.examination-sheet dt small {
  display: block;
  font-size: 11px;
  font-weight: 400;
  color: #8ea5bf;
  margin-bottom: 6px;
}
.examination-sheet dd {
  margin: 0;
  white-space: pre-wrap;
  line-height: 1.8;
  color: #9bdeca;
  font-size: 15px;
  overflow-wrap: anywhere;
}
.examination-sheet footer {
  padding: 18px 36px;
  color: #8fa5bf;
  font-size: 12px;
  background: #102031;
}
@media (max-width: 650px) {
  .examination-window {
    padding: 16px;
  }
  .examination-sheet dl > div {
    grid-template-columns: 1fr;
    gap: 12px;
  }
}
</style>
