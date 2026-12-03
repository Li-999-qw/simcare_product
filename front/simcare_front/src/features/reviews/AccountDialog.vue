<script setup>
import { ref, onMounted } from "vue";
import { apiRequest } from "../../shared/api/auth-api";
const props = defineProps({
  account: { type: Object, required: true },
  remove: Boolean,
});
const emit = defineEmits(["close", "saved"]);
const dialog = ref(null),
  busy = ref(false),
  error = ref(""),
  reset = ref(false),
  password = ref(""),
  confirm = ref(""),
  show = ref(false),
  showConfirm = ref(false);
const draft = ref(
  Object.fromEntries(
    ["name", "studyId", "major", "phone", "gender", "note"].map((k) => [
      k,
      props.account[k] ?? "",
    ]),
  ),
);
onMounted(() => dialog.value.showModal());
async function save() {
  if (busy.value) return;
  error.value = "";
  if (!props.remove && reset.value && password.value !== confirm.value) {
    error.value = "两次密码不一致";
    return;
  }
  busy.value = true;
  try {
    const body = props.remove
      ? undefined
      : {
          ...draft.value,
          ...(reset.value
            ? { password: password.value, confirmPassword: confirm.value }
            : {}),
        };
    await apiRequest("/admin/accounts/" + props.account.id, {
      method: props.remove ? "DELETE" : "PUT",
      body,
    });
    emit("saved");
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
</script>
<template>
  <dialog
    ref="dialog"
    class="account-dialog"
    :class="{ compact: remove }"
    aria-labelledby="account-title"
    @cancel.prevent="!busy && emit('close')"
  >
    <header>
      <h2 id="account-title">{{ remove ? "删除账号" : "修改账号信息" }}</h2>
      <button aria-label="关闭" :disabled="busy" @click="emit('close')">
        ×
      </button>
    </header>
    <form @submit.prevent="save">
      <fieldset :disabled="busy">
        <template v-if="remove"
          ><p>
            确认删除<strong>{{ account.name }}</strong
            >的{{ account.roleId === 100 ? "学生" : "教师" }}账号？
          </p>
          <p>
            用户名：{{ account.username }}
            {{ account.roleId === 100 ? "学号" : "工号" }}：{{
              account.studyId || "—"
            }}
          </p></template
        >
        <template v-else
          ><p>
            {{ account.name }} · {{ account.roleId === 100 ? "学生" : "教师" }}
          </p>
          <h3>基本信息</h3>
          <div class="fields">
            <label
              >姓名<input v-model="draft.name" required maxlength="64" /></label
            ><label>用户名<input :value="account.username" readonly /></label>
            <label
              >{{ account.roleId === 100 ? "学号" : "工号"
              }}<input v-model="draft.studyId" maxlength="64" /></label
            ><label>专业<input v-model="draft.major" maxlength="128" /></label>
            <label
              >性别<select v-model="draft.gender">
                <option value="">未填写</option>
                <option value="MALE">男</option>
                <option value="FEMALE">女</option>
                <option value="UNDISCLOSED">保密</option>
              </select></label
            ><label
              >联系电话<input v-model="draft.phone" maxlength="32"
            /></label>
            <label class="note"
              >备注<textarea
                v-model="draft.note"
                maxlength="500"
                rows="3"
              ></textarea>
            </label>
          </div>
          <h3>
            <label
              >重置密码<input v-model="reset" type="checkbox" role="switch"
            /></label>
          </h3>
          <div v-if="reset" class="fields">
            <div class="secret">
              <label for="account-new">新密码</label>
              <div>
                <input
                  id="account-new"
                  v-model="password"
                  :type="show ? 'text' : 'password'"
                  required
                  minlength="8"
                  maxlength="72"
                  autocomplete="new-password"
                /><button
                  type="button"
                  :aria-label="show ? '隐藏新密码' : '显示新密码'"
                  :aria-pressed="show"
                  @click="show = !show"
                >
                  <svg
                    viewBox="0 0 24 24"
                    width="21"
                    height="21"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="1.7"
                    aria-hidden="true"
                  >
                    <path
                      d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z"
                    />
                    <circle cx="12" cy="12" r="3" />
                    <path v-if="show" d="m3 3 18 18" />
                  </svg>
                </button>
              </div>
            </div>
            <div class="secret">
              <label for="account-confirm">确认密码</label>
              <div>
                <input
                  id="account-confirm"
                  v-model="confirm"
                  :type="showConfirm ? 'text' : 'password'"
                  required
                  minlength="8"
                  maxlength="72"
                  autocomplete="new-password"
                /><button
                  type="button"
                  :aria-label="showConfirm ? '隐藏确认密码' : '显示确认密码'"
                  :aria-pressed="showConfirm"
                  @click="showConfirm = !showConfirm"
                >
                  <svg
                    viewBox="0 0 24 24"
                    width="21"
                    height="21"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="1.7"
                    aria-hidden="true"
                  >
                    <path
                      d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z"
                    />
                    <circle cx="12" cy="12" r="3" />
                    <path v-if="showConfirm" d="m3 3 18 18" />
                  </svg>
                </button>
              </div>
            </div>
          </div>
        </template>
        <p v-if="error" role="alert">{{ error }}</p>
        <footer>
          <button type="button" autofocus @click="emit('close')">取消</button
          ><button :class="remove ? 'danger' : 'primary'">
            {{ busy ? "处理中…" : remove ? "确认删除" : "保存修改" }}
          </button>
        </footer>
      </fieldset>
    </form>
  </dialog>
</template>
<style scoped>
.account-dialog {
  width: min(690px, 94vw);
  max-height: 92dvh;
  overflow: auto;
  padding: 24px 30px;
  background: linear-gradient(135deg, #202134, #141528);
  color: #f1eef9;
  border: 1px solid #636279;
  border-radius: 15px;
  font:
    16px/1.5 "Microsoft YaHei",
    sans-serif;
}
.account-dialog.compact {
  width: min(570px, 94vw);
}
.account-dialog::backdrop {
  background: #030414aa;
}
.account-dialog header,
.account-dialog h3 label,
.account-dialog footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.account-dialog header button {
  font-size: 22px;
  border: 0;
  background: none;
}
.account-dialog h2 {
  font-size: 23px;
  margin: 0;
}
.account-dialog h3 {
  font-size: 17px;
  border-top: 1px solid #414154;
  padding-top: 12px;
}
.account-dialog fieldset {
  border: 0;
  padding: 0;
  margin: 0;
  min-width: 0;
}
.fields {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px 18px;
}
.fields label {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  align-items: center;
  gap: 9px;
}
.fields .note {
  grid-column: 1/-1;
}
.account-dialog input:not([type="checkbox"]),
.account-dialog textarea,
.account-dialog select {
  min-width: 0;
  min-height: 0;
  width: 100%;
  background: #1b1d30;
  border: 1px solid #56586f;
  border-radius: 5px;
  padding: 8px;
  color: inherit;
  font: inherit;
}
.account-dialog input[readonly] {
  color: #9e9bab;
}
.account-dialog input[type="checkbox"] {
  width: 32px;
  height: 19px;
  min-height: 0;
  accent-color: #8c46e5;
}
.account-dialog footer {
  justify-content: flex-end;
  gap: 12px;
  margin-top: 20px;
}
.account-dialog button {
  background: #272838;
  color: white;
  border: 1px solid #55566b;
  border-radius: 6px;
  padding: 7px 17px;
  cursor: pointer;
}
.account-dialog .primary {
  background: #7c33da;
}
.account-dialog .danger {
  background: #cb4347;
}
.account-dialog [role="alert"] {
  color: #ffaaaa;
}
@media (max-width: 600px) {
  .fields {
    grid-template-columns: 1fr;
  }
  .account-dialog {
    padding: 18px;
  }
}
.secret > div {
  position: relative;
}
.secret input {
  padding-right: 42px !important;
}
.secret div button {
  position: absolute;
  right: 4px;
  top: 50%;
  transform: translateY(-50%);
  padding: 3px 6px;
  background: none;
  border: 0;
  color: #a4a5b9;
  display: grid;
  place-items: center;
}
</style>
