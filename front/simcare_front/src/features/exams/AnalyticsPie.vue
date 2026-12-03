<script setup>
import { computed } from "vue";
const props = defineProps({
  entries: { type: Array, required: true },
  donut: Boolean,
});
const total = computed(() => props.entries.reduce((n, e) => n + e.value, 0));
const slices = computed(() => {
  let start = 0;
  return props.entries
    .filter((e) => e.value > 0)
    .map((e) => {
      const angle = (e.value / total.value) * Math.PI * 2,
        end = start + angle;
      const x = (a) => 110 + 92 * Math.sin(a),
        y = (a) => 110 - 92 * Math.cos(a);
      const d =
        angle >= Math.PI * 2 - 0.00001
          ? "M110 18 A92 92 0 1 1 110 202 A92 92 0 1 1 110 18 Z"
          : `M110 110 L${x(start)} ${y(start)} A92 92 0 ${angle > Math.PI ? 1 : 0} 1 ${x(end)} ${y(end)} Z`;
      start = end;
      return { ...e, d, percent: (e.value / total.value) * 100 };
    });
});
</script>
<template>
  <div class="analytics-pie">
    <svg
      viewBox="0 0 220 220"
      role="img"
      :aria-label="entries.map((e) => `${e.name} ${e.value}`).join('，')"
    >
      <circle cx="110" cy="110" r="92" fill="#25394d" />
      <path
        v-for="s in slices"
        :key="s.name"
        :d="s.d"
        :fill="s.color"
        stroke="#142332"
        stroke-width="2"
      >
        <title>
          {{ s.name }}：{{ s.value.toFixed(2) }}（{{ s.percent.toFixed(1) }}%）
        </title>
      </path>
      <circle v-if="donut" cx="110" cy="110" r="66" fill="#142332" />
      <text
        v-if="donut"
        x="110"
        y="108"
        text-anchor="middle"
        fill="#eef4ff"
        font-size="30"
      >
        {{ total }}
      </text>
      <text
        v-if="donut"
        x="110"
        y="133"
        text-anchor="middle"
        fill="#91a7bb"
        font-size="12"
      >
        应考人数
      </text>
    </svg>
    <ul>
      <li v-for="e in entries" :key="e.name">
        <i :style="{ background: e.color }" />{{ e.name
        }}<strong>{{
          Number.isInteger(e.value) ? e.value : e.value.toFixed(2)
        }}</strong
        ><small>{{ total ? ((e.value / total) * 100).toFixed(1) : 0 }}%</small>
      </li>
    </ul>
  </div>
</template>
