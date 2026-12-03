<script setup>
import { ref } from "vue";
import { caseApi, readFile } from "./case-api";
import CaseImage from "./CaseImage.vue";
import CaseModal from "./CaseModal.vue";
defineProps({
  modelValue: { type: String, default: "" },
  label: { type: String, default: "上传图片" },
});
const emit = defineEmits(["update:modelValue"]);
const busy = ref(false),
  error = ref("");
async function upload(event) {
  const file = event.target.files[0];
  if (!file) return;
  busy.value = true;
  error.value = "";
  try {
    await validateImage(file);
    emit(
      "update:modelValue",
      await caseApi("/media", { body: await readFile(file) }),
    );
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
    event.target.value = "";
  }
}
async function validateImage(file) {
  if (file.size > 5 * 1024 * 1024)
    throw new Error("图片不能超过 5MB，请压缩后重新上传。");
  if (!["image/png", "image/jpeg"].includes(file.type))
    throw new Error("请选择 PNG 或 JPEG 格式的图片。");
  const url = window.URL.createObjectURL(file);
  try {
    const image = new window.Image();
    await new Promise((resolve, reject) => {
      image.onload = resolve;
      image.onerror = () =>
        reject(new Error("图片无法读取，请选择有效的图片。"));
      image.src = url;
    });
    if (image.naturalWidth > 4096 || image.naturalHeight > 4096)
      throw new Error(
        "图片宽度和高度均不能超过 4096 像素，请调整尺寸后重新上传。",
      );
  } finally {
    window.URL.revokeObjectURL(url);
  }
}
</script>
<template>
  <div class="image-upload">
    <div class="image-preview"><CaseImage :image="modelValue" /></div>
    <label class="upload-control"
      >{{ busy ? "上传中…" : label
      }}<input
        type="file"
        accept="image/png,image/jpeg"
        :disabled="busy"
        @change="upload"
    /></label>
    <CaseModal v-if="error" label="图片上传提示" @close="error = ''">
      <section class="author-confirm image-upload-alert">
        <h2>图片上传提示</h2>
        <p role="alert">{{ error }}</p>
        <footer>
          <button type="button" class="primary" @click="error = ''">
            我知道了
          </button>
        </footer>
      </section>
    </CaseModal>
  </div>
</template>
<style scoped>
.image-upload-alert {
  text-align: left;
}
.image-upload-alert p {
  line-height: 1.7;
  color: #52657b;
}
</style>
