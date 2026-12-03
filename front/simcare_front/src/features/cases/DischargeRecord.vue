<script setup>
import { ref, computed } from "vue";
import CaseIcon from "./CaseIcon.vue";
import CaseModal from "./CaseModal.vue";
import PracticeOrders from "./PracticeOrders.vue";
const notes = defineModel("notes", { type: Object, required: true });
const model = defineModel({ type: Object, required: true });
const orders = defineModel("orders", { type: Array, required: true });
const props = defineProps({
  priorOrders: { type: Array, default: () => [] },
  patient: { type: Object, default: () => ({}) },
});
const tab = ref("出院用药"),
  preview = ref(false);
const tabs = {
  出院用药: "pill",
  随访计划: "list",
  健康教育: "heart",
};
const education = {
  diet: "饮食指导",
  activity: "活动与康复",
  monitoring: "居家监测",
  care: "疾病相关注意事项",
  warning: "异常症状与就医指引",
};
const hints = {
  diet: "根据病情填写饮食建议",
  activity: "填写活动范围、康复安排及限制",
  monitoring: "填写需监测的指标、频率与记录方式",
  care: "填写护理、依从性等注意事项",
  warning: "填写需提前复诊或立即急诊的症状及对应行动",
};
function setNote(key, value) {
  notes.value = { ...notes.value, [key]: value };
}
function remove(key, id) {
  model.value = {
    ...model.value,
    [key]: model.value[key].filter((r) => r.id !== id),
  };
}
const followupForm = ref(null);
const followupError = ref("");
const followupFields = {
  time: "复诊时间",
  department: "复诊科室／地点",
  tests: "复查项目",
  purpose: "随访目的",
  pending: "待回报检查",
  owner: "跟进人员及结果获取方式",
};
function openFollowup() {
  followupError.value = "";
  followupForm.value = {
    id: window.crypto.randomUUID(),
    time: "",
    department: "",
    tests: "",
    purpose: "",
    pending: "",
    owner: "",
  };
}
function saveFollowup() {
  const row = Object.fromEntries(
    Object.entries(followupForm.value).map(([key, value]) => [
      key,
      value.trim(),
    ]),
  );
  if (!row.time || !row.department) {
    followupError.value = "请填写复诊时间和科室／地点";
    return;
  }
  if (row.pending && !row.owner) {
    followupError.value = "请填写待回报检查的跟进人员及结果获取方式";
    return;
  }
  if (model.value.followups.length >= 20) {
    followupError.value = "最多添加20条随访计划";
    return;
  }
  model.value = { ...model.value, followups: [...model.value.followups, row] };
  followupForm.value = null;
}
const candidates = computed(() =>
  props.priorOrders.filter((r) => r.kind === "药物医嘱" && !r.isDelete),
);
function importMedicine(r) {
  orders.value = [
    ...orders.value,
    {
      ...r,
      id: window.crypto.randomUUID(),
      reconciliation: "继续",
      sourceId: r.id,
    },
  ];
}
const previewMedicines = computed(() =>
  orders.value.filter((r) => !r.isDelete),
);
</script>
<template>
  <div class="discharge-panel">
    <section class="practice-card discharge-condition">
      <header>
        <h3><CaseIcon name="clipboard" />出院情况</h3>
        <button @click="preview = true">出院小结预览</button>
      </header>
      <textarea
        aria-label="出院情况"
        :value="notes.dischargeCondition"
        maxlength="8000"
        placeholder="记录当前症状、重要体征、恢复情况、遗留问题及出院安排依据"
        @input="setNote('dischargeCondition', $event.target.value)"
      />
    </section>
    <nav class="discharge-tabs">
      <button
        v-for="(icon, name) in tabs"
        :key="name"
        :class="{ active: tab === name }"
        @click="tab = name"
      >
        <CaseIcon :name="icon" />{{ name }}
      </button>
    </nav>
    <div class="discharge-body">
      <template v-if="tab === '出院用药'"
        ><section v-if="candidates.length" class="practice-card">
          <h3>既往药物核对</h3>
          <p class="discharge-hint">按需选择，住院医嘱不会自动成为出院处方。</p>
          <div v-for="r in candidates" :key="r.id" class="discharge-candidate">
            <span
              >{{ r.name }} · {{ r.dose }}{{ r.unit }} · {{ r.frequency }}</span
            ><button
              :disabled="orders.some((o) => o.sourceId === r.id && !o.isDelete)"
              @click="importMedicine(r)"
            >
              选择
            </button>
          </div>
        </section>
        <PracticeOrders v-model="orders" discharge
      /></template>
      <section
        v-else-if="tab === '随访计划'"
        class="practice-card followup-panel"
      >
        <header>
          <h3>
            <CaseIcon name="list" />随访计划
            <small>{{ model.followups.length }}</small>
          </h3>
          <button
            class="followup-add"
            :disabled="model.followups.length >= 20"
            @click="openFollowup"
          >
            ＋ 添加随访
          </button>
        </header>
        <div class="followup-table-scroll">
          <table class="followup-table">
            <thead>
              <tr>
                <th>复诊时间</th>
                <th>科室／地点</th>
                <th>复查项目／目的</th>
                <th>待回报检查／跟进</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="r in model.followups" :key="r.id">
                <td>
                  <span class="followup-time">{{ r.time }}</span>
                </td>
                <td>{{ r.department }}</td>
                <td>
                  <b>{{ r.tests || "—" }}</b
                  ><small v-if="r.purpose">{{ r.purpose }}</small>
                </td>
                <td>
                  <b>{{ r.pending || "—" }}</b
                  ><small v-if="r.owner">{{ r.owner }}</small>
                </td>
                <td>
                  <button
                    class="followup-delete"
                    :aria-label="'删除随访：' + r.time + ' ' + r.department"
                    @click="remove('followups', r.id)"
                  >
                    删除
                  </button>
                </td>
              </tr>
              <tr v-if="!model.followups.length">
                <td colspan="5" class="followup-empty">
                  <CaseIcon name="list" />
                  <p>暂无随访计划</p>
                  <small>点击右上方“添加随访”，安排复诊和结果跟进</small>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>
      <section v-else class="discharge-education">
        <label
          v-for="(label, key) in education"
          :key="key"
          class="practice-card"
          :class="{ 'discharge-warning': key === 'warning' }"
          ><h3>
            <CaseIcon :name="key === 'warning' ? 'warning' : 'clipboard'" />{{
              label
            }}
          </h3>
          <textarea
            :aria-label="label"
            :value="notes[key]"
            maxlength="8000"
            :placeholder="hints[key]"
            @input="setNote(key, $event.target.value)"
          />
        </label>
      </section>
    </div>
  </div>
  <CaseModal
    v-if="followupForm"
    label="添加随访"
    close-on-backdrop
    @close="followupForm = null"
    ><form class="followup-dialog" @submit.prevent="saveFollowup">
      <header>
        <h2>添加随访</h2>
      </header>
      <p class="discharge-hint">明确复诊安排，及时跟进尚未回报的检查。</p>
      <div class="discharge-grid">
        <label v-for="(label, key) in followupFields" :key="key"
          >{{ label
          }}<span
            v-if="key === 'time' || key === 'department'"
            class="followup-required"
          >
            *</span
          ><input
            v-model="followupForm[key]"
            :type="key === 'time' ? 'date' : 'text'"
            :aria-label="label"
            maxlength="1000"
            :required="key === 'time' || key === 'department'"
            :placeholder="key === 'time' ? '请选择复诊日期' : '填写' + label"
        /></label>
      </div>
      <p v-if="followupError" class="followup-error" role="alert">
        {{ followupError }}
      </p>
      <footer>
        <button type="button" @click="followupForm = null">取消</button
        ><button type="submit" class="followup-add">确定添加</button>
      </footer>
    </form></CaseModal
  >
  <CaseModal
    v-if="preview"
    label="出院小结"
    close-on-backdrop
    @close="preview = false"
    ><section class="discharge-preview">
      <header class="summary-heading">
        <div class="summary-title">
          <CaseIcon name="clipboard" />
          <div>
            <h2>出院小结</h2>
          </div>
        </div>
      </header>
      <div class="summary-content">
        <div v-if="patient.name" class="summary-patient">
          <strong>{{ patient.name }}</strong
          ><span>{{
            patient.gender === 1
              ? "男"
              : patient.gender === 2
                ? "女"
                : "性别未填写"
          }}</span
          ><span v-if="patient.age !== undefined && patient.age !== null"
            >{{ patient.age }}岁</span
          >
        </div>
        <section class="summary-section">
          <h3><span>01</span>出院情况</h3>
          <p class="summary-text">{{ notes.dischargeCondition || "未填写" }}</p>
        </section>
        <section class="summary-section">
          <h3>
            <span>02</span>出院用药<small
              >{{ previewMedicines.length }}项</small
            >
          </h3>
          <div class="summary-table-scroll">
            <table>
              <thead>
                <tr>
                  <th>药品／剂量</th>
                  <th>途径／频次</th>
                  <th>疗程／总量</th>
                  <th>用药说明</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="r in previewMedicines" :key="r.id">
                  <td>
                    <strong>{{ r.name }}</strong
                    ><small>{{ r.dose }}{{ r.unit }}</small>
                  </td>
                  <td>
                    {{ r.route || "—" }}<small>{{ r.frequency || "—" }}</small>
                  </td>
                  <td>
                    {{ r.duration || "—"
                    }}<small v-if="r.total">总量：{{ r.total }}</small>
                  </td>
                  <td>{{ r.note || "—" }}</td>
                </tr>
                <tr v-if="!previewMedicines.length">
                  <td colspan="4" class="summary-empty">暂无出院用药</td>
                </tr>
              </tbody>
            </table>
          </div>
        </section>
        <section class="summary-section">
          <h3>
            <span>03</span>随访计划<small>{{ model.followups.length }}项</small>
          </h3>
          <div class="summary-table-scroll">
            <table>
              <thead>
                <tr>
                  <th>复诊日期</th>
                  <th>科室／地点</th>
                  <th>复查项目／目的</th>
                  <th>待回报检查／跟进</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="r in model.followups" :key="r.id">
                  <td class="summary-date">{{ r.time }}</td>
                  <td>{{ r.department }}</td>
                  <td>
                    {{ r.tests || "—"
                    }}<small v-if="r.purpose">{{ r.purpose }}</small>
                  </td>
                  <td>
                    {{ r.pending || "—"
                    }}<small v-if="r.owner">{{ r.owner }}</small>
                  </td>
                </tr>
                <tr v-if="!model.followups.length">
                  <td colspan="4" class="summary-empty">暂无随访计划</td>
                </tr>
              </tbody>
            </table>
          </div>
        </section>
        <section class="summary-section">
          <h3><span>04</span>健康教育</h3>
          <div class="summary-education">
            <article
              v-for="(label, key) in education"
              :key="key"
              :class="{ 'summary-warning': key === 'warning' }"
            >
              <h4>
                <CaseIcon v-if="key === 'warning'" name="warning" />{{ label }}
              </h4>
              <p class="summary-text">{{ notes[key] || "未填写" }}</p>
            </article>
          </div>
        </section>
      </div>
    </section></CaseModal
  >
</template>
<style scoped>
.discharge-panel {
  box-sizing: border-box;
  display: flex;
  flex-direction: column;
  min-height: 0;
  height: 100%;
  gap: 12px;
  padding: 14px;
}
.discharge-condition {
  flex: none;
}
.discharge-panel header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 10px;
}
.discharge-panel h3 {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 0;
  font-size: 16px;
}
.discharge-panel h3 svg {
  width: 21px;
  height: 21px;
  color: #43869b;
}
.discharge-panel textarea {
  width: 100%;
  box-sizing: border-box;
  min-height: 86px;
  resize: vertical;
}
.discharge-tabs {
  display: flex;
  border-bottom: 1px solid #dae5ed;
  flex: none;
}
.discharge-tabs button {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  border: 0;
  border-bottom: 3px solid transparent;
  border-radius: 8px 8px 0 0;
  padding: 12px 5px;
  background: transparent;
  white-space: nowrap;
}
.discharge-tabs svg {
  width: 21px;
  height: 21px;
}
.discharge-tabs .active {
  color: #ad2242;
  background: #fcf2f5;
  border-bottom-color: #ad2242;
}
.discharge-body {
  overflow: auto;
  min-height: 0;
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.discharge-hint {
  color: #7b8b9d;
  font-size: 13px;
}
.discharge-panel input[type="checkbox"],
.discharge-panel input[type="radio"] {
  width: 16px;
  height: 16px;
  min-height: 0;
  flex: none;
  accent-color: #468795;
}
.discharge-candidate {
  display: flex;
  justify-content: space-between;
  align-items: center;
  border-bottom: 1px solid #e8eef3;
  padding: 8px 0;
}
.discharge-followup {
  border-top: 1px solid #dfe8f0;
  padding: 14px 0;
}
.discharge-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}
.discharge-grid label {
  font-size: 13px;
  color: #61778c;
}
.discharge-grid input {
  width: 100%;
  box-sizing: border-box;
  margin-top: 5px;
}
.discharge-education {
  display: grid;
  gap: 12px;
}
.discharge-education h3 {
  margin-bottom: 10px;
}
.discharge-warning {
  border-color: #e8c6a0;
  background: #fffbf3;
}
.discharge-preview {
  width: min(900px, calc(100vw - 40px));
  max-height: 86vh;
  box-sizing: border-box;
  overflow: auto;
  background: #fff;
  border-radius: 16px;
  color: #233d52;
  box-shadow: 0 18px 70px #102d4933;
}
.summary-heading {
  position: sticky;
  top: 0;
  z-index: 2;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 22px 30px;
  background: #f4f9fa;
  border-bottom: 1px solid #dbe9ed;
}
.summary-title {
  display: flex;
  align-items: center;
  gap: 14px;
}
.summary-title > svg {
  width: 32px;
  height: 32px;
  color: #397f8e;
}
.summary-title h2 {
  margin: 0;
  font-size: 24px;
  letter-spacing: 2px;
}
.summary-content {
  padding: 22px 30px 30px;
}
.summary-patient {
  display: flex;
  align-items: center;
  gap: 20px;
  padding: 0 0 18px;
  border-bottom: 1px solid #e6eef2;
  color: #637e90;
  font-size: 13px;
}
.summary-patient strong {
  font-size: 17px;
  color: #233d52;
}
.summary-section {
  margin-top: 24px;
}
.summary-section h3 {
  display: flex;
  align-items: center;
  gap: 9px;
  margin: 0 0 12px;
  font-size: 16px;
}
.summary-section h3 > span {
  font-size: 11px;
  font-weight: 600;
  color: #438795;
  background: #edf5f7;
  padding: 3px 6px;
  border-radius: 5px;
}
.summary-section h3 > small {
  margin-left: auto;
  color: #8b9da9;
  font-weight: 400;
  font-size: 12px;
}
.summary-text {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  line-height: 1.8;
  font-size: 13px;
  margin: 0;
  color: #4e677a;
}
.summary-table-scroll {
  overflow: auto;
  border: 1px solid #e0eaf0;
  border-radius: 8px;
}
.discharge-preview table {
  width: 100%;
  min-width: 560px;
  border-collapse: collapse;
  text-align: left;
  table-layout: fixed;
  font-size: 13px;
}
.discharge-preview th {
  background: #f0f6f8;
  color: #637d8d;
  font-size: 12px;
  font-weight: 500;
  padding: 10px 12px;
}
.discharge-preview td {
  padding: 12px;
  border-top: 1px solid #e7eef3;
  vertical-align: top;
  overflow-wrap: anywhere;
  line-height: 1.6;
}
.discharge-preview td strong {
  font-weight: 600;
}
.discharge-preview td small {
  display: block;
  color: #8396a3;
  margin-top: 3px;
  font-size: 12px;
}
.summary-date {
  color: #397f8e;
  white-space: nowrap;
}
.discharge-preview .summary-empty {
  text-align: center;
  color: #8b9da9;
  padding: 22px;
}
.summary-education {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}
.summary-education article {
  border: 1px solid #e5edf1;
  border-radius: 8px;
  padding: 14px;
}
.summary-education h4 {
  display: flex;
  gap: 6px;
  align-items: center;
  margin: 0 0 8px;
  font-size: 13px;
}
.summary-education h4 svg {
  width: 18px;
  height: 18px;
}
.summary-education .summary-warning {
  grid-column: 1/-1;
  background: #fffaf2;
  border-color: #eed9b6;
}
.summary-warning h4 {
  color: #9c6934;
}
@media (max-width: 600px) {
  .summary-heading {
    padding: 18px;
  }
  .summary-content {
    padding: 18px;
  }
  .summary-education {
    grid-template-columns: 1fr;
  }
}
@media (max-width: 700px) {
  .discharge-grid {
    grid-template-columns: 1fr;
  }
  .discharge-tabs button {
    font-size: 12px;
  }
}

.followup-panel {
  background: #fff;
  border: 1px solid #dce8ee;
  border-radius: 12px;
}
.followup-panel h3 small {
  font-size: 12px;
  color: #397f8e;
  background: #eaf4f5;
  padding: 2px 8px;
  border-radius: 20px;
}
.followup-add {
  background: #397f8e;
  color: white;
  border: 1px solid #397f8e;
  border-radius: 8px;
  padding: 8px 14px;
  font: inherit;
  cursor: pointer;
}
.followup-table-scroll {
  overflow: auto;
  min-height: 300px;
  border: 1px solid #e3edf2;
  border-radius: 9px;
  margin-top: 14px;
}
.followup-table {
  width: 100%;
  min-width: 570px;
  table-layout: fixed;
  border-collapse: collapse;
  text-align: left;
  font-size: 13px;
}
.followup-table th {
  background: #edf5f7;
  color: #527488;
  font-size: 12px;
  font-weight: 600;
  padding: 12px 10px;
  border-bottom: 1px solid #dce8ee;
}
.followup-table th:nth-child(1) {
  width: 17%;
}
.followup-table th:nth-child(2) {
  width: 19%;
}
.followup-table th:nth-child(3) {
  width: 25%;
}
.followup-table th:nth-child(4) {
  width: 25%;
}
.followup-table th:last-child {
  width: 14%;
}
.followup-table td {
  padding: 13px 10px;
  border-bottom: 1px solid #edf2f6;
  vertical-align: top;
  line-height: 1.6;
  overflow-wrap: anywhere;
}
.followup-table td b {
  font-weight: 500;
}
.followup-table td small {
  display: block;
  color: #7b91a5;
  margin-top: 4px;
}
.followup-table tbody tr:hover {
  background: #f7fbfc;
}
.followup-table th:last-child,
.followup-table td:last-child {
  text-align: center;
}
.followup-time {
  color: #397f8e;
  font-weight: 600;
}
.followup-delete {
  border: 1px solid #efd7dc;
  border-radius: 7px;
  background: #fff5f6;
  color: #b42b49;
  padding: 5px 10px;
  font: inherit;
  font-size: 12px;
  white-space: nowrap;
  cursor: pointer;
}
.followup-table .followup-empty {
  padding: 65px 12px;
  text-align: center;
  color: #8296a5;
  border: 0;
}
.followup-empty svg {
  width: 32px;
  height: 32px;
}
.followup-empty p {
  margin: 10px 0 5px;
}
.followup-dialog {
  width: min(660px, calc(100vw - 32px));
  padding: 24px;
  box-sizing: border-box;
  background: white;
  border-radius: 16px;
  color: #213b56;
}
.followup-dialog header,
.followup-dialog footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.followup-dialog h2 {
  margin: 0;
  font-size: 20px;
}
.followup-dialog .discharge-grid {
  margin: 20px 0;
}
.followup-dialog input {
  height: 40px;
  border: 1px solid #d6e3ec;
  border-radius: 7px;
  padding: 8px 10px;
  font: inherit;
  color: inherit;
}
.followup-dialog input:focus {
  outline: 2px solid #9cc9d3;
  outline-offset: 1px;
}
.followup-dialog footer {
  justify-content: flex-end;
  padding-top: 16px;
  border-top: 1px solid #edf2f6;
}
.followup-dialog footer button {
  padding: 8px 20px;
  border: 1px solid #d4e2eb;
  border-radius: 8px;
  cursor: pointer;
  font: inherit;
}
.followup-dialog footer .followup-add {
  border-color: #397f8e;
}
.followup-required,
.followup-error {
  color: #b42b49;
}
</style>
