<script setup>
import { onMounted, ref } from "vue";
defineProps({ action: { type: Object, required: true }, busy: Boolean });
const emit = defineEmits(["close", "confirm"]);
const dialog = ref(null);
onMounted(() => dialog.value.showModal());
</script>
<template>
  <dialog
    ref="dialog"
    class="teacher-dialog confirm-dialog"
    :class="{ 'member-confirm': action.type === 'members' }"
    aria-labelledby="confirm-title"
    aria-describedby="confirm-description"
    @cancel.prevent="!busy && emit('close')"
  >
    <template v-if="action.type === 'members'">
      <div class="remove-heading">
        <div class="remove-symbol" aria-hidden="true">
          <svg
            viewBox="0 0 32 32"
            fill="none"
            stroke="currentColor"
            stroke-width="1.7"
            stroke-linecap="round"
            stroke-linejoin="round"
          >
            <circle cx="13" cy="10" r="5" />
            <path d="M4 27v-3a9 9 0 0 1 16-5M23 12h7" />
          </svg>
        </div>
        <div>
          <h2 id="confirm-title">移出学员</h2>
        </div>
        <button
          type="button"
          class="remove-close"
          aria-label="关闭移出学员弹窗"
          :disabled="busy"
          @click="emit('close')"
        >
          ×
        </button>
      </div>
      <p id="confirm-description" class="remove-description">
        确认将以下学员移出当前教学组？
      </p>
      <div class="remove-target">
        <span class="remove-avatar" aria-hidden="true">
          <svg
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="1.6"
          >
            <circle cx="12" cy="8" r="4" />
            <path d="M5 21v-3a7 7 0 0 1 14 0v3" />
          </svg>
        </span>
        <div>
          <strong>{{ action.label }}</strong
          ><span>{{ action.ids?.length || 1 }} 名学员 · 当前教学组</span>
        </div>
      </div>
      <div class="dialog-actions remove-actions">
        <button autofocus :disabled="busy" @click="emit('close')">
          暂不移出
        </button>
        <button class="remove-submit" :disabled="busy" @click="emit('confirm')">
          <span v-if="busy" class="remove-spinner" aria-hidden="true"></span
          >{{ busy ? "正在移出…" : "确认移出" }}
        </button>
      </div>
    </template>
    <template v-else>
      <h2 id="confirm-title">删除教学组</h2>
      <p id="confirm-description">
        确认删除教学组“{{ action.label }}”及其学员关联？
      </p>
      <div class="dialog-actions">
        <button autofocus :disabled="busy" @click="emit('close')">取消</button>
        <button
          class="danger-outline"
          :disabled="busy"
          @click="emit('confirm')"
        >
          {{ busy ? "处理中…" : "确认" }}
        </button>
      </div>
    </template>
  </dialog>
</template>
<style scoped>
.member-confirm {
  width: 460px;
  padding: 28px;
  border: 1px solid #45516b;
  border-radius: 18px;
  background:
    radial-gradient(ellipse at 0 0, #573c5630, transparent 62%),
    linear-gradient(135deg, #202b40, #151e30);
  box-shadow:
    0 24px 80px #0009,
    inset 0 1px #ffffff09;
}
.remove-heading {
  display: flex;
  align-items: center;
  gap: 14px;
}
.remove-symbol {
  width: 52px;
  height: 52px;
  display: grid;
  place-items: center;
  flex-shrink: 0;
  border: 1px solid #e5907640;
  border-radius: 15px;
  background: linear-gradient(140deg, #b36a4b30, #905b6d15);
  color: #f2ac93;
}
.remove-symbol svg {
  width: 31px;
  height: 31px;
}
.member-confirm h2 {
  font-size: 23px;
  line-height: 1.4;
}
.member-confirm .remove-close {
  margin-left: auto;
  align-self: flex-start;
  background: transparent;
  border: 0;
  color: #91a0b8;
  width: 28px;
  height: 28px;
  padding: 0;
  font-size: 25px;
  line-height: 1;
  border-radius: 6px;
}
.member-confirm .remove-close:hover {
  background: #ffffff0b;
  color: #eff3ff;
}
.member-confirm .remove-description {
  margin: 23px 0 13px;
  color: #b7c3d8;
  font-size: 14px;
}
.remove-target {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 15px;
  border: 1px solid #3a465e;
  border-radius: 11px;
  background: #0f192b66;
}
.remove-avatar {
  width: 38px;
  height: 38px;
  display: grid;
  place-items: center;
  flex-shrink: 0;
  color: #c6aff5;
  background: linear-gradient(140deg, #72539755, #4b426a44);
  border-radius: 50%;
}
.remove-avatar svg {
  width: 23px;
  height: 23px;
}
.remove-target > div {
  min-width: 0;
  flex: 1;
}
.remove-target strong {
  display: block;
  color: #eff2fa;
  font-size: 16px;
  font-weight: 600;
  overflow-wrap: anywhere;
}
.remove-target div > span {
  display: block;
  font-size: 11px;
  color: #8e9eb8;
  margin-top: 4px;
}
.member-confirm .remove-actions {
  margin-top: 23px;
  padding-top: 19px;
  border-color: #344158;
  gap: 10px;
}
.member-confirm .remove-actions button {
  min-width: 110px;
  height: 40px;
  padding: 8px 18px;
  font-size: 14px;
  background: #263247;
  border-color: #44516a;
}
.member-confirm .remove-actions .remove-submit {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: #fff6f3;
  border-color: #d38276;
  background: linear-gradient(110deg, #b85d5e, #be7563);
  box-shadow:
    0 3px 12px #b14f4320,
    inset 0 1px #ffffff1a;
}
.member-confirm .remove-actions .remove-submit:hover {
  background: linear-gradient(110deg, #c86968, #cb816e);
}
.member-confirm .remove-actions button:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}
.remove-spinner {
  width: 13px;
  height: 13px;
  border: 2px solid #ffffff55;
  border-top-color: #fff;
  border-radius: 50%;
  animation: remove-spin 0.8s linear infinite;
}
@keyframes remove-spin {
  to {
    transform: rotate(360deg);
  }
}
@media (prefers-reduced-motion: reduce) {
  .remove-spinner {
    animation: none;
  }
}
@media (max-width: 520px) {
  .member-confirm {
    padding: 22px;
  }
  .member-confirm .remove-actions button {
    flex: 1;
    min-width: 0;
  }
}
</style>
