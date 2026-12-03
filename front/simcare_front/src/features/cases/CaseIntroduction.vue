<script setup>
import CaseImage from "./CaseImage.vue";
defineProps({
  draft: { type: Object, required: true },
  busy: Boolean,
  error: { type: String, default: "" },
});
defineEmits(["close", "enter"]);
</script>

<template>
  <main class="case-introduction-page">
    <div class="case-introduction__wallpaper" aria-hidden="true">
      <CaseImage v-if="draft.info.cover" :image="draft.info.cover" alt="" />
    </div>
    <header class="case-introduction__top">
      <button title="返回案例列表" @click="$emit('close')">
        临床思维训练室
      </button>
      <span>{{ draft.scenes[0]?.name || "案例预览" }}</span>
    </header>
    <div class="case-introduction__bottom">
      <section class="case-introduction__identity">
        <p class="case-introduction__eyebrow">患者基本信息</p>
        <div class="case-introduction__name">
          <h1>{{ draft.patient.name || "患者" }}</h1>
          <span
            >{{ ["未知", "男", "女"][draft.patient.gender] || "未知"
            }}<template v-if="draft.patient.age != null">
              · {{ draft.patient.age }}岁</template
            ></span
          >
        </div>
        <p class="case-introduction__details">
          {{
            [draft.patient.maritalStatus, draft.patient.profession]
              .filter(Boolean)
              .join(" · ")
          }}
        </p>
        <blockquote v-if="draft.scenes[0]?.opening">
          “{{ draft.scenes[0].opening }}”
        </blockquote>
        <small class="case-introduction__caption">教学情境示意</small>
      </section>
      <p v-if="error" role="alert">{{ error }}</p>
      <button class="case-introduction__enter" :disabled="busy" :aria-busy="busy" @click="$emit('enter')">
        {{ busy ? "正在准备…" : "开始接诊" }} <span aria-hidden="true">→</span>
      </button>
    </div>
  </main>
</template>

<style scoped>
.case-introduction-page {
  position: relative;
  isolation: isolate;
  min-height: 100dvh;
  box-sizing: border-box;
  padding: 36px 5vw 42px;
  background: #183340;
  color: #fff;
  display: flex;
  flex-direction: column;
}
.case-introduction__wallpaper {
  position: fixed;
  inset: 0;
  z-index: -2;
  background: linear-gradient(135deg, #66818d, #152c39);
}
.case-introduction__wallpaper :deep(img) {
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: center;
}
.case-introduction-page::before {
  content: "";
  position: fixed;
  inset: 0;
  z-index: -1;
  background: linear-gradient(
    180deg,
    rgba(7, 25, 34, 0.24) 0%,
    rgba(7, 25, 34, 0.08) 32%,
    rgba(7, 25, 34, 0.35) 60%,
    rgba(5, 21, 29, 0.94) 100%
  );
}
.case-introduction__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  color: #f3f7f8;
  font-size: 16px;
  letter-spacing: 2px;
}
.case-introduction__top button {
  color: inherit;
  font: inherit;
  background: none;
  border: 0;
  padding: 0;
  cursor: pointer;
}
.case-introduction__bottom {
  margin-top: auto;
  padding-top: clamp(180px, 42vh, 520px);
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 48px;
}
.case-introduction__identity {
  max-width: min(820px, 70%);
  text-shadow: 0 2px 12px #0003;
}
.case-introduction__eyebrow {
  color: #c4d8dc;
  letter-spacing: 4px;
  font-size: 14px;
  margin: 0 0 22px;
}
.case-introduction__name {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 22px;
}
h1 {
  color: white;
  font-size: clamp(36px, 3vw, 58px);
  line-height: 1.2;
  font-weight: 500;
  margin: 0;
}
.case-introduction__name span {
  font-size: clamp(18px, 1.5vw, 26px);
}
.case-introduction__details {
  color: #e3edef;
  font-size: 17px;
  margin: 20px 0 0;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
}
blockquote {
  color: white;
  font-size: clamp(20px, 1.65vw, 30px);
  line-height: 1.6;
  margin: 26px 0 20px;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}
.case-introduction__caption {
  color: #aabcc1;
  font-size: 12px;
}
.case-introduction__enter {
  flex-shrink: 0;
  min-width: 156px;
  display: flex;
  justify-content: space-between;
  gap: 20px;
  align-items: center;
  padding: 14px 20px;
  border: 2px solid #16343e;
  outline: 3px solid #85b5c4;
  outline-offset: 2px;
  border-radius: 12px;
  background: #f0faf8;
  color: #274e55;
  font: inherit;
  font-size: 17px;
  cursor: pointer;
  transition:
    background 0.2s,
    transform 0.2s;
}
.case-introduction__enter span {
  font-size: 23px;
}
.case-introduction__enter:hover {
  background: #d8f1ee;
  transform: translateY(-2px);
}
button:focus-visible,
summary:focus-visible {
  outline: 3px solid #a3e4ef;
  outline-offset: 6px;
}
@media (max-width: 700px) {
  .case-introduction-page {
    padding: 24px;
  }
  .case-introduction__bottom {
    padding-top: 35vh;
    flex-direction: column;
    align-items: stretch;
    gap: 28px;
  }
  .case-introduction__identity {
    max-width: 100%;
  }
  .case-introduction__enter {
    align-self: flex-end;
    min-width: 148px;
    padding: 12px 18px;
    font-size: 16px;
  }
  .case-introduction__top {
    font-size: 14px;
  }
}
</style>
