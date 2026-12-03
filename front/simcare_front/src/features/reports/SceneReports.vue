<script setup>
import { computed, ref } from "vue";
import CaseModal from "../cases/CaseModal.vue";
const pendingDelete = ref(null);
import ReportPreview from "./ReportPreview.vue";
defineProps({ patient: { type: Object, required: true } });
const previewIndex = ref(null);
import CaseIcon from "../cases/CaseIcon.vue";
const reports = defineModel({ type: Array, default: () => [] });
const emit = defineEmits(["open"]);
const tab = ref("check");
const kinds = { check: "检查报告", test: "检验报告" };
const visible = computed(() =>
  reports.value
    .map((report, index) => ({ report, index }))
    .filter((item) => item.report.kind === tab.value),
);
function remove(index) {
  pendingDelete.value = reports.value[index];
}
function confirmDelete() {
  reports.value = reports.value.filter(
    (report) => report !== pendingDelete.value,
  );
  pendingDelete.value = null;
}
</script>
<template>
  <section class="author-panel scene-reports">
    <header>
      <div>
        <h2><CaseIcon name="document" />本场景检查与检验</h2>
        <small>管理当前场景报告 · 随案例一起保存</small>
      </div>
      <button
        type="button"
        class="teal-button"
        @click="emit('open', null, tab, 'edit')"
      >
        ＋ 添加{{ kinds[tab] }}
      </button>
    </header>
    <nav aria-label="报告类型">
      <button
        v-for="(label, key) in kinds"
        :key="key"
        type="button"
        :class="{ active: tab === key }"
        @click="tab = key"
      >
        {{ label }}
        <span>{{ reports.filter((r) => r.kind === key).length }}</span>
      </button>
    </nav>
    <div class="report-table-wrap">
      <table v-if="visible.length">
        <thead>
          <tr>
            <th>报告标题</th>
            <th>科室</th>
            <th>{{ tab === "check" ? "检查项" : "检验名称" }}</th>
            <th>{{ tab === "check" ? "检查日期" : "检验日期" }}</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="item in visible" :key="item.index">
            <td>
              <div class="report-title">
                <span class="report-icon"
                  ><CaseIcon :name="tab === 'check' ? 'image' : 'document'"
                /></span>
                <div>
                  <strong>{{ item.report.title }}</strong>
                </div>
              </div>
            </td>
            <td>{{ item.report.department || "—" }}</td>
            <td>{{ item.report.exam || item.report.subtitle || "—" }}</td>
            <td>{{ item.report.date || "—" }}</td>
            <td>
              <div class="report-actions">
                <button
                  type="button"
                  @click="emit('open', item.index, tab, 'edit')"
                >
                  编辑</button
                ><button type="button" @click="previewIndex = item.index">
                  预览
                </button>
                <button
                  type="button"
                  class="remove"
                  @click="remove(item.index)"
                >
                  删除
                </button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
      <div v-else class="report-empty">
        <CaseIcon :name="tab === 'check' ? 'image' : 'document'" />
        <p>尚未添加{{ kinds[tab] }}</p>
        <small>点击右上角按钮，在独立页面编辑报告</small>
      </div>
    </div>
  </section>
  <ReportPreview
    v-if="previewIndex !== null"
    :report="reports[previewIndex]"
    :patient="patient"
    @close="previewIndex = null"
    @pacs="emit('open', previewIndex, 'check', 'pacs')"
  />
  <CaseModal
    v-if="pendingDelete"
    label="确认删除报告"
    @close="pendingDelete = null"
  >
    <section class="report-delete-dialog">
      <button
        type="button"
        class="delete-close"
        aria-label="关闭删除确认"
        @click="pendingDelete = null"
      >
        <svg
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          stroke-width="1.6"
          stroke-linecap="round"
          aria-hidden="true"
        >
          <path d="m6 6 12 12M18 6 6 18" />
        </svg>
      </button>
      <div class="delete-content">
        <div class="delete-symbol" aria-hidden="true">
          <svg
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="1.7"
            stroke-linecap="round"
            stroke-linejoin="round"
          >
            <path d="M3 6h18M9 6V3h6v3M5 6l1 15h12l1-15M10 10v7M14 10v7" />
          </svg>
        </div>
        <div class="delete-message">
          <h2>删除此报告？</h2>
          <p>{{ pendingDelete.title }}</p>
        </div>
      </div>
      <footer>
        <button type="button" autofocus @click="pendingDelete = null">
          取消</button
        ><button type="button" class="delete-confirm" @click="confirmDelete">
          删除
        </button>
      </footer>
    </section>
  </CaseModal>
</template>
<style scoped>
.scene-reports {
  margin-top: 16px;
}
.scene-reports header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
}
.scene-reports h2 {
  margin: 0 0 7px;
  font-size: 19px;
}
.scene-reports small {
  color: #8292a5;
  font-size: 12px;
}
.scene-reports nav {
  display: flex;
  gap: 20px;
  margin-top: 20px;
  border-bottom: 1px solid #dfe8ef;
}
.scene-reports nav button {
  border: 0;
  border-bottom: 3px solid transparent;
  border-radius: 0;
  background: transparent;
  padding: 10px 12px;
  color: #71849a;
  font-size: 14px;
}
.scene-reports nav button.active {
  border-color: #328a99;
  color: #287f91;
}
.scene-reports nav span {
  border-radius: 10px;
  background: #eaf1f5;
  padding: 2px 7px;
  margin-left: 5px;
  font-size: 12px;
}
.report-table-wrap {
  overflow: auto;
  margin-top: 16px;
}
.scene-reports table {
  width: 100%;
  border-collapse: collapse;
  text-align: left;
  font-size: 13px;
}
.scene-reports th {
  background: #f1f6fa;
  color: #71849a;
  font-weight: 500;
  padding: 9px 12px;
  white-space: nowrap;
}
.scene-reports td {
  padding: 9px 12px;
  border-bottom: 1px solid #e7edf3;
  white-space: nowrap;
}
.scene-reports tbody tr:hover {
  background: #f6fbfc;
}
.report-title {
  display: flex;
  align-items: center;
  gap: 11px;
}
.report-title strong {
  display: block;
  font-size: 14px;
  font-weight: 600;
}
.report-title small {
  display: block;
  margin-top: 5px;
}
.report-icon {
  display: grid;
  place-items: center;
  background: #eaf5f6;
  color: #398b98;
  border-radius: 10px;
  width: 30px;
  height: 30px;
}
.report-count {
  color: #7e91a5;
}
.report-actions {
  display: flex;
  gap: 8px;
}
.report-actions button {
  padding: 5px 10px;
  border: 1px solid #c9e1e6;
  border-radius: 7px;
  background: #f0f8fa;
  color: #398392;
  font-size: 13px;
  white-space: nowrap;
}
.report-actions button.remove {
  color: #be656b;
  border-color: #efcfd2;
  background: #fff5f5;
}
.report-actions button:disabled {
  color: #bac4cd;
}
.report-empty {
  text-align: center;
  padding: 35px;
  color: #90a3b5;
}
.report-empty svg {
  width: 32px;
  height: 32px;
}
.report-empty p {
  margin: 10px 0;
}
.scene-reports header > .teal-button {
  font-size: 14px;
  padding: 9px 15px;
}
@media (max-width: 700px) {
  .scene-reports header {
    align-items: flex-start;
    flex-direction: column;
  }
}

.report-delete-dialog {
  position: relative;
  width: min(480px, calc(100vw - 40px));
  box-sizing: border-box;
  overflow: hidden;
  background: #fff;
  border: 1px solid #d5dee7;
  border-radius: 16px;
  color: #203448;
  box-shadow: 0 18px 60px #102f4026;
}
.delete-content {
  display: flex;
  align-items: center;
  gap: 17px;
  min-height: 132px;
  padding: 30px 46px 30px 29px;
  box-sizing: border-box;
}
.delete-message {
  min-width: 0;
}
.delete-symbol {
  flex-shrink: 0;
  display: grid;
  place-items: center;
  width: 54px;
  height: 54px;
  border-radius: 16px;
  background: #fff0f0;
  color: #bf5360;
}
.delete-symbol svg {
  width: 29px;
  height: 29px;
}
.report-delete-dialog h2 {
  font-size: 21px;
  line-height: 1.4;
  margin: 0 0 8px;
}
.report-delete-dialog p {
  font-size: 15px;
  line-height: 1.7;
  margin: 0;
  color: #788797;
  overflow-wrap: anywhere;
}
.report-delete-dialog footer {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  padding: 19px 24px 20px;
  border-top: 1px solid #e8edf2;
}
.report-delete-dialog footer button {
  min-width: 92px;
  height: 36px;
  padding: 6px 18px;
  border: 1px solid #d7e1e9;
  border-radius: 9px;
  background: #fff;
  color: #526879;
  cursor: pointer;
  font: inherit;
  font-size: 14px;
}
.report-delete-dialog button:hover {
  background: #f1f6f9;
}
.report-delete-dialog button.delete-confirm {
  background: #bc4653;
  border-color: #bc4653;
  color: white;
}
.report-delete-dialog .delete-close {
  position: absolute;
  top: 12px;
  right: 16px;
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  padding: 4px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: #8b98a9;
  cursor: pointer;
}
.delete-close svg {
  width: 24px;
  height: 24px;
}
@media (max-width: 480px) {
  .delete-content {
    padding: 30px 22px 26px;
    gap: 16px;
  }
  .report-delete-dialog h2 {
    font-size: 21px;
  }
  .report-delete-dialog footer {
    padding: 18px 24px;
  }
}
.report-delete-dialog button.delete-confirm:hover {
  background: #a83f4e;
}
.report-delete-dialog button:focus-visible {
  outline: 2px solid #36899a;
  outline-offset: 3px;
}
</style>
