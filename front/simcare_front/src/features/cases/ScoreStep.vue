<script setup>
import { computed, ref } from "vue";
import { scoreTotal } from "./case-api";
const model = defineModel({ type: Array, required: true });
const props = defineProps({
  dimensions: { type: Array, default: () => [] },
  scenes: { type: Array, default: () => [] },
  busy: Boolean,
});
defineEmits(["excel", "template"]);
const scoreIcons = Object.fromEntries(
  [
    ["问诊", "stethoscope"],
    ["查体", "person"],
    ["辅助检查", "microscope"],
    ["诊断与鉴别", "clipboard"],
    ["用药与处置", "capsule"],
    ["沟通记录交接", "chat"],
    ["患者安全", "shield"],
  ].map(([name, icon]) => [name, `/icons/cases/${icon}.svg`]),
);
const dimension = ref(""),
  index = ref(-1);
const current = computed(
  () => dimension.value || props.dimensions[0]?.name || "",
);
const items = computed(() =>
  model.value
    .map((s, i) => ({ ...s, index: i }))
    .filter((s) => s.dimension === current.value),
);
const editing = computed(() => model.value[index.value]);
function add() {
  if (model.value.length >= 100) return;
  model.value.push({
    dimension: current.value,
    name: "",
    value: "5",
    stage: 1,
    detail: "",
    full: "",
    partial: "",
    zero: "",
    safetyCritical: false,
  });
  index.value = model.value.length - 1;
}
function remove(i) {
  model.value.splice(i, 1);
  index.value = -1;
}
function select(name) {
  dimension.value = name;
  index.value = -1;
}
</script>
<template>
  <div class="score-layout">
    <aside>
      <section class="author-panel">
        <h2>评分维度管理</h2>
        <nav class="scene-nav">
          <button
            v-for="(d, i) in dimensions"
            :key="d.id"
            :class="{ active: current === d.name }"
            type="button"
            @click="select(d.name)"
          >
            <img
              class="case-nav-icon"
              :src="
                d.pngUrl || scoreIcons[d.name] || '/icons/cases/clipboard.svg'
              "
              alt=""
            /><b>{{ String.fromCharCode(65 + i) }}</b
            >{{ d.name
            }}<small
              >{{
                model.filter((s) => s.dimension === d.name).length
              }}
              项</small
            >
          </button>
        </nav>
        <p v-if="!dimensions.length">暂无评分维度，请联系管理员</p>
      </section>
      <section class="author-panel score-check">
        <h2>评分配置核对</h2>
        <strong>{{ scoreTotal(model) }} <small>/ 100 分</small></strong
        ><progress :value="scoreTotal(model)" max="100" />
        <p>
          {{
            scoreTotal(model) === 100
              ? "✓ 总分已达到100分"
              : "请将评分总分设置为100分"
          }}
        </p>
        <p>共 {{ model.length }} 个评分项</p>
      </section>
    </aside>
    <div>
      <section class="author-panel">
        <div class="author-section-heading">
          <h2>
            评分项编辑 <small>{{ current }}</small>
          </h2>
          <button
            type="button"
            class="teal-button"
            :disabled="!current || model.length >= 100"
            @click="add"
          >
            ＋ 新增评分项
          </button>
        </div>
        <template v-if="editing"
          ><div class="score-top-fields">
            <label
              >项目名称 <em>*</em
              ><input v-model="editing.name" maxlength="200" required /></label
            ><label
              >目标完成阶段<select v-model="editing.stage">
                <option v-for="(s, i) in scenes" :key="i" :value="i + 1">
                  {{ s.name }}
                </option>
              </select></label
            ><label
              >满分 <em>*</em
              ><input
                v-model="editing.value"
                type="text"
                inputmode="decimal"
                pattern="[0-9]{1,3}([.][0-9]{1,2})?"
                min="0.01"
                max="100"
                step="0.01"
                required
            /></label>
          </div>
          <label
            >评分要点 <em>*</em
            ><textarea
              v-model="editing.detail"
              rows="4"
              maxlength="10000"
              required
            />
          </label>
          <label class="inline"
            ><input
              v-model="editing.safetyCritical"
              type="checkbox"
            />患者安全关键项</label
          >
          <div class="score-conditions">
            <label
              >✓ 满分条件<textarea
                v-model="editing.full"
                rows="5"
                maxlength="10000"
              /></label
            ><label
              >ⓘ 部分得分条件<textarea
                v-model="editing.partial"
                rows="5"
                maxlength="10000"
              /></label
            ><label
              >⊗ 不得分条件<textarea
                v-model="editing.zero"
                rows="5"
                maxlength="10000"
              />
            </label>
          </div>
          <div class="author-actions end">
            <button type="button" @click="index = -1">完成编辑</button>
          </div></template
        >
        <p v-else class="author-empty">选择下方评分项进行编辑，或新增评分项</p>
      </section>
      <section class="author-panel">
        <div class="author-section-heading">
          <h2>
            评分项列表 <small>共 {{ items.length }} 项</small>
          </h2>
          <div class="author-actions">
            <label class="upload-control"
              >↑ 导入 Excel<input
                type="file"
                accept=".xlsx"
                :disabled="busy"
                @change="$emit('excel', $event)" /></label
            ><button
              type="button"
              :disabled="busy"
              @click="$emit('template', 'scores')"
            >
              ↓ 下载模板
            </button>
          </div>
        </div>
        <p class="muted">
          导入后先核对评分项目，确认后替换当前草稿中的评分。表格目标阶段填写当前案例的场景名称，总分应为100分。示例文件仅含1个5分评分项，请补充后保存；导入会替换当前评分草稿。
        </p>
        <div class="author-table-scroll">
          <table>
            <thead>
              <tr>
                <th>项目名称</th>
                <th>满分</th>
                <th>目标阶段</th>
                <th>评分要点</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="s in items"
                :key="s.index"
                :class="{ selected: s.index === index }"
              >
                <td>{{ s.name || "未命名项目" }}</td>
                <td>{{ s.value }}</td>
                <td>{{ scenes[s.stage - 1]?.name }}</td>
                <td>{{ s.detail }}</td>
                <td>
                  <button type="button" @click="index = s.index">编辑</button
                  ><button
                    type="button"
                    class="danger"
                    @click="remove(s.index)"
                  >
                    删除
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>
    </div>
  </div>
</template>
