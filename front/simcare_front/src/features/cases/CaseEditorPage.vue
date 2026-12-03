<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from "vue";
import {
  onBeforeRouteLeave,
  onBeforeRouteUpdate,
  useRoute,
  useRouter,
} from "vue-router";
import {
  caseApi,
  downloadTemplate,
  newDraft,
  mergeWordDraft,
  readFile,
  scoreTotal,
} from "./case-api";
import CaseModal from "./CaseModal.vue";
import CaseIntroduction from "./CaseIntroduction.vue";
import { preparePractice } from "./practice-entry";
import { unlockPatientAudio } from "./patient-audio";
import InfoStep from "./InfoStep.vue";
import PatientStep from "./PatientStep.vue";
import SceneStep from "./SceneStep.vue";
import ScoreStep from "./ScoreStep.vue";
import SummaryStep from "./SummaryStep.vue";
import "./cases.css";
import { useReportWindows } from "../reports/use-report-windows";
const route = useRoute(),
  router = useRouter(),
  preview = computed(() => route.query.preview === "1");
const draft = ref(newDraft()),
  metadata = ref({ dimensions: [], bodyItems: [] }),
  step = ref(preview.value ? 4 : 0),
  loading = ref(true),
  busy = ref(false),
  error = ref(""),
  notice = ref(""),
  dirty = ref(false),
  confirm = ref(null),
  form = ref(null);
const { openReport, hasOpenEditors } = useReportWindows(draft, error, notice);
const introductionOpen = ref(true);
const enteringPractice = ref(false);
const entryError = ref("");
let practicePreparation = null;
function preloadPractice() {
  if (!practicePreparation) {
    practicePreparation = Promise.all([
      caseApi("/metadata"),
      import("./CasePracticePage.vue"),
    ]).then(([meta]) => ({ meta }), (error) => ({ error }));
  }
  return practicePreparation;
}
async function enterPractice() {
  if (enteringPractice.value) return;
  unlockPatientAudio();
  enteringPractice.value = true;
  entryError.value = "";
  const id = route.params.id;
  const version = loadVersion;
  try {
    let prepared = await preloadPractice();
    if (!alive || version !== loadVersion) return;
    if (prepared.error) {
      practicePreparation = null;
      prepared = await preloadPractice();
    }
    if (!alive || version !== loadVersion || !preview.value) return;
    if (prepared.error) throw prepared.error;
    preparePractice(id, draft.value, prepared.meta);
    await router.push('/teacher/case-library/' + id + '/practice');
  } catch (e) {
    entryError.value = e.message || "加载失败，请重试";
  } finally {
    enteringPractice.value = false;
  }
}
const initialized = ref(false);
let alive = true,
  loadVersion = 0;
const labels = ["基本信息", "患者设定", "场景设计", "评分设置", "确认保存"];
watch(
  draft,
  () => {
    if (initialized.value && !preview.value) dirty.value = true;
  },
  { deep: true },
);
async function load() {
  const version = ++loadVersion;
  const id = route.params.id;
  const isPreview = preview.value;
  practicePreparation = null;
  entryError.value = "";
  enteringPractice.value = false;
  initialized.value = false;
  introductionOpen.value = true;
  draft.value = newDraft();
  dirty.value = false;
  confirm.value = null;
  notice.value = "";
  step.value = preview.value ? 4 : 0;
  loading.value = true;
  error.value = "";
  if (isPreview) preloadPractice();
  try {
    const [meta, data] = await Promise.all([
      isPreview ? Promise.resolve(null) : caseApi("/metadata"),
      id ? caseApi("/" + id) : Promise.resolve(newDraft()),
    ]);
    if (!alive || version !== loadVersion) return;
    if (meta) metadata.value = meta;
    draft.value = data;
    await Promise.resolve();
    initialized.value = true;
    dirty.value = false;
  } catch (e) {
    if (alive && version === loadVersion) error.value = e.message;
  } finally {
    if (alive && version === loadVersion) loading.value = false;
  }
}
function check() {
  const d = draft.value;
  if (
    !d.info.name?.trim() ||
    !d.info.subject?.trim() ||
    !d.info.objectives?.trim() ||
    !d.info.overview?.trim()
  )
    return "请完善基本信息中的必填项目";
  if (!d.patient.name?.trim() || !d.patient.complaint?.trim())
    return "请填写患者姓名和主诉";
  if (
    !d.scenes.length ||
    d.scenes.some((s) => !s.name?.trim() || !s.status?.trim())
  )
    return "请填写每个场景的阶段名称和患者病情";
  if (
    !d.scores.length ||
    d.scores.some(
      (s) =>
        !s.name?.trim() ||
        !s.detail?.trim() ||
        !metadata.value.dimensions.some((d) => d.name === s.dimension) ||
        Number(s.value) <= 0 ||
        !d.scenes[s.stage - 1],
    )
  )
    return "请完善评分项目、评分维度和目标阶段";
  if (scoreTotal(d.scores) !== 100) return "评分总分必须为100分";
  return "";
}
function next() {
  notice.value = "";
  error.value = "";
  if (form.value && !form.value.reportValidity()) return;
  if (step.value === 3) {
    const problem = check();
    if (problem) {
      error.value = problem;
      return;
    }
  }
  step.value = Math.min(4, step.value + 1);
  window.scrollTo({ top: 0, behavior: "smooth" });
}
function requestSave() {
  if (hasOpenEditors()) {
    error.value = "请先保存或关闭报告编辑页面，再保存案例";
    return;
  }
  error.value = check();
  if (!error.value)
    confirm.value = {
      kind: "save",
      title: "确认保存案例",
      text:
        "确认保存“" + draft.value.info.name + "”及全部患者、场景和评分内容？",
    };
}
async function save() {
  busy.value = true;
  error.value = "";
  try {
    await caseApi(route.params.id ? "/" + route.params.id : "", {
      method: route.params.id ? "PUT" : "POST",
      body: draft.value,
    });
    dirty.value = false;
    confirm.value = null;
    busy.value = false;
    await router.push("/teacher/case-library");
  } catch (e) {
    error.value = e.message;
    confirm.value = null;
  } finally {
    busy.value = false;
  }
}
async function importFile(kind, event) {
  const file = event.target.files[0];
  event.target.value = "";
  if (!file) return;
  busy.value = true;
  error.value = "";
  try {
    const data = await caseApi("/import/" + kind, {
      body: await readFile(file, kind === "word" ? ".docx" : ".xlsx"),
    });
    if (kind === "scores") {
      for (const item of data) {
        if (!item.targetStage) continue;
        const matches = draft.value.scenes
          .map((scene, index) => ({
            name: scene.name.trim(),
            stage: index + 1,
          }))
          .filter((scene) => scene.name === item.targetStage.trim());
        if (matches.length !== 1)
          throw new Error(
            `目标阶段“${item.targetStage}”不存在或重名，请核对当前案例的场景名称`,
          );
        item.stage = matches[0].stage;
        delete item.targetStage;
      }
      for (const item of data) {
        const dimension = metadata.value.dimensions.find(
          (d) => d.name.trim() === item.dimension?.trim(),
        );
        if (!dimension)
          throw new Error(
            `评分项“${item.name}”的维度“${item.dimension}”不存在，可用维度：${metadata.value.dimensions.map((d) => d.name).join("、")}`,
          );
        item.dimension = dimension.name;
        if (!draft.value.scenes[item.stage - 1])
          throw new Error(
            `评分项“${item.name}”的目标阶段序号“${item.stage}”不存在，请检查场景配置并刷新页面后重试`,
          );
      }
    }
    confirm.value = {
      kind,
      data,
      title: kind === "word" ? "核对 Word 导入内容" : "核对 Excel 评分",
      text:
        kind === "word"
          ? "按表格字段导入基本信息、患者设定和场景；空白或未提供的值保留原内容。保留图片和评分。补充字段存入患者其他信息，场景补充字段存入教学参考，请核对后保存。"
          : "将替换全部评分草稿。请核对后确认导入。",
    };
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
function applyImport() {
  const c = confirm.value;
  if (c.kind === "word") {
    try {
      draft.value = mergeWordDraft(draft.value, c.data);
    } catch (e) {
      error.value = e.message;
      confirm.value = null;
      return;
    }
    step.value = 0;
  } else draft.value.scores = c.data;
  dirty.value = true;
  notice.value = "导入完成，请核对内容后保存案例";
  confirm.value = null;
}
async function template(kind) {
  busy.value = true;
  error.value = "";
  try {
    await downloadTemplate(kind);
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
function beforeUnload(event) {
  if (dirty.value) {
    event.preventDefault();
    event.returnValue = "";
  }
}
onBeforeRouteLeave(() => {
  if (busy.value) return false;
  if (dirty.value || hasOpenEditors())
    return window.confirm("案例尚未保存或报告仍在编辑，确定离开并放弃修改？");
});
onBeforeRouteUpdate((to, from) => {
  if (
    to.params.id === from.params.id &&
    to.query.preview === from.query.preview
  )
    return;
  if (busy.value) return false;
  if (dirty.value || hasOpenEditors())
    return window.confirm("案例尚未保存或报告仍在编辑，确定切换并放弃修改？");
});
watch(() => [route.params.id, route.query.preview], load, { immediate: true });
onMounted(() => {
  window.addEventListener("beforeunload", beforeUnload);
});
onUnmounted(() => {
  alive = false;
  window.removeEventListener("beforeunload", beforeUnload);
});
</script>
<template>
  <div class="case-author">
    <header v-if="!preview" class="author-banner">
      <span class="author-logo" aria-label="四川大学与华西医院标识"></span>
      <div>
        <strong>四川大学华西临床医学院 / 华西医院</strong
        ><small>West China School of Medicine / West China Hospital</small>
      </div>
      <div class="author-banner-title">
        <strong>教师案例工作台</strong><small>Case Authoring Studio</small>
      </div>
      <span>教师模式</span>
    </header>
    <CaseIntroduction
      v-if="preview && introductionOpen && !loading && !error"
      :draft="draft"
      :busy="enteringPractice"
      :error="entryError"
      @close="router.push('/teacher/case-library')"
      @enter="enterPractice"
    />
    <main v-if="preview && (loading || error)" class="case-preview-status">
      <p v-if="loading" role="status">正在加载案例…</p>
      <template v-else>
        <p class="case-error" role="alert">{{ error }}</p>
        <button type="button" @click="load">重试加载</button>
        <RouterLink to="/teacher/case-library">返回案例管理</RouterLink>
      </template>
    </main>
    <main v-if="!preview" class="author-main">
      <div class="author-breadcrumb">
        <RouterLink to="/teacher/case-library">⌂ 案例管理</RouterLink
        ><span>/ 教师案例工作台</span>
      </div>
      <section class="author-panel author-step-header">
        <h1>
          {{ preview ? "预览教学案例" : "编写教学案例" }}
          <small v-if="draft.info.subject">{{ draft.info.subject }}</small>
        </h1>
        <nav class="author-stepper">
          <button
            v-for="(label, i) in labels"
            :key="label"
            type="button"
            :class="{ active: step === i, done: step > i }"
            :disabled="loading || busy || preview"
            @click="step = i"
          >
            <span>{{ i + 1 }}</span
            >{{ label }}
          </button>
        </nav>
      </section>
      <p v-if="error" class="case-error" role="alert">
        {{ error }} <button v-if="!initialized" @click="load">重试加载</button>
      </p>
      <p v-if="notice" class="case-notice" role="status">{{ notice }}</p>
      <p v-if="loading" class="author-panel">正在加载案例…</p>
      <form
        v-else-if="initialized"
        ref="form"
        @submit.prevent="step === 4 ? requestSave() : next()"
      >
        <fieldset :disabled="busy" class="author-form-fields">
          <InfoStep
            v-if="step === 0"
            v-model="draft.info"
            :busy="busy"
            @word="importFile('word', $event)"
            @template="template"
          /><PatientStep
            v-else-if="step === 1"
            v-model="draft.patient"
            v-model:values="draft.bodyValues"
            :items="metadata.bodyItems"
          /><SceneStep
            v-else-if="step === 2"
            v-model="draft.scenes"
            :patient="draft.patient"
            @report="openReport"
          /><ScoreStep
            v-else-if="step === 3"
            v-model="draft.scores"
            :dimensions="metadata.dimensions"
            :scenes="draft.scenes"
            :busy="busy"
            @excel="importFile('scores', $event)"
            @template="template"
          /><SummaryStep
            v-else
            :draft="draft"
            :dimensions="metadata.dimensions"
          />
          <footer class="author-footer">
            <RouterLink to="/teacher/case-library">返回案例管理</RouterLink>
            <div v-if="!preview">
              <button v-if="step > 0" type="button" @click="step--">
                ← 上一步</button
              ><button class="save-button" type="submit">
                {{ busy ? "处理中…" : step === 4 ? "▣ 保存案例" : "下一步 →" }}
              </button>
            </div>
          </footer>
        </fieldset>
      </form>
    </main>
    <CaseModal
      v-if="confirm"
      :label="confirm.title"
      :busy="busy"
      @close="confirm = null"
    >
      <section class="author-confirm" aria-labelledby="case-confirm-title">
        <h2 id="case-confirm-title">{{ confirm.title }}</h2>
        <p>{{ confirm.text }}</p>
        <template v-if="confirm.kind === 'word'"
          ><p>案例名称 {{ confirm.data.info.name || "未填写" }}</p>
          <p>患者姓名 {{ confirm.data.patient.name || "未填写" }}</p>
          <p>
            场景流程 {{ confirm.data.scenes.map((s) => s.name).join(" → ") }}
          </p></template
        ><template v-if="confirm.kind === 'scores'"
          ><p>
            共 {{ confirm.data.length }} 项 总分
            {{ scoreTotal(confirm.data) }} 分
          </p>
          <div class="import-preview">
            <p v-for="(s, i) in confirm.data" :key="i">
              {{ s.dimension }} · {{ s.name }} {{ s.value }}分
            </p>
          </div></template
        >
        <footer>
          <button :disabled="busy" @click="confirm = null">取消</button
          ><button
            class="save-button"
            :disabled="busy"
            @click="confirm.kind === 'save' ? save() : applyImport()"
          >
            {{
              busy
                ? "保存中…"
                : confirm.kind === "save"
                  ? "确认保存"
                  : "确认导入草稿"
            }}
          </button>
        </footer>
      </section>
    </CaseModal>
  </div>
</template>
<style scoped>
.case-preview-status {
  min-height: 100dvh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 16px;
  background: #edf3f8;
  color: #52687c;
}
</style>
