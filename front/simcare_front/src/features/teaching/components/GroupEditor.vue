<script setup>
import { onMounted, ref, reactive } from "vue";
import { GROUP_ICONS } from "../icons";
import GroupIcon from "./GroupIcon.vue";
import { apiRequest, currentUser } from "../../../shared/api/auth-api";
const props = defineProps({ group: { type: Object, default: null } });
const emit = defineEmits(["close", "saved"]);
const dialog = ref(null);
const fileInput = ref(null);
const busy = ref(false);
const error = ref("");
const tab = ref("library");
const draft = reactive({
  name: props.group?.name || "",
  note: props.group?.note || "",
  iconKey: props.group?.iconKey || "bone",
  iconImage: props.group?.iconImage || null,
});
onMounted(() => dialog.value.showModal());
function close() {
  if (!busy.value) emit("close");
}
function pick(key) {
  draft.iconKey = key;
  draft.iconImage = null;
}
async function upload(event) {
  const file = event.target.files?.[0];
  event.target.value = "";
  if (!file) return;
  error.value = "";
  if (
    !["image/png", "image/jpeg"].includes(file.type) ||
    file.size > 2 * 1024 * 1024
  ) {
    error.value = "请选择2MB以内的PNG或JPG图片";
    return;
  }
  busy.value = true;
  try {
    draft.iconImage = await new Promise((resolve, reject) => {
      const reader = new FileReader();
      reader.onload = () => resolve(reader.result);
      reader.onerror = () => reject(new Error("图片读取失败，请重试"));
      reader.readAsDataURL(file);
    });
    tab.value = "upload";
  } catch (failure) {
    error.value = failure.message;
  } finally {
    busy.value = false;
  }
}
async function save() {
  if (busy.value) return;
  error.value = "";
  busy.value = true;
  try {
    const group = await apiRequest(
      "/teaching-groups" + (props.group ? "/" + props.group.id : ""),
      {
        method: props.group ? "PUT" : "POST",
        body: { ...draft, name: draft.name.trim() },
      },
    );
    emit("saved", group);
  } catch (failure) {
    error.value = failure.message;
  } finally {
    busy.value = false;
  }
}
</script>
<template>
  <dialog
    ref="dialog"
    class="teacher-dialog editor-dialog"
    aria-labelledby="group-editor-title"
    @cancel.prevent="close"
  >
    <div class="dialog-heading">
      <h2 id="group-editor-title">
        <span class="accent-symbol"
          ><svg
            class="line-glyph"
            viewBox="0 0 32 32"
            fill="none"
            stroke="currentColor"
            stroke-width="1.6"
            aria-hidden="true"
          >
            <circle cx="16" cy="10" r="5" />
            <path
              d="M7 28v-4a9 9 0 0 1 18 0v4M5 8a4 4 0 0 0 0 8m22-8a4 4 0 0 1 0 8M2 26v-4a6 6 0 0 1 3-5m25 9v-4a6 6 0 0 0-3-5"
            /></svg></span
        >{{ group ? "编辑教学组" : "创建教学组" }}
      </h2>
      <button
        class="close-button"
        aria-label="关闭"
        :disabled="busy"
        @click="close"
      >
        ×
      </button>
    </div>
    <p class="teacher-owner">
      负责教师：{{ currentUser?.nickName }}（当前账号）
    </p>
    <form @submit.prevent="save">
      <fieldset :disabled="busy">
        <label class="editor-label" for="group-name"
          >教学组名称 <span class="required">*</span></label
        >
        <div class="counted-field">
          <input
            id="group-name"
            v-model="draft.name"
            required
            maxlength="128"
            placeholder="请输入教学组名称"
          /><span>{{ draft.name.length }} / 128</span>
        </div>
        <p class="editor-label">教学组图标</p>
        <div class="icon-picker">
          <div class="icon-preview">
            <GroupIcon
              :icon-key="draft.iconKey"
              :image="draft.iconImage"
            /><span>当前图标</span>
          </div>
          <div class="icon-options">
            <div class="tab-buttons">
              <button
                type="button"
                :class="{ active: tab === 'library' }"
                @click="tab = 'library'"
              >
                图标库</button
              ><button
                type="button"
                :class="{ active: tab === 'upload' }"
                @click="tab = 'upload'"
              >
                上传图片
              </button>
            </div>
            <div v-if="tab === 'library'" class="icon-library">
              <button
                v-for="icon in GROUP_ICONS"
                :key="icon.key"
                type="button"
                :aria-label="icon.label"
                :aria-pressed="!draft.iconImage && draft.iconKey === icon.key"
                :class="{
                  chosen: !draft.iconImage && draft.iconKey === icon.key,
                }"
                @click="pick(icon.key)"
              >
                <GroupIcon :icon-key="icon.key" /><span
                  v-if="!draft.iconImage && draft.iconKey === icon.key"
                  class="selected-dot"
                  >✓</span
                >
              </button>
            </div>
            <button
              v-else
              type="button"
              class="upload-area"
              @click="fileInput.click()"
            >
              <span>↑</span>点击选择本地图片
            </button>
            <div class="upload-help">
              <p>
                也可上传本地图片作为教学组图标<small
                  >支持 PNG、JPG，最大2MB，建议正方形图片</small
                >
              </p>
              <button
                class="outline-purple"
                type="button"
                @click="fileInput.click()"
              >
                ↑ 上传图片
              </button>
            </div>
            <input
              ref="fileInput"
              type="file"
              accept="image/png,image/jpeg"
              hidden
              @change="upload"
            />
          </div>
        </div>
        <label class="editor-label" for="group-note">备注</label>
        <div class="counted-field">
          <textarea
            id="group-note"
            v-model="draft.note"
            maxlength="500"
            rows="3"
            placeholder="请输入教学组说明"
          ></textarea
          ><span>{{ draft.note.length }} / 500</span>
        </div>
        <p v-if="error" class="teacher-error" role="alert">{{ error }}</p>
        <div class="dialog-actions">
          <button type="button" @click="close">取消</button
          ><button class="purple-button" type="submit">
            {{ busy ? "保存中…" : group ? "保存修改" : "创建教学组" }}
          </button>
        </div>
      </fieldset>
    </form>
  </dialog>
</template>
