<script setup>
import { computed, nextTick, onMounted, onUnmounted, reactive, ref } from "vue";
import {
  currentUser,
  login,
  logout,
  request,
} from "../../../shared/api/auth-api";
import referenceImage from "../../../assets/login-reference.png";
import router from "../../../router";
import hospitalImage from "../../../assets/huaxi-hospital.jpg";

const registrationDialog = ref(null);
const showConfirmPassword = ref(false);
const mode = ref("login");
const isRegister = computed(() => mode.value === "register");
const isBusy = ref(false);
const isCaptchaLoading = ref(false);
const showPassword = ref(false);
const message = ref("");
const notice = ref("");
const captcha = ref(null);
const captchaError = ref("");
const form = reactive({
  username: "",
  password: "",
  confirmPassword: "",
  nickName: "",
  permissionId: 100,
  studyId: "",
  gender: "",
  phone: "",
  major: "",
  note: "",
  captchaCode: "",
});
let captchaController;
let captchaSequence = 0;
const roleName = computed(
  () =>
    ({ 100: "学生", 200: "教师", 300: "管理员" })[
      currentUser.value?.permissionId
    ] || "",
);

async function refreshCaptcha() {
  const sequence = ++captchaSequence;
  captchaController?.abort();
  captchaController = new AbortController();
  isCaptchaLoading.value = true;
  captcha.value = null;
  form.captchaCode = "";
  captchaError.value = "";
  try {
    const result = await request("/captcha", {
      signal: captchaController.signal,
    });
    if (sequence === captchaSequence) captcha.value = result;
  } catch (error) {
    if (sequence === captchaSequence) captchaError.value = error.message;
  } finally {
    if (sequence === captchaSequence) isCaptchaLoading.value = false;
  }
}

async function switchMode() {
  if (isBusy.value) return;
  mode.value = isRegister.value ? "login" : "register";
  message.value = "";
  notice.value = "";
  form.password = "";
  form.confirmPassword = "";
  showPassword.value = false;
  showConfirmPassword.value = false;
  await nextTick();
  if (isRegister.value) registrationDialog.value.showModal();
  else registrationDialog.value.close();
  if (!isRegister.value) refreshCaptcha();
}

async function submit() {
  if (isBusy.value || (!isRegister.value && !captcha.value)) return;
  message.value = "";
  notice.value = "";
  if (isRegister.value && form.password !== form.confirmPassword) {
    message.value = "两次输入的密码不一致";
    return;
  }
  if (new TextEncoder().encode(form.password).length > 72) {
    message.value = "密码最多为72字节";
    return;
  }
  isBusy.value = true;
  const credentials = {
    username: form.username.trim(),
    password: form.password,
  };
  try {
    if (isRegister.value) {
      await request("/register", {
        body: {
          ...credentials,
          confirmPassword: form.confirmPassword,
          nickName: form.nickName.trim(),
          permissionId: Number(form.permissionId),
          studyId: form.studyId,
          gender: form.gender,
          phone: form.phone,
          major: form.major,
          note: form.note,
        },
      });
      mode.value = "login";
      notice.value =
        form.permissionId === 200
          ? "教师注册申请已提交，审核通过后即可登录"
          : "注册成功，请使用新账号登录";
      await nextTick();
      registrationDialog.value.close();
      form.password = "";
      form.confirmPassword = "";
      await refreshCaptcha();
    } else {
      await login({
        ...credentials,
        captchaId: captcha.value.captchaId,
        captchaCode: form.captchaCode,
      });
      if (currentUser.value?.permissionId === 100)
        await router.replace("/student");
      else if (currentUser.value?.permissionId === 200)
        await router.push("/teacher/cases");
      else if (currentUser.value?.permissionId === 300)
        await router.replace("/admin/reviews");
      form.password = "";
      form.confirmPassword = "";
    }
  } catch (error) {
    message.value = error.message;
    if (!isRegister.value) await refreshCaptcha();
  } finally {
    isBusy.value = false;
  }
}

async function signOut() {
  isBusy.value = true;
  message.value = "";
  try {
    await logout();
    await refreshCaptcha();
  } catch (error) {
    message.value = error.message;
  } finally {
    isBusy.value = false;
  }
}

onMounted(refreshCaptcha);
onUnmounted(() => {
  captchaSequence++;
  captchaController?.abort();
});
</script>

<template>
  <div class="auth-page">
    <dialog
      ref="registrationDialog"
      class="registration-dialog"
      aria-labelledby="registration-title"
      @cancel.prevent="switchMode"
    >
      <div id="registration-content"></div>
    </dialog>
    <header
      class="brand-header"
      :style="{ '--hospital-background': 'url(' + hospitalImage + ')' }"
    >
      <div class="brand">
        <div
          class="brand-marks"
          role="img"
          aria-label="四川大学与华西医院标志"
          :style="{ backgroundImage: 'url(' + referenceImage + ')' }"
        ></div>
        <div class="brand-copy">
          <div class="institution">四川大学华西临床医学院 / 华西医院</div>
          <div class="system-name">临床思维训练系统</div>
        </div>
      </div>
    </header>

    <main class="auth-card">
      <section class="clinical-panel" aria-label="在真实情境中训练临床思维">
        <img
          :src="referenceImage"
          alt="医生在诊室与患者交流，在真实情境中训练临床思维，问诊、检查、诊断、处置、反馈"
        />
      </section>
      <section class="form-panel">
        <template v-if="currentUser">
          <div class="welcome-symbol" aria-hidden="true">✓</div>
          <h1>欢迎，{{ currentUser.nickName }}</h1>
          <p class="subtitle">开启你的临床学习与教学</p>
          <dl class="account-summary">
            <div>
              <dt>登录账号</dt>
              <dd>{{ currentUser.username }}</dd>
            </div>
            <div>
              <dt>当前身份</dt>
              <dd>{{ roleName }}</dd>
            </div>
          </dl>
          <p v-if="message" class="feedback feedback--error" role="alert">
            {{ message }}
          </p>
          <button class="primary-button" :disabled="isBusy" @click="signOut">
            {{ isBusy ? "正在退出…" : "退出登录" }}
          </button>
        </template>
        <template v-else>
          <div v-if="isRegister" aria-hidden="true" inert>
            <h1>欢迎登录</h1>
            <p class="subtitle">开启你的临床学习与教学</p>
            <div class="fields">
              <div class="field">
                <label>用户名</label
                ><input
                  :value="form.username"
                  placeholder="请输入用户名"
                  readonly
                  tabindex="-1"
                />
              </div>
              <div class="field">
                <label>密码</label
                ><input placeholder="请输入密码" readonly tabindex="-1" />
              </div>
              <div class="field">
                <label>验证码</label>
                <div class="captcha-row">
                  <input placeholder="请输入验证码" readonly tabindex="-1" />
                  <div class="captcha-image">
                    <img v-if="captcha" :src="captcha.image" alt="" />
                  </div>
                </div>
              </div>
            </div>
            <button class="primary-button" type="button" tabindex="-1">
              登 录
            </button>
            <p class="switch-mode">
              还没有账号？<button type="button" tabindex="-1">注册账号</button>
            </p>
            <p class="support">账号使用遇到问题，请联系教学管理员</p>
          </div>
          <Teleport defer to="#registration-content" :disabled="!isRegister">
            <div :class="{ 'registration-form': isRegister }">
              <h1 :id="isRegister ? 'registration-title' : undefined">
                {{ isRegister ? "创建账号" : "欢迎登录" }}
              </h1>
              <p class="subtitle">
                {{
                  isRegister ? "加入临床学习与教学" : "开启你的临床学习与教学"
                }}
              </p>
              <form @submit.prevent="submit">
                <fieldset :disabled="isBusy">
                  <div v-if="isRegister" class="role-row">
                    <span class="role-label">注册身份</span>
                    <div class="role-picker" role="group" aria-label="注册身份">
                      <label :class="{ selected: form.permissionId === 100 }"
                        ><input
                          v-model="form.permissionId"
                          type="radio"
                          :value="100"
                          name="role"
                        />学生</label
                      >
                      <label :class="{ selected: form.permissionId === 200 }"
                        ><input
                          v-model="form.permissionId"
                          type="radio"
                          :value="200"
                          name="role"
                        />教师</label
                      >
                    </div>
                  </div>
                  <div
                    class="fields"
                    :class="{ 'fields--register': isRegister }"
                  >
                    <div class="field">
                      <label for="username">用户名</label>
                      <div class="input-wrap">
                        <span class="input-icon" aria-hidden="true"></span
                        ><input
                          id="username"
                          v-model="form.username"
                          name="username"
                          autocomplete="username"
                          placeholder="请输入用户名"
                          maxlength="64"
                          required
                        />
                      </div>
                    </div>
                    <div v-if="isRegister" class="field">
                      <label for="nick-name">姓名</label>
                      <input
                        id="nick-name"
                        v-model="form.nickName"
                        autocomplete="name"
                        placeholder="请输入真实姓名"
                        maxlength="64"
                        required
                      />
                    </div>
                    <div class="field">
                      <label for="password">密码</label>
                      <div class="input-wrap">
                        <span
                          class="input-icon lock-icon"
                          aria-hidden="true"
                        ></span>
                        <input
                          id="password"
                          v-model="form.password"
                          :type="showPassword ? 'text' : 'password'"
                          :autocomplete="
                            isRegister ? 'new-password' : 'current-password'
                          "
                          :minlength="isRegister ? 8 : undefined"
                          maxlength="72"
                          :placeholder="
                            isRegister ? '至少8位密码' : '请输入密码'
                          "
                          required
                        />
                        <button
                          class="visibility-button"
                          type="button"
                          :aria-label="showPassword ? '隐藏密码' : '显示密码'"
                          :aria-pressed="showPassword"
                          @click="showPassword = !showPassword"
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
                            <path v-if="showPassword" d="m3 3 18 18" />
                          </svg>
                        </button>
                      </div>
                    </div>
                    <div v-if="isRegister" class="field">
                      <label for="confirm-password">确认密码</label>
                      <div class="input-wrap">
                        <input
                          id="confirm-password"
                          v-model="form.confirmPassword"
                          :type="showConfirmPassword ? 'text' : 'password'"
                          autocomplete="new-password"
                          placeholder="请再次输入密码"
                          minlength="8"
                          maxlength="72"
                          required
                        />
                        <button
                          class="visibility-button"
                          type="button"
                          :aria-label="
                            showConfirmPassword
                              ? '隐藏确认密码'
                              : '显示确认密码'
                          "
                          :aria-pressed="showConfirmPassword"
                          @click="showConfirmPassword = !showConfirmPassword"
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
                            <path v-if="showConfirmPassword" d="m3 3 18 18" />
                          </svg>
                        </button>
                      </div>
                    </div>
                  </div>
                  <section
                    v-if="isRegister"
                    class="optional-details"
                    aria-labelledby="profile-title"
                  >
                    <h2 id="profile-title">个人资料</h2>
                    <div class="fields fields--register">
                      <div class="field">
                        <label for="study-id">{{
                          form.permissionId === 100 ? "学号" : "工号"
                        }}</label
                        ><input
                          id="study-id"
                          v-model="form.studyId"
                          maxlength="64"
                          :placeholder="
                            form.permissionId === 100
                              ? '请输入完整学号'
                              : '请输入完整工号'
                          "
                        />
                      </div>
                      <div class="field">
                        <span id="gender-label" class="field-label">性别</span>
                        <div
                          class="gender-options"
                          role="group"
                          aria-labelledby="gender-label"
                        >
                          <label
                            ><input
                              v-model="form.gender"
                              type="radio"
                              name="gender"
                              value="MALE"
                            />男</label
                          >
                          <label
                            ><input
                              v-model="form.gender"
                              type="radio"
                              name="gender"
                              value="FEMALE"
                            />女</label
                          >
                          <label
                            ><input
                              v-model="form.gender"
                              type="radio"
                              name="gender"
                              value=""
                            />不填写</label
                          >
                        </div>
                      </div>
                      <div class="field">
                        <label for="phone">联系电话</label
                        ><input
                          id="phone"
                          v-model="form.phone"
                          type="tel"
                          autocomplete="tel"
                          placeholder="请输入联系电话"
                          maxlength="32"
                        />
                      </div>
                      <div class="field">
                        <label for="major">专业</label
                        ><input
                          id="major"
                          v-model="form.major"
                          maxlength="128"
                          placeholder="请输入专业"
                        />
                      </div>
                      <div class="field field--wide">
                        <label for="note">备注</label
                        ><textarea
                          id="note"
                          v-model="form.note"
                          maxlength="500"
                          placeholder="其他需要说明的信息"
                          rows="2"
                        ></textarea>
                      </div>
                    </div>
                  </section>
                  <div v-if="!isRegister" class="field captcha-field">
                    <label for="captcha-code">验证码</label>
                    <div class="captcha-row">
                      <input
                        id="captcha-code"
                        v-model="form.captchaCode"
                        inputmode="numeric"
                        autocomplete="off"
                        :placeholder="
                          isRegister ? '请输入4位验证码' : '请输入验证码'
                        "
                        pattern="[0-9]{4}"
                        maxlength="4"
                        required
                      />
                      <button
                        class="captcha-image"
                        type="button"
                        aria-label="点击验证码换图"
                        :disabled="isCaptchaLoading"
                        @click="refreshCaptcha"
                      >
                        <img
                          v-if="captcha"
                          :src="captcha.image"
                          alt="验证码，点击换图"
                        />
                        <span v-else>{{
                          isCaptchaLoading ? "加载中…" : "点击重试"
                        }}</span>
                      </button>
                    </div>
                    <p v-if="captchaError" class="field-error" role="alert">
                      {{ captchaError }}
                    </p>
                  </div>
                  <p
                    v-if="message"
                    class="feedback feedback--error"
                    role="alert"
                  >
                    {{ message }}
                  </p>
                  <p
                    v-if="notice"
                    class="feedback feedback--success"
                    role="status"
                  >
                    {{ notice }}
                  </p>
                  <button
                    class="primary-button"
                    type="submit"
                    :disabled="
                      isBusy || (!isRegister && (!captcha || isCaptchaLoading))
                    "
                  >
                    {{
                      isBusy ? "正在提交…" : isRegister ? "创建账号" : "登 录"
                    }}
                  </button>
                </fieldset>
              </form>
              <p class="switch-mode">
                {{ isRegister ? "已有账号？" : "还没有账号？"
                }}<button type="button" :disabled="isBusy" @click="switchMode">
                  {{ isRegister ? "立即登录" : "注册账号" }}
                </button>
              </p>
              <p v-if="!isRegister" class="support">
                账号使用遇到问题，请联系教学管理员
              </p>
            </div>
          </Teleport>
        </template>
      </section>
    </main>
  </div>
</template>

<style>
:root {
  font-family: system-ui, "Microsoft YaHei", "PingFang SC", sans-serif;
  color: #242d34;
  background: #f6f5f4;
  font-synthesis: none;
  --wine: #8b283e;
  --border: #cbd0d5;
  --muted: #777e86;
}
* {
  box-sizing: border-box;
}
body {
  margin: 0;
}
button,
input,
select,
textarea {
  font: inherit;
}
button {
  cursor: pointer;
}
button:disabled {
  cursor: not-allowed;
  opacity: 0.6;
}
button,
input,
select,
textarea {
  -webkit-tap-highlight-color: transparent;
}
:focus-visible {
  outline: 3px solid #a95469;
  outline-offset: 3px;
}
.auth-page {
  max-width: 1760px;
  margin: auto;
  padding: 28px 3% 24px;
  min-height: 100vh;
}
.brand-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  margin: 0 10px 58px;
}
.brand {
  display: flex;
  align-items: center;
  gap: 24px;
}
.brand-marks {
  width: 150px;
  height: 66px;
  flex-shrink: 0;
  background-size: 1254px 802px;
  background-position: -57px -20px;
  background-repeat: no-repeat;
}
.brand-copy {
  border-left: 1px solid #aeb1b5;
  padding-left: 24px;
}
.institution {
  font-weight: 700;
  font-size: clamp(16px, 1.8vw, 27px);
}
.system-name {
  font-size: clamp(14px, 1.45vw, 21px);
  margin-top: 5px;
  font-weight: 600;
}

.auth-card {
  margin-top: 24px;
  display: grid;
  grid-template-columns: 65% 35%;
  border-radius: 24px;
  overflow: hidden;
  background: white;
  box-shadow: 0 8px 26px #242d3410;
  border: 2px solid white;
  min-height: 630px;
}
.clinical-panel {
  position: relative;
  overflow: hidden;
  min-height: 630px;
  background: #d0d9da;
}
.clinical-panel img {
  position: absolute;
  max-width: none;
  width: 193.58%;
  height: 137.02%;
  left: -7.65%;
  top: -23.22%;
}
.form-panel {
  align-self: center;
  padding: 44px 9.2%;
}
h1 {
  font-size: clamp(32px, 3.25vw, 48px);
  line-height: 1.2;
  margin: 0 0 10px;
  font-weight: 750;
  letter-spacing: -1px;
}
.subtitle {
  color: var(--muted);
  font-size: clamp(16px, 1.5vw, 21px);
  margin: 0 0 30px;
}
fieldset {
  border: 0;
  padding: 0;
  margin: 0;
  min-width: 0;
}
.fields {
  display: grid;
  gap: 20px;
}
.field {
  min-width: 0;
}
.field label {
  display: block;
  font-weight: 600;
  font-size: 16px;
  margin-bottom: 10px;
  color: #292c30;
}
input:not([type="radio"]),
select,
textarea {
  width: 100%;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: white;
  color: #242d34;
  padding: 13px 16px;
  min-height: 49px;
  transition: border-color 0.15s;
}
input::placeholder {
  color: #92979e;
}
input:focus,
select:focus,
textarea:focus {
  border-color: var(--wine);
}
.input-wrap {
  position: relative;
}
.input-wrap input {
  padding-left: 45px;
  padding-right: 58px;
}
.input-icon {
  position: absolute;
  top: 11px;
  left: 17px;
  color: #858b91;
  font-size: 23px;
  line-height: 25px;
}
.visibility-button {
  position: absolute;
  top: 8px;
  right: 8px;
  border: 0;
  background: none;
  color: #777e86;
  font-size: 12px;
  padding: 10px 6px;
}
.captcha-field {
  margin-top: 20px;
}
.captcha-row {
  display: grid;
  grid-template-columns: minmax(100px, 1fr) minmax(100px, 0.85fr);
  gap: 12px;
}
.captcha-image {
  border: 0;
  padding: 0;
  border-radius: 7px;
  overflow: hidden;
  background: #fbf3e3;
  color: var(--muted);
  min-width: 0;
}
.captcha-image img {
  display: block;
  width: 100%;
  height: 49px;
  object-fit: fill;
}

.primary-button {
  margin-top: 28px;
  width: 100%;
  padding: 14px;
  min-height: 54px;
  border: 0;
  background: linear-gradient(115deg, #8d2c43, #812337);
  color: white;
  font-size: 21px;
  font-weight: 650;
  border-radius: 8px;
}
.primary-button:hover:not(:disabled) {
  background: #752037;
}
.switch-mode {
  display: flex;
  justify-content: center;
  gap: 10px;
  align-items: center;
  margin: 24px 0 28px;
  color: var(--muted);
  font-size: 17px;
}
.switch-mode button {
  border: 0;
  background: none;
  color: var(--wine);
  font-weight: 700;
  padding: 5px;
  font-size: inherit;
}
.support {
  text-align: center;
  color: var(--muted);
  font-size: 14px;
  margin: 0;
}

.feedback,
.field-error {
  font-size: 14px;
  line-height: 1.6;
}
.feedback {
  padding: 10px 12px;
  border-radius: 6px;
  margin-bottom: 0;
}
.feedback--error {
  color: #92233d;
  background: #fff0f2;
}
.feedback--success {
  color: #316c4b;
  background: #eef8f1;
}
.field-error {
  color: #92233d;
  margin-bottom: 0;
}
.role-picker {
  display: flex;
  gap: 12px;
  margin-bottom: 22px;
}
.role-picker label {
  flex: 1;
  padding: 12px;
  border: 1px solid var(--border);
  border-radius: 8px;
  cursor: pointer;
  text-align: center;
}
.role-picker label.selected {
  background: #fcf3f5;
  border-color: var(--wine);
  color: var(--wine);
}
.role-picker input {
  accent-color: var(--wine);
  margin-right: 9px;
}
.fields--register {
  grid-template-columns: 1fr 1fr;
  gap: 16px;
}

.optional-details {
  margin-top: 20px;
}
.optional-details summary {
  color: #59626b;
  cursor: pointer;
  font-size: 14px;
}
.optional-details summary span {
  margin-left: 8px;
  color: #91979d;
}
.optional-details .fields {
  margin-top: 18px;
}
.field--wide {
  grid-column: 1 / -1;
}
.welcome-symbol {
  color: var(--wine);
  background: #f9ecef;
  border-radius: 50%;
  width: 56px;
  height: 56px;
  display: grid;
  place-items: center;
  font-size: 28px;
  margin-bottom: 24px;
}
.account-summary {
  margin: 32px 0;
}
.account-summary div {
  display: flex;
  justify-content: space-between;
  border-bottom: 1px solid #eee;
  padding: 16px 0;
  gap: 16px;
}
.account-summary dt {
  color: var(--muted);
}
.account-summary dd {
  margin: 0;
  overflow-wrap: anywhere;
}
@media (min-width: 1450px) {
  .auth-card,
  .clinical-panel {
    min-height: 730px;
  }
}
@media (max-width: 1050px) {
  .auth-page {
    padding: 24px;
  }
  .brand-header {
    margin-bottom: 0;
  }
  .brand {
    gap: 15px;
  }
  .brand-copy {
    padding-left: 15px;
  }
  .brand-marks {
    width: 130px;
  }
  .auth-card {
    grid-template-columns: 55% 45%;
  }
  .form-panel {
    padding: 34px 7%;
  }
}
@media (max-width: 760px) {
  .auth-page {
    padding: 20px 16px;
  }
  .brand-header {
    margin: 0 0 28px;
  }
  .brand {
    gap: 10px;
  }
  .brand-marks {
    width: 77px;
    height: 40px;
    background-size: 705.6px 451.35px;
    background-position: -34px -12px;
  }
  .brand-copy {
    padding-left: 10px;
  }
  .institution {
    font-size: 14px;
    max-width: 220px;
  }
  .system-name {
    font-size: 12px;
  }

  .auth-card {
    display: block;
    min-height: 0;
    border-radius: 18px;
  }
  .clinical-panel {
    display: none;
  }
  .form-panel {
    padding: 36px 24px;
  }
  h1 {
    font-size: 34px;
  }
  .subtitle {
    margin-bottom: 28px;
  }

  .fields--register {
    grid-template-columns: 1fr;
  }
  .captcha-row {
    gap: 8px;
    grid-template-columns: minmax(90px, 1fr) minmax(90px, 0.85fr);
  }
}
</style>

<style>
.input-icon::before {
  content: "";
  display: block;
  width: 8px;
  height: 8px;
  border: 1.5px solid currentColor;
  border-radius: 50%;
  margin: 0 auto 2px;
}
.input-icon::after {
  content: "";
  display: block;
  width: 16px;
  height: 9px;
  border: 1.5px solid currentColor;
  border-radius: 8px 8px 2px 2px;
}
.lock-icon::before {
  border-radius: 5px 5px 0 0;
  border-bottom: 0;
  margin-bottom: 0;
}
.lock-icon::after {
  height: 12px;
  border-radius: 2px;
}
</style>

<style>
body:has(.registration-dialog[open]) {
  overflow: hidden;
}
.registration-dialog {
  border: 0;
  padding: 0;
  width: min(650px, calc(100vw - 32px));
  max-height: calc(100dvh - 24px);
  margin: auto;
  border-radius: 18px;
  background: #fff;
  color: #252c30;
  box-shadow: 0 12px 50px #242d3425;
  overflow-y: auto;
}
.registration-dialog::backdrop {
  background: rgba(242, 240, 240, 0.4);
  backdrop-filter: blur(1px);
}
.registration-form {
  padding: 22px 32px 18px;
}
.registration-form h1 {
  font-size: 28px;
  letter-spacing: -0.5px;
  margin-bottom: 4px;
}
.registration-form .subtitle {
  font-size: 14px;
  margin-bottom: 16px;
}
.role-row {
  display: flex;
  align-items: center;
  gap: 24px;
  margin-bottom: 14px;
}
.role-label {
  font-size: 15px;
  font-weight: 600;
}
.registration-form .role-picker {
  width: 204px;
  gap: 0;
  margin: 0;
  border-radius: 7px;
  background: #f0eded;
}
.registration-form .role-picker label {
  position: relative;
  border: 1px solid transparent;
  font-size: 15px;
  padding: 7px 12px;
  border-radius: 7px;
}
.registration-form .role-picker label.selected {
  color: var(--wine);
  border-color: #a44a5c;
  background: #fff;
  font-weight: 600;
}
.registration-form .role-picker input {
  position: absolute;
  opacity: 0;
  width: 1px;
  height: 1px;
}
.registration-form .role-picker label:has(input:focus-visible) {
  outline: 3px solid #a95469;
  outline-offset: 2px;
}
.registration-form .fields--register {
  grid-template-columns: 1fr 1fr;
  column-gap: 22px;
  row-gap: 12px;
}
.registration-form .field label,
.registration-form .field-label {
  display: block;
  font-size: 14px;
  font-weight: 600;
  margin-bottom: 6px;
  color: #292c30;
}
.registration-form input:not([type="radio"]),
.registration-form textarea {
  min-height: 38px;
  padding: 8px 12px;
  border-radius: 6px;
  font-size: 14px;
  background: #ffffffb0;
}
.registration-form .input-icon {
  display: none;
}
.registration-form .input-wrap input {
  padding-left: 12px;
  padding-right: 40px;
}
.visibility-button {
  display: grid;
  place-items: center;
  padding: 6px;
  top: 8px;
}
.registration-form .visibility-button {
  top: 3px;
}
.registration-form .optional-details {
  background: #f6f3f4;
  border-radius: 10px;
  padding: 14px 20px;
  margin: 18px -6px 16px;
}
.registration-form .optional-details h2 {
  margin: 0 0 12px;
  font-size: 18px;
  font-weight: 600;
}
.registration-form .optional-details .fields {
  margin-top: 0;
}
.registration-form textarea {
  height: 54px;
  min-height: 54px;
  resize: vertical;
}
.registration-form .gender-options {
  display: flex;
  align-items: center;
  gap: 16px;
  min-height: 38px;
}
.registration-form .gender-options label {
  display: flex;
  align-items: center;
  gap: 5px;
  margin: 0;
  font-weight: 400;
  white-space: nowrap;
  cursor: pointer;
}
.gender-options input {
  margin: 0;
  accent-color: var(--wine);
}

.registration-form .primary-button {
  display: block;
  width: 250px;
  max-width: 100%;
  margin: 18px auto 0;
  min-height: 42px;
  padding: 8px;
  font-size: 17px;
  font-weight: 500;
  background: linear-gradient(110deg, #843044, #974754);
}
.registration-form .switch-mode {
  margin: 8px 0 0;
  gap: 4px;
  font-size: 14px;
}
@media (max-width: 600px) {
  .registration-dialog {
    width: calc(100vw - 24px);
    max-height: calc(100dvh - 24px);
    border-radius: 14px;
  }
  .registration-form {
    padding: 22px 20px 18px;
  }
  .registration-form h1 {
    font-size: 26px;
  }
  .role-row {
    gap: 16px;
  }
  .role-label {
    white-space: nowrap;
  }
  .registration-form .role-picker {
    flex: 1;
  }
  .registration-form .fields--register {
    grid-template-columns: 1fr;
    gap: 12px;
  }
  .registration-form .optional-details {
    padding: 14px;
    margin: 18px -4px 16px;
  }
}

@media (min-width: 601px) and (max-height: 800px) {
  .registration-form {
    padding: 14px 28px 12px;
  }
  .registration-form h1 {
    font-size: 25px;
    margin-bottom: 2px;
  }
  .registration-form .subtitle {
    font-size: 13px;
    margin-bottom: 10px;
  }
  .role-row {
    margin-bottom: 10px;
  }
  .registration-form .role-picker label {
    padding: 5px 10px;
    font-size: 14px;
  }
  .registration-form .fields--register {
    row-gap: 8px;
  }
  .registration-form .field label,
  .registration-form .field-label {
    font-size: 13px;
    line-height: 17px;
    margin-bottom: 4px;
  }
  .registration-form input:not([type="radio"]) {
    min-height: 32px;
    height: 32px;
    padding: 6px 10px;
    font-size: 13px;
  }
  .registration-form .visibility-button {
    top: 0;
  }
  .registration-form .optional-details {
    margin-top: 12px;
    margin-bottom: 12px;
    padding: 10px 16px;
  }
  .registration-form .optional-details h2 {
    font-size: 16px;
    margin-bottom: 8px;
  }
  .registration-form .gender-options {
    min-height: 32px;
  }
  .registration-form .gender-options label {
    margin-bottom: 0;
  }
  .registration-form textarea {
    min-height: 40px;
    height: 40px;
    font-size: 13px;
    padding: 6px 10px;
  }

  .registration-form .primary-button {
    margin-top: 12px;
    min-height: 36px;
    padding: 6px;
    font-size: 16px;
  }
  .registration-form .switch-mode {
    margin-top: 6px;
    font-size: 13px;
  }
}
</style>

<style>
.auth-page {
  padding-top: 0;
}
.brand-header {
  position: relative;
  isolation: isolate;
  margin: 0;
  min-height: 136px;
  padding: 22px 10px;
  color: #fff;
}
.brand-header::before {
  content: "";
  position: absolute;
  z-index: -1;
  top: 0;
  bottom: 0;
  left: 50%;
  width: 100vw;
  transform: translateX(-50%);
  background-color: #072d47;
  background-image:
    linear-gradient(
      90deg,
      #072d47 0%,
      #072d47 49%,
      #072d470d 72%,
      #072d47bf 100%
    ),
    var(--hospital-background);
  background-repeat: no-repeat;
  background-size:
    100% 100%,
    auto 350px;
  background-position:
    center,
    right 12% center;
}
.brand-header .brand-marks {
  background-color: #f6f5f4;
  border-radius: 8px;
  box-shadow: 0 0 0 5px #f6f5f4;
}
.brand-header .brand-copy {
  border-color: #ffffff70;
  text-shadow: 0 1px 3px #00152699;
}
.brand-header .system-name {
  color: #e6f1f8;
}

@media (max-width: 1050px) {
  .brand-header {
    margin-bottom: 0;
  }
  .brand-header::before {
    background-position:
      center,
      right -60px center;
  }
}
@media (max-width: 760px) {
  .brand-header {
    margin: 0;
    padding: 20px 4px;
    min-height: 105px;
  }
  .brand-header::before {
    background-image:
      linear-gradient(90deg, #072d47 0%, #072d47ed 55%, #072d4770 100%),
      var(--hospital-background);
    background-size:
      100% 100%,
      auto 240px;
    background-position:
      center,
      right -90px center;
  }
}

.brand-header::before {
  background-image: none;
}
.brand-header::after {
  content: "";
  position: absolute;
  z-index: -1;
  right: -10px;
  top: 0;
  bottom: 0;
  width: min(600px, 48vw);
  background:
    linear-gradient(#072d4733, #072d4766),
    var(--hospital-background) center 45% / cover no-repeat;
  mask-image: linear-gradient(
    90deg,
    transparent,
    black 25%,
    black 78%,
    transparent
  );
}
@media (max-width: 760px) {
  .brand-header::after {
    right: -16px;
    width: 65vw;
    opacity: 0.5;
  }
}
</style>
