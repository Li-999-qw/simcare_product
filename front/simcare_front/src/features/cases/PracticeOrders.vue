<script setup>
import { ref, computed, onUnmounted, watch } from "vue";
import CaseModal from "./CaseModal.vue";
import { caseApi } from "./case-api";
const props = defineProps({ discharge: Boolean });
const model = defineModel({ type: Array, required: true });
const kind = ref(""),
  rows = ref([]),
  error = ref(""),
  options = ref([]),
  active = ref(""),
  pending = ref(false);
let timer,
  sequence = 0;
const visible = computed(() => model.value.filter((r) => !r.isDelete));
const page = ref(1),
  pageSize = ref(10);
const pageCount = computed(() =>
  Math.max(1, Math.ceil(visible.value.length / pageSize.value)),
);
const pagedOrders = computed(() =>
  visible.value.slice(
    (page.value - 1) * pageSize.value,
    page.value * pageSize.value,
  ),
);
watch(pageCount, (count) => {
  page.value = Math.min(page.value, count);
});
function row() {
  return {
    id: window.crypto.randomUUID(),
    kind: kind.value,
    reconciliation: props.discharge ? "新增" : "",
    name: "",
    medicineId: "",
    dose: "",
    unit: "",
    frequency: "",
    route: "",
    duration: "",
    total: "",
    parameters: "",
    orderType: "本次门诊",
    note: "",
    isDelete: false,
  };
}
function open(type) {
  kind.value = type;
  rows.value = [row()];
  error.value = "";
  options.value = [];
}
function close() {
  kind.value = "";
  sequence++;
  clearTimeout(timer);
  pending.value = false;
}
function search(r) {
  r.medicineId = "";
  active.value = r.id;
  options.value = [];
  clearTimeout(timer);
  const seq = ++sequence;
  pending.value = true;
  timer = setTimeout(async () => {
    try {
      const data = await caseApi(
        "/medicines?keyword=" + encodeURIComponent(r.name),
      );
      if (seq === sequence) {
        options.value = data;
        error.value = "";
      }
    } catch (e) {
      if (seq === sequence) error.value = e.message;
    } finally {
      if (seq === sequence) pending.value = false;
    }
  }, 250);
}
function choose(r, m) {
  sequence++;
  clearTimeout(timer);
  pending.value = false;
  r.name = m.name;
  r.medicineId = m.id;
  r.unit = m.unit || "";
  active.value = "";
  options.value = [];
}
function save() {
  if (
    rows.value.some(
      (r) =>
        !r.name.trim() ||
        !r.frequency.trim() ||
        (kind.value === "药物医嘱" &&
          (!r.medicineId ||
            !Number.isFinite(Number(r.dose)) ||
            Number(r.dose) <= 0 ||
            !r.route)),
    )
  ) {
    error.value =
      "请完善名称、频次；药物需从检索结果选择，并填写有效剂量和给药途径";
    return;
  }
  model.value = [...model.value, ...rows.value.map((r) => ({ ...r }))];
  close();
}
function remove(id) {
  model.value = model.value.map((r) =>
    r.id === id ? { ...r, isDelete: true } : r,
  );
}
onUnmounted(() => {
  sequence++;
  clearTimeout(timer);
});
</script>
<template>
  <section
    class="practice-card order-panel"
    :class="{ 'order-panel--discharge': discharge }"
  >
    <header>
      <h3>
        {{ discharge ? "出院用药" : "处置医嘱" }}
        <small>{{ visible.length }}</small>
      </h3>
      <div>
        <button
          :class="{ 'discharge-add': discharge }"
          @click="open('药物医嘱')"
        >
          {{ discharge ? "＋ 新增出院用药" : "＋ 新增药物医嘱" }}</button
        ><button v-if="!discharge" @click="open('处置医嘱')">
          ＋ 新增处置医嘱
        </button>
      </div>
    </header>
    <div class="order-table-scroll">
      <table>
        <thead>
          <tr>
            <th v-if="!discharge">医嘱类型</th>
            <th>{{ discharge ? "药品 / 剂量" : "医嘱内容" }}</th>
            <th>频次</th>
            <th>{{ discharge ? "疗程" : "疗程／时长" }}</th>
            <th>{{ discharge ? "用药说明" : "备注" }}</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="r in pagedOrders" :key="r.id">
            <td v-if="!discharge">
              <span class="order-kind">{{ r.kind }}</span>
            </td>
            <td>
              <b>{{ r.name }}</b
              ><small>{{
                r.kind === "药物医嘱"
                  ? [r.dose + r.unit, r.route, r.total && "总量：" + r.total]
                      .filter(Boolean)
                      .join(" · ")
                  : r.parameters
              }}</small>
            </td>
            <td>{{ r.frequency }}</td>
            <td>{{ r.duration || "—" }}</td>
            <td>{{ r.note || "—" }}</td>
            <td>
              <button class="order-delete" @click="remove(r.id)">删除</button>
            </td>
          </tr>
          <tr v-if="!visible.length">
            <td :colspan="discharge ? 5 : 6" class="order-empty">
              {{
                discharge
                  ? "暂无出院用药，点击右上方按钮添加"
                  : "暂无医嘱，请新增药物或处置医嘱"
              }}
            </td>
          </tr>
        </tbody>
      </table>
    </div>
    <footer class="order-pagination">
      <span>共 {{ visible.length }} 条</span>
      <div>
        <button aria-label="上一页" :disabled="page <= 1" @click="page--">
          ‹</button
        ><span>{{ page }} / {{ pageCount }}</span
        ><button
          aria-label="下一页"
          :disabled="page >= pageCount"
          @click="page++"
        >
          ›</button
        ><select
          v-model.number="pageSize"
          aria-label="每页医嘱数"
          @change="page = 1"
        >
          <option :value="10">10条/页</option>
          <option :value="20">20条/页</option>
          <option :value="50">50条/页</option>
        </select>
      </div>
    </footer>
  </section>
  <CaseModal v-if="kind" :label="kind" @close="close"
    ><form class="order-dialog" @submit.prevent="save">
      <header>
        <h2>
          {{
            discharge
              ? "出院处方"
              : kind === "药物医嘱"
                ? "门诊处方"
                : "操作医嘱"
          }}
        </h2>
        <button type="button" aria-label="关闭" @click="close">×</button>
      </header>
      <p>
        {{
          discharge
            ? "请核对药品、剂量、频次及疗程，填写用药注意事项。"
            : "填写医嘱后确认，自动汇总至病历。"
        }}
      </p>
      <p v-if="error" role="alert" class="order-error">{{ error }}</p>
      <div class="order-table-scroll">
        <table>
          <thead>
            <tr>
              <th>{{ kind === "药物医嘱" ? "药品" : "操作名称" }}</th>
              <th>{{ kind === "药物医嘱" ? "剂量" : "专用参数" }}</th>
              <th>用法／频次</th>
              <th>{{ kind === "药物医嘱" ? "给药途径" : "医嘱类型" }}</th>
              <th>{{ kind === "药物医嘱" ? "疗程／总量" : "时长" }}</th>
              <th>备注</th>
              <th class="order-action-column">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="r in rows" :key="r.id">
              <td class="order-name">
                <input
                  v-model="r.name"
                  required
                  maxlength="200"
                  :aria-label="kind === '药物医嘱' ? '药品名称' : '操作名称'"
                  :placeholder="
                    kind === '药物医嘱' ? '输入药名／拼音缩写' : '输入操作名称'
                  "
                  @input="kind === '药物医嘱' && search(r)"
                />
                <div
                  v-if="kind === '药物医嘱' && active === r.id"
                  class="order-search-results"
                >
                  <span v-if="pending">检索中…</span
                  ><button
                    v-for="m in options"
                    :key="m.id"
                    type="button"
                    @click="choose(r, m)"
                  >
                    {{ m.name }}</button
                  ><span v-if="!pending && !options.length"
                    >未找到药品，请调整关键词</span
                  >
                </div>
              </td>
              <td>
                <div v-if="kind === '药物医嘱'" class="order-dose">
                  <input
                    v-model="r.dose"
                    required
                    type="number"
                    min="0.0001"
                    step="any"
                    aria-label="单次剂量"
                    placeholder="单次"
                  /><select v-model="r.unit" required aria-label="剂量单位">
                    <option value="">单位</option>
                    <option
                      v-for="u in [
                        'mg',
                        'g',
                        'μg',
                        'ml',
                        'IU',
                        '片',
                        '粒',
                        '支',
                        '袋',
                        '滴',
                      ]"
                      :key="u"
                    >
                      {{ u }}
                    </option>
                  </select>
                </div>
                <input
                  v-else
                  v-model="r.parameters"
                  maxlength="500"
                  aria-label="专用参数"
                  placeholder="填写操作参数"
                />
              </td>
              <td>
                <input
                  v-model="r.frequency"
                  required
                  maxlength="100"
                  aria-label="频次"
                  placeholder="输入用法／频次"
                />
              </td>
              <td>
                <select
                  v-if="kind === '药物医嘱'"
                  v-model="r.route"
                  required
                  aria-label="给药途径"
                >
                  <option value="">请选择</option>
                  <option
                    v-for="rte in [
                      '口服',
                      '静脉滴注',
                      '静脉注射',
                      '肌内注射',
                      '皮下注射',
                      '雾化吸入',
                      '舌下含服',
                      '外用',
                    ]"
                    :key="rte"
                  >
                    {{ rte }}
                  </option></select
                ><span v-else>本次门诊</span>
              </td>
              <td>
                <input
                  v-model="r.duration"
                  maxlength="100"
                  aria-label="疗程或时长"
                  placeholder="如3天／30分钟"
                /><input
                  v-if="kind === '药物医嘱'"
                  v-model="r.total"
                  maxlength="100"
                  aria-label="总量"
                  placeholder="总量（如6片）"
                />
              </td>
              <td>
                <input
                  v-model="r.note"
                  maxlength="500"
                  aria-label="备注"
                  placeholder="选填"
                />
              </td>
              <td>
                <button
                  type="button"
                  :disabled="rows.length === 1"
                  @click="rows = rows.filter((x) => x.id !== r.id)"
                >
                  删除
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <footer>
        <button
          type="button"
          :disabled="rows.length >= 20"
          @click="rows.push(row())"
        >
          ＋ 增加一行</button
        ><button type="submit" class="order-save">确定</button>
      </footer>
    </form></CaseModal
  >
</template>
<style scoped>
.order-panel header,
.order-dialog header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}
.order-panel header > div {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.order-panel h3 {
  margin: 0;
}
.order-table-scroll {
  overflow: auto;
  margin-top: 18px;
}
table {
  width: 100%;
  border-collapse: collapse;
  text-align: left;
  font-size: 13px;
}
th {
  background: #f0f6f8;
  color: #527488;
  font-weight: 500;
}
td,
th {
  padding: 12px 10px;
  border-bottom: 1px solid #deebf3;
}
td small {
  display: block;
  color: #7b91a5;
  margin-top: 5px;
}
.order-kind {
  color: #358396;
  white-space: nowrap;
}
.order-empty {
  text-align: center;
  padding: 48px;
  color: #8a9aad;
}
.order-delete {
  color: #b42b49 !important;
}
.order-dialog {
  width: min(1180px, calc(100vw - 32px));
  background: #fff;
  border-radius: 14px;
  padding: 24px;
  box-sizing: border-box;
  color: #213b56;
}
.order-dialog h2 {
  font-size: 20px;
  margin: 0;
}
.order-dialog p {
  font-size: 13px;
  color: #8094a5;
}
.order-dialog .order-error {
  color: #b42b49;
}
.order-dialog input,
.order-dialog select {
  width: 100%;
  height: 38px;
  border: 1px solid #cedee9;
  border-radius: 6px;
  padding: 6px 8px;
  box-sizing: border-box;
  font: inherit;
  color: inherit;
  background: white;
}
.order-dialog table {
  min-width: 1000px;
}
.order-name {
  min-width: 210px;
}
.order-dose {
  display: flex;
  gap: 5px;
  min-width: 140px;
}
.order-dose input {
  width: 80px;
}
.order-search-results {
  max-height: 160px;
  overflow: auto;
  display: flex;
  flex-direction: column;
  gap: 3px;
  border: 1px solid #d5e5ec;
  padding: 5px;
}
.order-search-results button {
  text-align: left;
}
.order-dialog footer {
  display: flex;
  gap: 10px;
  margin-top: 24px;
}
.order-dialog .order-save {
  background: #277d8c;
  color: white;
  border-color: #277d8c;
}
.order-dialog td {
  vertical-align: top;
}
.order-panel header small {
  color: #8a9aad;
}
.order-dialog th:last-child,
.order-dialog td:last-child {
  width: 76px;
  min-width: 76px;
  white-space: nowrap;
}
.order-dialog td:last-child button {
  min-width: 60px;
  padding: 8px 12px;
  white-space: nowrap;
  word-break: keep-all;
}
.order-pagination {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  margin-top: 18px;
  color: #7a91a5;
  font-size: 13px;
}
.order-pagination > div {
  display: flex;
  align-items: center;
  gap: 10px;
  white-space: nowrap;
}
.order-pagination select {
  height: 34px;
  border: 1px solid #cfe1ec;
  border-radius: 6px;
  color: #527488;
  background: white;
  padding: 4px 8px;
}
/* Reserve ten ordinary rows plus the header so pagination never follows row count. */
.order-panel > .order-table-scroll {
  height: 640px;
  overflow: auto;
  scrollbar-gutter: stable;
}
.order-panel > .order-table-scroll thead th {
  position: sticky;
  top: 0;
  z-index: 1;
}
.order-panel > .order-pagination {
  border-top: 1px solid #deebf3;
  margin-top: 0;
  padding-top: 16px;
}
/* Discharge list keeps a fixed ten-row area and a compact medication layout. */
.order-panel--discharge {
  border: 1px solid #dce8ee;
  border-radius: 12px;
  background: #fff;
}
.order-panel--discharge header h3 {
  display: flex;
  align-items: center;
  gap: 8px;
}
.order-panel--discharge header small {
  padding: 2px 8px;
  border-radius: 20px;
  background: #eaf4f5;
  color: #347b87;
  font-size: 12px;
}
.order-panel--discharge header .discharge-add {
  background: #397f8e;
  border-color: #397f8e;
  color: #fff;
  padding: 8px 14px;
  border-radius: 8px;
  font-weight: 600;
}
.order-panel--discharge > .order-table-scroll {
  height: 560px;
  margin-top: 14px;
  border: 1px solid #e3edf2;
  border-radius: 9px;
}
.order-panel--discharge table {
  table-layout: fixed;
  min-width: 570px;
}
.order-panel--discharge th {
  background: #edf5f7;
  font-weight: 600;
  font-size: 12px;
  padding: 11px 12px;
}
.order-panel--discharge td {
  padding: 10px 12px;
  line-height: 1.5;
  vertical-align: middle;
  overflow-wrap: anywhere;
  border-color: #edf2f6;
}
.order-panel--discharge th:nth-child(1) {
  width: 28%;
}
.order-panel--discharge th:nth-child(2) {
  width: 15%;
}
.order-panel--discharge th:nth-child(3) {
  width: 16%;
}
.order-panel--discharge th:nth-child(4) {
  width: 25%;
}
.order-panel--discharge th:last-child {
  width: 16%;
}
.order-panel--discharge td small {
  margin-top: 3px;
  font-size: 12px;
}
.order-panel--discharge tbody tr:hover {
  background: #f7fbfc;
}
.order-panel--discharge td:last-child,
.order-panel--discharge th:last-child {
  text-align: center;
}
.order-panel--discharge .order-delete {
  border: 1px solid #efd7dc;
  background: #fff5f6;
  border-radius: 7px;
  padding: 5px 11px;
  white-space: nowrap;
  font-size: 12px;
}
.order-panel--discharge .order-delete:hover {
  background: #fce8ec;
  border-color: #dfa9b5;
}
.order-panel--discharge > .order-pagination {
  border: 0;
  padding-top: 12px;
}
</style>
