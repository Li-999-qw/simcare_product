<script setup>
import SceneReports from "../reports/SceneReports.vue";
defineProps({ patient: { type: Object, required: true } });
const emit = defineEmits(["report"]);
import CaseIcon from "./CaseIcon.vue";
import { ref, computed } from "vue";
import ImageUpload from "./ImageUpload.vue";
const model = defineModel({ type: Array, required: true });
const active = ref(0);
const sceneIcons = {
  接诊: "stethoscope",
  介入治疗: "procedure",
  病房查房: "bed",
  出院日: "clipboard",
};
const scene = computed(
  () => model.value[Math.min(active.value, model.value.length - 1)],
);
</script>
<template>
  <div class="scene-layout">
    <aside class="author-panel">
      <h2>场景流程</h2>
      <nav class="scene-nav">
        <button
          v-for="(item, index) in model"
          :key="index"
          type="button"
          :class="{ active: active === index }"
          @click="active = index"
        >
          <img
            class="case-nav-icon"
            :src="`/icons/cases/${sceneIcons[item.name] || 'layers'}.svg`"
            alt=""
          /><span>{{ index + 1 }}</span
          >{{ item.name || "未命名阶段" }}
        </button>
      </nav>
    </aside>
    <div v-if="scene">
      <section class="author-panel">
        <h2>
          <span class="stage-tag">阶段 {{ active + 1 }}</span> 场景编辑 ·
          {{ scene.name }}
        </h2>
        <div class="scene-editor-grid">
          <section class="scene-visual">
            <h3><CaseIcon name="image" />场景</h3>
            <label
              >阶段名称 <em>*</em
              ><input v-model="scene.name" maxlength="100" required
            /></label>
            <ImageUpload v-model="scene.image" label="上传背景图" />
          </section>
          <section class="scene-dialogue">
            <h3><CaseIcon name="message" />对话与教学</h3>
            <label
              >患者开场白<textarea
                v-model="scene.opening"
                rows="4"
                maxlength="10000"
              /></label
            ><label
              >教学参考<textarea
                v-model="scene.teaching"
                rows="4"
                maxlength="10000"
              />
            </label>
          </section>
          <section class="scene-settings">
            <h3><CaseIcon name="settings" />阶段设定</h3>
            <label class="scene-condition">
              <span>本阶段患者病情 <em>*</em></span>
              <textarea
                v-model="scene.status"
                rows="6"
                maxlength="10000"
                required
              />
            </label>
          </section>
        </div>
      </section>
      <SceneReports
        :key="active"
        v-model="scene.reports"
        :patient="patient"
        @open="(index, kind, mode) => emit('report', active, index, kind, mode)"
      />
    </div>
  </div>
</template>
