<script setup>
import CaseModal from "./CaseModal.vue";
import CaseIcon from "./CaseIcon.vue";
defineProps({
  busy: Boolean,
  result: { type: Object, default: null },
  error: { type: String, default: "" },
});
defineEmits(["close", "retry"]);
</script>
<template>
  <CaseModal label="实时评价" close-on-backdrop @close="$emit('close')">
    <section class="practice-evaluation">
      <header>
        <div>
          <h2><CaseIcon name="list" />实时评价</h2>
          <p>{{ result?.stage || "当前阶段" }}</p>
        </div>
      </header>
      <div v-if="busy" class="evaluation-state" role="status">
        <span class="evaluation-spinner"></span>
        <h3>正在逐项评价</h3>
        <p>正在核对对话、填写记录与已完成操作…</p>
      </div>
      <div v-else-if="error" class="evaluation-state" role="alert">
        <p>{{ error }}</p>
        <button @click="$emit('retry')">重新评价</button>
      </div>
      <template v-else-if="result">
        <div v-if="!result.items.length" class="evaluation-state">
          当前阶段尚未配置评分项。
        </div>
        <template v-else>
          <div class="evaluation-summary">
            <div>
              <small>当前阶段得分</small
              ><strong
                >{{ result.total }} <span>/ {{ result.maxTotal }}</span></strong
              >
            </div>
            <p>
              共
              {{ result.items.length }}
              个评分项
            </p>
          </div>
          <div class="evaluation-items">
            <article v-for="(item, index) in result.items" :key="item.id">
              <div class="evaluation-item-title">
                <div>
                  <small>{{ item.dimension }}</small>
                  <h3>{{ index + 1 }}. {{ item.name }}</h3>
                </div>
                <b
                  :class="{
                    full: Number(item.score) === Number(item.maxScore),
                  }"
                  >{{ item.score }} <span>/ {{ item.maxScore }}</span></b
                >
              </div>
              <p class="evaluation-reason">{{ item.reason }}</p>
            </article>
          </div>
        </template>
      </template>
      <footer><span>AI评价仅供参考</span></footer>
    </section>
  </CaseModal>
</template>
<style scoped>
.practice-evaluation {
  width: min(820px, calc(100vw - 32px));
  max-height: calc(100dvh - 48px);
  display: flex;
  flex-direction: column;
  background: #fff;
  border: 1px solid #dbe5ed;
  border-radius: 16px;
  color: #19304d;
  overflow: hidden;
  box-shadow: 0 20px 70px #0b223530;
}
header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 18px;
  border-bottom: 1px solid #e8eef3;
  flex-shrink: 0;
}
h2 {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 0;
  font-size: 20px;
}
h2 .case-icon {
  color: #3f8498;
  width: 22px;
  height: 22px;
}
header p {
  margin: 4px 0 0 30px;
  color: #8291a2;
  font-size: 12px;
}
.evaluation-close {
  display: grid;
  place-items: center;
  background: #f3f6f9;
  border: 0;
  border-radius: 8px;
  width: 30px;
  height: 30px;
  font-size: 22px;
  color: #78889b;
  cursor: pointer;
}
.evaluation-close:hover {
  background: #e7eef3;
  color: #254759;
}
.evaluation-summary {
  margin: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 18px;
  background: linear-gradient(100deg, #edf7f7, #f7fafc);
  border-bottom: 1px solid #dfecee;
  gap: 16px;
  flex-shrink: 0;
}
.evaluation-summary > div {
  display: flex;
  align-items: center;
  gap: 14px;
}
.evaluation-summary small {
  color: #526f7c;
  font-size: 13px;
}
.evaluation-summary strong {
  font-size: 24px;
  line-height: 1.2;
  color: #26717e;
  font-variant-numeric: tabular-nums;
}
.evaluation-summary strong span {
  font-size: 15px;
  font-weight: 500;
  color: #7a939c;
}
.evaluation-summary p {
  margin: 0;
  font-size: 12px;
  line-height: 1.45;
  color: #738996;
  text-align: right;
}
.evaluation-items {
  padding: 0 18px;
  min-height: 0;
  overflow: auto;
  flex: 1;
  scrollbar-gutter: stable;
}
.evaluation-items article {
  padding: 7px 0;
  margin: 0;
  border: 0;
  border-bottom: 1px solid #e6edf2;
}
.evaluation-items article:last-child {
  border-bottom: 0;
}
.evaluation-item-title {
  display: flex;
  justify-content: space-between;
  gap: 14px;
  align-items: center;
}
.evaluation-item-title > div {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}
.evaluation-item-title small {
  order: 2;
  background: #f0f5f8;
  color: #6f8494;
  border-radius: 4px;
  padding: 2px 6px;
  font-size: 11px;
}
.evaluation-item-title h3 {
  order: 1;
  margin: 0;
  font-size: 14px;
  line-height: 1.5;
  font-weight: 650;
}
.evaluation-item-title > b {
  white-space: nowrap;
  color: #a44457;
  font-size: 18px;
  line-height: 1.3;
  min-width: 66px;
  text-align: right;
  font-variant-numeric: tabular-nums;
}
.evaluation-item-title > b.full {
  color: #318778;
}
.evaluation-item-title > b span {
  font-size: 12px;
  font-weight: 400;
  color: #8a99a8;
}
.evaluation-reason {
  margin: 3px 0 0;
  font-size: 13px;
  line-height: 1.45;
  white-space: pre-wrap;
  color: #536779;
}
.evaluation-items summary {
  font-size: 12px;
  line-height: 1.5;
  color: #3c8395;
  cursor: pointer;
  width: fit-content;
}
.evaluation-evidence {
  background: #f5f8fa;
  padding: 8px 10px;
  margin-top: 6px;
  border-left: 2px solid #c4dde3;
  border-radius: 0 5px 5px 0;
  font-size: 12px;
}
.evaluation-evidence p {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  line-height: 1.45;
  margin: 4px 0 0;
}
.evaluation-no-evidence {
  color: #98a5b1;
  font-size: 12px;
}
.evaluation-state {
  padding: 42px 22px;
  text-align: center;
  color: #74869a;
}
.evaluation-state h3 {
  color: #28485c;
  font-size: 16px;
  margin: 12px 0 8px;
}
.evaluation-state p {
  font-size: 13px;
}
.evaluation-spinner {
  display: inline-block;
  width: 24px;
  height: 24px;
  border: 3px solid #dbeaed;
  border-top-color: #3f8498;
  border-radius: 50%;
  animation: spin 1s linear infinite;
}
@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}
button:disabled {
  opacity: 0.5;
  cursor: default;
}
footer {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  padding: 8px 18px;
  border-top: 1px solid #e8eef3;
  background: #fcfdfe;
  flex-shrink: 0;
}
footer span {
  font-size: 12px;
  color: #8c99a7;
}
footer button,
.evaluation-state button {
  padding: 8px 18px;
  background: #397f8f;
  color: #fff;
  border: 0;
  border-radius: 7px;
  cursor: pointer;
  font-size: 13px;
}
button:focus-visible,
summary:focus-visible {
  outline: 2px solid #5ba5b8;
  outline-offset: 3px;
}
@media (max-width: 600px) {
  header,
  footer {
    padding: 12px 16px;
  }
  .evaluation-summary {
    padding: 10px 16px;
    align-items: flex-start;
    flex-direction: column;
    gap: 6px;
  }
  .evaluation-summary p {
    text-align: left;
  }
  .evaluation-summary p br {
    display: none;
  }
  .evaluation-items {
    padding: 0 16px;
  }
  .evaluation-item-title {
    align-items: flex-start;
  }
  .evaluation-item-title > div {
    gap: 4px;
  }
  .evaluation-summary strong {
    font-size: 24px;
  }
}
</style>
