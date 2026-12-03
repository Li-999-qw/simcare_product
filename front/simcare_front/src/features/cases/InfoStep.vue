<script setup>
import CaseIcon from "./CaseIcon.vue";
import ImageUpload from "./ImageUpload.vue";
import { types } from "./case-api";
const model = defineModel({ type: Object, required: true });
defineEmits(["word", "template"]);
defineProps({ busy: Boolean });
const goals = [
  "病史采集",
  "识别危险症状",
  "辅助检查合理选择",
  "诊断与鉴别",
  "治疗决策",
  "患者安全",
];
function goal(label) {
  if (!model.value.objectives?.includes(label))
    model.value.objectives =
      (model.value.objectives ? model.value.objectives + "；" : "") + label;
}
</script>
<template>
  <div class="author-columns info-columns">
    <section class="author-panel">
      <h2><CaseIcon />基本信息</h2>
      <div class="author-grid">
        <label
          >案例名称 <em>*</em
          ><input v-model="model.name" maxlength="200" required /></label
        ><label
          >所属学科 <em>*</em
          ><input
            v-model="model.subject"
            list="case-subjects"
            maxlength="100"
            required
            placeholder="请选择或输入学科"
          /><datalist id="case-subjects">
            <option
              v-for="s in [
                '心血管内科',
                '消化内科',
                '呼吸内科',
                '骨科',
                '普外科',
                '急诊医学',
                '儿科',
                '妇产科',
              ]"
              :key="s"
            >
              {{ s }}
            </option>
          </datalist></label
        >
        <fieldset class="type-options">
          <legend>病例类型 <em>*</em></legend>
          <label v-for="(text, key) in types" :key="key"
            ><input v-model="model.type" type="radio" :value="key" />{{
              text
            }}</label
          >
        </fieldset>
        <label
          >预计时长（分钟）<input
            v-model.number="model.duration"
            type="number"
            min="1"
            max="1440" /></label
        ><label
          >诊断名称<input v-model="model.diagnosis" maxlength="200" /></label
        ><label
          >关键词<input
            v-model="model.keywords"
            maxlength="500"
            placeholder="多个关键词以逗号分隔"
        /></label>
      </div>
      <label>教学目标 <em>*</em></label>
      <div class="goal-chips">
        <button
          v-for="item in goals"
          :key="item"
          type="button"
          @click="goal(item)"
        >
          ✓ {{ item }}
        </button>
      </div>
      <textarea
        v-model="model.objectives"
        aria-label="教学目标"
        maxlength="10000"
        required
        rows="3"
      /><label
        >案例简介 <em>*</em
        ><textarea
          v-model="model.overview"
          maxlength="10000"
          required
          rows="3"
        />
      </label>
    </section>
    <aside class="author-aside">
      <section class="author-panel">
        <h2><CaseIcon />导入 Word 案例</h2>
        <p>按分区表格导入基本信息、患者设定和场景流程</p>
        <small>.docx · 5MB以内 · 结构化解析，无需 AI</small>
        <div class="author-actions">
          <label class="upload-control"
            >↑ 上传文件<input
              type="file"
              accept=".docx"
              :disabled="busy"
              @change="$emit('word', $event)" /></label
          ><button
            type="button"
            :disabled="busy"
            @click="$emit('template', 'word')"
          >
            ↓ 下载模板
          </button>
        </div>
      </section>
      <section class="author-panel">
        <h2><CaseIcon name="image" />上传案例封面</h2>
        <ImageUpload v-model="model.cover" label="点击上传案例封面" />
      </section>
    </aside>
  </div>
</template>
