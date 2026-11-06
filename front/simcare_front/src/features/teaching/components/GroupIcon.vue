<script setup>
import { computed } from "vue";
import { GROUP_ICONS } from "../icons";
const props = defineProps({
  iconKey: { type: String, default: "bone" },
  image: { type: String, default: null },
});
const src = computed(
  () =>
    props.image ||
    GROUP_ICONS.find((icon) => icon.key === props.iconKey)?.url ||
    GROUP_ICONS[0].url,
);
</script>
<template><img class="group-icon" :src="src" alt="" /></template>
<style scoped>
.group-icon {
  width: 56px;
  height: 56px;
  border-radius: 12px;
  object-fit: cover;
  flex-shrink: 0;
}
</style>
