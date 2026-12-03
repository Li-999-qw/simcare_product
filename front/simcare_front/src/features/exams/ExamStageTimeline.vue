<script setup>
import {
  computed,
  ref,
  onMounted,
  onBeforeUnmount,
  nextTick,
  watch,
} from "vue";
import { timelineEntries, recordTime, recordGroup } from "./exam-records";
import FullText from "./FullText.vue";
const props = defineProps({
  answers: { type: Array, default: () => [] },
  stageName: { type: String, default: "" },
});
const entries = computed(() => timelineEntries(props.answers));
const track = ref(null),
  position = ref(0),
  maximum = ref(0);
let observer;
function measure() {
  if (!track.value) return;
  maximum.value = Math.max(
    0,
    track.value.scrollWidth - track.value.clientWidth,
  );
  position.value = track.value.scrollLeft;
}
function drag(event) {
  track.value.scrollLeft = Number(event.target.value);
}
onMounted(() => {
  observer = new window.ResizeObserver(measure);
  observer.observe(track.value);
  measure();
});
onBeforeUnmount(() => observer?.disconnect());
watch(entries, async () => {
  await nextTick();
  track.value.scrollLeft = 0;
  measure();
});
</script>
<template>
  <section class="stage-timeline" :aria-label="stageName + '时间线'">
    <header>
      <h2>{{ stageName }}时间线</h2>
      <span>{{ entries.length }} 个节点</span>
    </header>
    <ol
      ref="track"
      class="record-timeline"
      tabindex="0"
      aria-label="横向操作时间线"
      @scroll="measure"
    >
      <li v-for="(a, i) in entries" :key="a.id">
        <div class="timeline-card">
          <small>{{ a.physical ? "体格检查" : recordGroup(a.source) }}</small>
          <h3>{{ a.source }}</h3>
          <FullText :text="a.detail" :summary="a.summary" />
        </div>
        <span class="timeline-dot">{{ i + 1 }}</span>
        <time>{{ a.time ? recordTime(a.time) : "未记录操作时间" }}</time>
      </li>
    </ol>
    <p v-if="!entries.length" class="empty-timeline">暂无过程记录</p>
    <input
      class="timeline-slider"
      type="range"
      aria-label="拖动查看时间线"
      min="0"
      :max="maximum || 1"
      :value="position"
      :disabled="maximum === 0"
      @input="drag"
    />
  </section>
</template>
<style scoped>
.stage-timeline {
  min-width: 0;
  margin: 0 0 20px;
  padding: 16px 20px 10px;
  border: 1px solid #354b60;
  border-radius: 14px;
  background: #152638;
  color: #dce7f6;
}
.stage-timeline > header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.stage-timeline h2 {
  font-size: 16px;
  margin: 0;
}
.stage-timeline header span {
  font-size: 12px;
  color: #8ea5be;
}
.empty-timeline {
  margin: 8px 0 18px;
  text-align: center;
  color: #8ea5be;
}
.timeline-slider {
  box-sizing: border-box;
  max-width: 100%;
  min-height: 0;
  display: block;
  width: 100%;
  height: 18px;
  margin: 6px 0 0;
  padding: 0;
  accent-color: #7ab6a6;
  cursor: ew-resize;
}
.timeline-slider:disabled {
  opacity: 0.35;
  cursor: default;
}
.record-timeline {
  display: flex;
  overflow-x: auto;
  list-style: none;
  padding: 14px 0 12px;
  margin: 0;

  scrollbar-width: none;
}
.record-timeline::-webkit-scrollbar {
  display: none;
}
.record-timeline li {
  position: relative;
  flex: 0 0 240px;
  padding: 0 12px;
  display: flex;
  flex-direction: column;
  align-items: center;
  scroll-snap-align: start;
}
.record-timeline li:before {
  content: "";
  position: absolute;
  top: 148px;
  left: 0;
  right: 0;
  height: 2px;
  background: #477e7b;
}
.timeline-card {
  width: 100%;
  height: 120px;
  box-sizing: border-box;
  padding: 12px;
  border: 1px solid #3b576e;
  border-radius: 12px;
  background: linear-gradient(135deg, #243e50, #1a2c40);
}
.timeline-card:hover,
.timeline-card:focus-within {
  border-color: #83c9b6;
  background: #284453;
}
.timeline-card > small {
  color: #8bcbb7;
  font-size: 11px;
}
.timeline-card h3 {
  font-size: 15px;
  margin: 6px 0;
}
.timeline-card :deep(.full-text) {
  font-size: 13px;
  color: #b8cadb;
}
.timeline-dot {
  margin: 14px 0 10px;
  width: 28px;
  height: 28px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: #305e58;
  border: 2px solid #8dcab6;
  color: #ddf5ec;
  font-size: 11px;
  z-index: 1;
}
.record-timeline time {
  color: #a1b7cd;
  font-size: 12px;
  text-align: center;
}
</style>
