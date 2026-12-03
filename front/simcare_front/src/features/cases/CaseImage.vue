<script setup>
import CaseIcon from "./CaseIcon.vue";
import { ref, watch } from "vue";
import { caseApi } from "./case-api";
const props = defineProps({
  image: { type: String, default: "" },
  alt: { type: String, default: "案例图片" },
});
const source = ref("");
let sequence = 0;
watch(
  () => props.image,
  async (key) => {
    const current = ++sequence;
    source.value = "";
    if (!key) return;
    try {
      const data = await caseApi("/media/" + encodeURIComponent(key));
      if (current === sequence) source.value = data;
    } catch {
      /* Missing images retain a neutral placeholder. */
    }
  },
  { immediate: true },
);
</script>
<template>
  <img v-if="source" :src="source" :alt="alt" /><span
    v-else
    class="case-image-placeholder"
    aria-label="暂无图片"
    ><CaseIcon name="image"
  /></span>
</template>
