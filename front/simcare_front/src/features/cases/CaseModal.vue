<script setup>
import { onMounted, ref } from "vue";
const props = defineProps({
  label: { type: String, required: true },
  busy: Boolean,
  closeOnBackdrop: Boolean,
});
const emit = defineEmits(["close"]);
const dialog = ref(null);
let startedOutside = false;
function isOutside(event) {
  const rect = dialog.value.getBoundingClientRect();
  return (
    event.target === dialog.value &&
    (event.clientX < rect.left ||
      event.clientX > rect.right ||
      event.clientY < rect.top ||
      event.clientY > rect.bottom)
  );
}
function backdropClick(event) {
  if (
    props.closeOnBackdrop &&
    startedOutside &&
    isOutside(event) &&
    !props.busy
  ) {
    emit("close");
  }
  startedOutside = false;
}
onMounted(() => dialog.value.showModal());
function cancel(event) {
  event.preventDefault();
  if (!props.busy) emit("close");
}
</script>
<template>
  <dialog
    ref="dialog"
    class="case-native-modal"
    :aria-label="label"
    @cancel="cancel"
    @pointerdown="startedOutside = isOutside($event)"
    @click="backdropClick"
  >
    <slot />
  </dialog>
</template>
<style>
.case-native-modal {
  padding: 0;
  border: 0;
  background: transparent;
  color: inherit;
  max-width: calc(100vw - 32px);
  max-height: calc(100dvh - 32px);
  overflow: auto;
}
.case-native-modal::backdrop {
  background: #07132695;
  backdrop-filter: blur(5px);
}
.case-native-modal > .case-confirm,
.case-native-modal > .author-confirm {
  width: min(560px, calc(100vw - 32px));
}
</style>
