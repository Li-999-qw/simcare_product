<script setup>
import { computed } from "vue";
const props = defineProps({
  page: { type: Number, required: true },
  size: { type: Number, required: true },
  total: { type: Number, required: true },
  busy: Boolean,
});
const emit = defineEmits(["change", "resize"]);
const pages = computed(() => Math.max(1, Math.ceil(props.total / props.size)));
const visiblePages = computed(() => {
  const start = Math.max(1, Math.min(props.page - 2, pages.value - 4));
  return Array.from(
    { length: Math.min(5, pages.value) },
    (_, index) => start + index,
  );
});
</script>
<template>
  <div class="paging-bar">
    <span>共 {{ total }} 条</span>
    <div>
      <button
        :disabled="busy || page <= 1"
        aria-label="上一页"
        @click="emit('change', page - 1)"
      >
        ‹
      </button>
      <button
        v-for="number in visiblePages"
        :key="number"
        :class="{ current: page === number }"
        :aria-label="'第' + number + '页'"
        :aria-current="page === number ? 'page' : undefined"
        :disabled="busy"
        @click="emit('change', number)"
      >
        {{ number }}
      </button>
      <button
        :disabled="busy || page >= pages"
        aria-label="下一页"
        @click="emit('change', page + 1)"
      >
        ›
      </button>
      <select
        :value="size"
        :disabled="busy"
        aria-label="每页数量"
        @change="emit('resize', Number($event.target.value))"
      >
        <option v-for="value in [5, 8, 20, 50]" :key="value" :value="value">
          {{ value }}条/页
        </option>
      </select>
    </div>
  </div>
</template>
