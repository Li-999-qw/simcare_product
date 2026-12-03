<script setup>
import { ref, useId, onUnmounted } from "vue";
const props = defineProps({
  text: { type: String, default: "" },
  summary: { type: String, default: "" },
});
const id = useId(),
  opened = ref(false),
  position = ref({}),
  host = ref(null);
let timer;
function keep() {
  window.clearTimeout(timer);
  opened.value = true;
}
function hide() {
  timer = window.setTimeout(() => {
    opened.value = false;
  }, 160);
}
onUnmounted(() => window.clearTimeout(timer));
function show() {
  window.clearTimeout(timer);
  const r = host.value.getBoundingClientRect(),
    width = Math.min(480, window.innerWidth - 32);
  position.value = {
    left: `${Math.max(16, Math.min(r.left, window.innerWidth - width - 16))}px`,
    top: `${Math.max(16, Math.min(r.bottom + 8, window.innerHeight - 280))}px`,
    width: `${width}px`,
  };
  opened.value = true;
}
</script>
<template>
  <div
    ref="host"
    class="full-text"
    tabindex="0"
    :aria-describedby="opened ? id : undefined"
    @mouseenter="show"
    @mouseleave="hide"
    @focus="show"
    @blur="opened = false"
    @keydown.esc="opened = false"
  >
    <span>{{ props.summary || props.text }}</span
    ><Teleport to="body"
      ><div
        v-if="opened"
        :id="id"
        role="tooltip"
        class="score-text-tooltip"
        :style="position"
        @mouseenter="keep"
        @mouseleave="hide"
      >
        {{ props.text }}
      </div></Teleport
    >
  </div>
</template>
<style scoped>
.full-text {
  cursor: help;
  outline: none;
  min-width: 0;
}
.full-text:focus {
  outline: 1px solid #b59add;
  border-radius: 4px;
}
.full-text > span {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  line-height: 1.65;
}
.score-text-tooltip {
  position: fixed;
  z-index: 10000;
  max-height: 250px;
  overflow: auto;
  box-sizing: border-box;
  padding: 16px 18px;
  border: 1px solid #7d6b9c;
  background: #26364b;
  color: #eef2fa;
  box-shadow: 0 10px 36px #0007;
  border-radius: 10px;
  font-size: 13px;
  line-height: 1.8;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}
</style>
