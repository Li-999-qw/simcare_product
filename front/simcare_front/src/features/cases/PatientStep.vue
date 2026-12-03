<script setup>
import CaseIcon from "./CaseIcon.vue";
import { computed, ref } from "vue";
import ImageUpload from "./ImageUpload.vue";
const model = defineModel({ type: Object, required: true }),
  values = defineModel("values", { type: Array, required: true });
const props = defineProps({ items: { type: Array, default: () => [] } });
const selected = ref("");
const categories = computed(() => [
  ...new Set(props.items.map((i) => i.category)),
]);
const category = computed(() => selected.value || categories.value[0]);
const sections = computed(() => [
  ...new Set(
    props.items
      .filter((i) => i.category === category.value)
      .map((i) => i.section),
  ),
]);
function value(item) {
  return (
    values.value.find((v) => v.itemId === item.id)?.value ??
    item.defaultValue ??
    ""
  );
}
function change(item, text) {
  const next = values.value.filter((v) => v.itemId !== item.id);
  if (text !== (item.defaultValue ?? ""))
    next.push({ itemId: item.id, value: text });
  values.value = next;
}
const histories = {
  illnessHistory: "现病史",
  pastHistory: "既往史",
  personalHistory: "个人史",
  familyHistory: "家族史",
  allergyHistory: "过敏史",
};
</script>
<template>
  <div class="author-columns patient-columns">
    <div>
      <section class="author-panel">
        <h2><CaseIcon name="user" />患者基本信息</h2>
        <div class="patient-identity">
          <ImageUpload v-model="model.photo" label="上传患者形象" />
          <div class="author-grid patient-fields">
            <label
              >姓名 <em>*</em
              ><input v-model="model.name" maxlength="100" required /></label
            ><label
              >年龄（岁）<input
                v-model.number="model.age"
                type="number"
                min="0"
                max="150"
            /></label>
            <fieldset>
              <legend>性别</legend>
              <label
                v-for="(label, index) in ['未知', '男', '女']"
                :key="label"
                class="inline"
                ><input v-model="model.gender" type="radio" :value="index" />{{
                  label
                }}</label
              >
            </fieldset>
            <label
              >民族<input v-model="model.nationality" maxlength="50" /></label
            ><label
              >职业<input v-model="model.profession" maxlength="100" /></label
            ><label
              >婚姻状况<textarea
                v-model="model.maritalStatus"
                rows="2"
                maxlength="10000"
              /></label
            ><label
              >身高（cm）<input
                v-model="model.height"
                inputmode="decimal"
                placeholder="如 170.00" /></label
            ><label
              >体重（kg）<input
                v-model="model.weight"
                inputmode="decimal"
                placeholder="如 65.00" /></label
            ><label
              >现居地<input v-model="model.residence" maxlength="500"
            /></label>
          </div>
        </div>
        <label class="patient-note"
          ><span>主诉 <em>*</em></span
          ><textarea
            v-model="model.complaint"
            required
            maxlength="10000"
            rows="2"
          /></label
        ><label class="patient-note"
          ><span>患者问诊背景</span
          ><textarea
            v-model="model.background"
            maxlength="10000"
            rows="2"
          /></label
        ><label class="patient-note"
          ><span>患者其他信息</span
          ><textarea v-model="model.information" maxlength="10000" rows="2" />
        </label>
      </section>
      <section class="author-panel">
        <h2><CaseIcon />病史资料</h2>
        <label v-for="(label, key) in histories" :key="key" class="history-row"
          ><span>{{ label }}</span
          ><textarea v-model="model[key]" maxlength="10000" rows="2" />
        </label>
      </section>
      <details class="author-panel">
        <summary>生命体征与体格检查</summary>
        <p class="muted">
          未修改的项目采用系统默认值，修改结果随案例一起保存。
        </p>
        <div v-if="items.length" class="body-layout">
          <nav>
            <button
              v-for="c in categories"
              :key="c"
              type="button"
              :class="{ active: category === c }"
              @click="selected = c"
            >
              {{ c }}
            </button>
          </nav>
          <div>
            <section
              v-for="section in sections"
              :key="section"
              class="body-section"
            >
              <h3>{{ section }}</h3>
              <div class="author-grid">
                <label
                  v-for="item in items.filter(
                    (i) => i.category === category && i.section === section,
                  )"
                  :key="item.id"
                  >{{ item.name || item.section
                  }}<input
                    :value="value(item)"
                    maxlength="255"
                    @input="change(item, $event.target.value)"
                /></label>
              </div>
            </section>
          </div>
        </div>
        <p v-else>系统暂无体检项目</p>
      </details>
    </div>
    <aside class="author-panel patient-summary">
      <h2><CaseIcon name="user" />患者画像摘要</h2>
      <div class="goal-chips">
        <span>{{ model.name || "待填写姓名" }}</span
        ><span>{{ model.age ?? "—" }}岁</span
        ><span>{{ ["未知", "男", "女"][model.gender] }}</span
        ><span>{{ model.profession || "待填写职业" }}</span>
      </div>
      <h3>主诉</h3>
      <p>{{ model.complaint || "请填写主诉" }}</p>
      <hr />
      <h3>资料检查</h3>
      <p>
        {{
          model.name && model.complaint
            ? "✓ 主要患者资料已填写"
            : "请补充患者姓名和主诉"
        }}
      </p>
      <p>已修改 {{ values.length }} 项体检默认值</p>
      <hr />
      <h3>填写建议</h3>
      <p>请核对患者资料与病例内容，确保病史、场景中的病情描述一致。</p>
    </aside>
  </div>
</template>
