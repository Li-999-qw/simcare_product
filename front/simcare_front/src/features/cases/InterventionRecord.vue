<script setup>
import { ref } from "vue";
import CaseIcon from "./CaseIcon.vue";
defineProps({
  modelValue: { type: Object, required: true },
});
const emit = defineEmits(["update:modelValue"]);
const active = ref("treatmentSummary"),
  sections = ref({});
const fields = [
  [
    "treatmentSummary",
    "处置摘要",
    "请总结本次治疗的原因、术中关键发现、处理情况及患者目前状态。",
    "clipboard",
  ],
  [
    "riskCommunication",
    "风险沟通",
    "请记录与患者 / 家属的风险沟通内容。",
    "warning",
  ],
  [
    "postoperativePlan",
    "术后计划",
    "请描述患者术后的监测要点、用药计划及后续病房治疗安排。",
    "clipboard",
  ],
  [
    "handoverPoints",
    "交接要点",
    "请填写交接给病房医护团队的关键注意事项。",
    "clipboard",
  ],
];
function jump(key) {
  active.value = key;
  sections.value[key]?.scrollIntoView?.({ behavior: "smooth", block: "start" });
}
</script>
<template>
  <section class="intervention-record">
    <header>
      <h2>交接与处置记录</h2>
    </header>
    <nav aria-label="交接记录导航">
      <button
        v-for="[key, title] in fields"
        :key="key"
        :class="{ active: active === key }"
        @click="jump(key)"
      >
        {{ title }}
      </button>
    </nav>
    <div class="intervention-record__body">
      <section
        v-for="[key, title, hint, icon] in fields"
        :key="key"
        :ref="(el) => (sections[key] = el)"
        class="intervention-record__card"
      >
        <header>
          <span :class="{ warning: key === 'riskCommunication' }"
            ><CaseIcon :name="icon"
          /></span>
          <div>
            <h3>{{ title }}</h3>
            <p>{{ hint }}</p>
          </div>
        </header>
        <textarea
          :value="modelValue[key] || ''"
          :aria-label="title"
          :placeholder="hint"
          maxlength="8000"
          @focus="active = key"
          @input="
            emit('update:modelValue', {
              ...modelValue,
              [key]: $event.target.value,
            })
          "
        />
        <small>{{ (modelValue[key] || "").length }}/8000</small>
      </section>
    </div>
  </section>
</template>
<style scoped>
.intervention-record {
  box-sizing: border-box;
  display: flex;
  flex-direction: column;
  min-height: 0;
  height: 100%;
  padding: 12px;
  gap: 12px;
  color: #183451;
}
.intervention-record > header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.intervention-record h2 {
  font-size: 20px;
  margin: 0;
}
.intervention-record button {
  cursor: pointer;
  border: 1px solid #d9e7ef;
  background: #f4f9fc;
  color: #387b96;
  border-radius: 7px;
  padding: 8px 12px;
}
.intervention-record nav {
  display: flex;
  gap: 4px;
  border-bottom: 1px solid #d9e7ef;
  padding-bottom: 8px;
}
.intervention-record nav button {
  flex: 1;
  font-size: 13px;
  border: 0;
  color: #647f9a;
  white-space: nowrap;
  padding: 12px 5px;
}
.intervention-record nav button.active {
  background: #fff2f5;
  color: #af1640;
  box-shadow: 0 3px #af1640;
}
.intervention-record__body {
  overflow: auto;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
  scroll-behavior: smooth;
}
.intervention-record__card {
  border: 1px solid #d7e6f3;
  border-radius: 12px;
  background: #f8fbff;
  padding: 10px;
  scroll-margin-top: 4px;
}
.intervention-record__card header {
  display: flex;
  gap: 10px;
  align-items: center;
  margin-bottom: 8px;
}
.intervention-record__card header > span {
  display: grid;
  place-items: center;
  background: #e6f6fa;
  color: #2484a1;
  border-radius: 50%;
  width: 38px;
  height: 38px;
  flex-shrink: 0;
}
.intervention-record__card header > span.warning {
  color: #ce3452;
  background: #fff0f2;
}
.intervention-record__card .warning :deep(.case-icon) {
  color: #ce3452;
}
.intervention-record__card h3 {
  margin: 0;
  font-size: 14px;
}
.intervention-record__card p {
  margin: 3px 0 0;
  color: #7b91ab;
  font-size: 12px;
}
.intervention-record__card textarea {
  display: block;
  width: 100%;
  min-height: 90px;
  box-sizing: border-box;
  resize: vertical;
  border: 1px solid #d7e6f3;
  border-radius: 6px;
  padding: 10px;
  font: inherit;
  font-size: 14px;
  background: white;
  color: #183451;
}
.intervention-record__card small {
  display: block;
  text-align: right;
  color: #7b91ab;
  font-size: 12px;
  margin-top: 4px;
}
@media (max-width: 1100px) {
  .intervention-record nav {
    overflow: auto;
  }
  .intervention-record nav button {
    flex: none;
  }
}
</style>
