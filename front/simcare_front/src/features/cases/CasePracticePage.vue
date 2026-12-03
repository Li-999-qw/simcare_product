<script setup>
import VoiceInputButton from "../../shared/components/VoiceInputButton.vue";
import { computed, ref, watch, nextTick, onBeforeUnmount } from "vue";
import { currentUser } from "../../shared/api/auth-api";
import { useRoute, onBeforeRouteLeave } from "vue-router";
import { caseApi, newDraft } from "./case-api";

import PracticeEvaluation from "./PracticeEvaluation.vue";
import PracticeFeedback from "./PracticeFeedback.vue";
import PracticeOrders from "./PracticeOrders.vue";
import DischargeRecord from "./DischargeRecord.vue";
import InterventionRecord from "./InterventionRecord.vue";
import PatientMessages from "./PatientMessages.vue";
import { unlockPatientAudio } from "./patient-audio";
import { takePreparedPractice } from "./practice-entry";
import CaseImage from "./CaseImage.vue";
import CaseIcon from "./CaseIcon.vue";
import CaseModal from "./CaseModal.vue";
import ReportPreview from "../reports/ReportPreview.vue";
import { useReportWindows } from "../reports/use-report-windows";
import "./practice.css";
const voiceActive=ref(false);
function appendVoice(text){const combined=question.value+(question.value?' ':'')+text;question.value=combined.slice(0,2000);}
const seniorWindows = new Map();
function openSenior(){
 const key=String(route.params.id)+':'+stageIndex.value+':'+String(route.params.practiceSessionId);
 const old=seniorWindows.get(key);if(old&&!old.child.closed){old.child.focus();return;}
 const channel=window.crypto.randomUUID();
 const base=isStudentPractice.value?'/student/practices/'+route.params.practiceSessionId+'/senior/'+route.params.id:'/teacher/senior/'+route.params.id;
 const child=window.open(base+'?channel='+channel,'_blank');
 if(!child){error.value='请允许浏览器打开新页面后重试';return;}
 seniorWindows.set(key,{child,channel,stage:stageIndex.value,caseId:route.params.id,user:currentUser.value?.id});
}
function seniorReceive(event){
 if(event.origin!==window.location.origin||event.data?.type!=='SENIOR_CONTEXT_REQUEST')return;
 const entry=[...seniorWindows.values()].find(e=>e.child===event.source&&e.channel===event.data.channel);if(!entry)return;
 const valid=entry.stage===stageIndex.value&&entry.caseId===route.params.id&&entry.user===currentUser.value?.id&&!completed.value&&!isExam.value;
 entry.child.postMessage({type:'SENIOR_CONTEXT',channel:entry.channel,requestId:event.data.requestId,...(valid?{snapshot:practiceSnapshot(),stageName:stage.value.name}:{error:'练习阶段或账号已变化，请返回练习页面重新打开咨询'})},window.location.origin);
}
window.addEventListener('message',seniorReceive);
onBeforeUnmount(()=>window.removeEventListener('message',seniorReceive));
const orders = ref([]);
const dischargeData = ref({ followups: [] });
const priorOrders = ref([]);
const discharge = computed(() => stageIndex.value === 3);
const expandedHistory = ref(null);
const expandedRecord = ref(null);
watch(
  orders,
  (list) => {
    notes.value.orders = list
      .filter((r) => !r.isDelete && r.kind === "药物医嘱")
      .map(
        (r) =>
          [r.name, `${r.dose ?? ""}${r.unit ?? ""}`, r.frequency, r.route, r.duration, r.total, r.note].filter(value => value !== undefined && value !== null && value !== "").join(" "),
      )
      .join("\n");
    notes.value.procedure = list
      .filter((r) => !r.isDelete && r.kind === "处置医嘱")
      .map(
        (r) =>
          [r.name, r.parameters, r.frequency, r.duration, r.note].filter(value => value !== undefined && value !== null && value !== "").join(" "),
      )
      .join("\n");
  },
  { deep: true },
);
const route = useRoute(),
  draft = ref(newDraft()),
  items = ref([]),
  loading = ref(true),
  error = ref(""),
  notice = ref("");
const tab = ref("病史采集"),
  question = ref(""),
  busy = ref(false),
  messages = ref([]),
  chat = ref(null),
  notes = ref({}),
  selected = ref([]),
  results = ref(null),
  category = ref(""),
  applied = ref([]),
  preview = ref(null),
  reportKind = ref("test");
const { openReport } = useReportWindows(draft, error, notice);
const stageIndex = ref(0);
const operationTimes = ref({});
const isExam = computed(() => !!route.params.examId);
const isStudentPractice = computed(() => !!route.params.practiceSessionId);
const isStudentSession = computed(
  () => isExam.value || isStudentPractice.value,
);
const remainingSeconds = ref(0);
const examClosed = ref(false);
const examTime = computed(
  () =>
    `${Math.floor(remainingSeconds.value / 60)}:${String(remainingSeconds.value % 60).padStart(2, "0")}`,
);
let examTimer;
const examDraftKey = () =>
  `simcare.${isExam.value ? "exam" : "practice"}.${currentUser.value?.id}.${route.params.examId || route.params.practiceSessionId}`;
function keepExamDraft() {
  if (!isStudentSession.value || loading.value || completed.value) return;
  try {
    window.sessionStorage.setItem(
      examDraftKey(),
      JSON.stringify({
        attemptKey,
        stageIndex: stageIndex.value,
        notes: notes.value,
        operationTimes: operationTimes.value,
        messages: messages.value,
        orders: orders.value,
        priorOrders: priorOrders.value,
        discharge: dischargeData.value,
        examinations: examinations.value,
        applied: applied.value,
        viewedReports: viewedReports.value,
      }),
    );
  } catch {
    /* The saved stages remain available on the server. */
  }
}
onBeforeUnmount(() => window.clearInterval(examTimer));
const saving = ref(false);
const completed = ref(false);
const feedbackPracticeId = ref(null);
const examinations = ref([]);
function newAttemptKey() {
  const bytes = window.crypto.getRandomValues(new Uint8Array(16));
  bytes[6] = (bytes[6] & 15) | 64;
  bytes[8] = (bytes[8] & 63) | 128;
  const hex = Array.from(bytes, (b) => b.toString(16).padStart(2, "0")).join(
    "",
  );
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`;
}
let attemptKey = newAttemptKey();
let pendingSubmission = null;
const stage = computed(() => draft.value.scenes[stageIndex.value] || {});
const intervention = computed(() => stageIndex.value === 1);
const wardRound = computed(() => stageIndex.value === 2);
const moduleTabs = computed(() =>
  wardRound.value
    ? ["病情变化", "辅助检查", "处置计划"]
    : ["病史采集", "体格检查", "辅助检查", "诊断与鉴别", "处置计划", "病历"],
);
const judgmentFields = computed(() =>
  wardRound.value
    ? {
        diagnosis: "临床判断",
        evidence: "诊断依据",
        differential: "后续计划",
        plan: "诊疗计划",
        wardSummary: "查房总结",
      }
    : {
        diagnosis: "临床诊断",
        evidence: "诊断依据",
        differential: "鉴别诊断",
        plan: "诊疗计划",
      },
);
function practiceSnapshot() {
  return JSON.parse(
    JSON.stringify({
      attemptKey,
      stageIndex: stageIndex.value,
      caseVersion: draft.value.version,
      sceneId: stage.value.id,
      notes: notes.value,
      operationTimes: operationTimes.value,
      discharge: discharge.value ? dischargeData.value : null,
      dialogues: intervention.value
        ? messages.value.reduce((pairs, message, index, turns) => {
            if (
              message.role === "assistant" &&
              turns[index + 1]?.role === "user"
            )
              pairs.push({
                question: message.content,
                answer: turns[index + 1].content,
                occurredAt: message.time,
              });
            return pairs;
          }, [])
        : messages.value.slice(1).reduce((pairs, message, index, turns) => {
            if (
              message.role === "user" &&
              turns[index + 1]?.role === "assistant"
            ) {
              pairs.push({
                question: message.content,
                answer: turns[index + 1].content,
                occurredAt: message.time,
              });
            }
            return pairs;
          }, []),
      examinations: examinations.value,
      applied: applied.value,
      viewedReports: [...viewedReports.value],
      orders: orders.value.map((order) => ({
        ...order,
        dose: String(order.dose ?? ""),
      })),
    }),
  );
}
const evaluating = ref(false);
const evaluationOpen = ref(false);
const evaluation = ref(null);
const evaluationError = ref("");
const viewedReports = ref([]);
async function viewReport(report) {
  if (isStudentSession.value) {
    try {
      const full = await caseApi(`/${route.params.id}/reports/${report.index}`);
      draft.value.scenes[stageIndex.value].reports[report.index] = full;
      report = { ...full, index: report.index };
    } catch (e) {
      error.value = e.message;
      return;
    }
  }
  if (!viewedReports.value.includes(report.index))
    viewedReports.value.push(report.index);
  preview.value = report;
}
async function evaluateStage() {
  if (
    loading.value ||
    saving.value ||
    busy.value ||
    evaluating.value ||
    pendingSubmission
  )
    return;
  const current = version;
  evaluationOpen.value = true;
  evaluating.value = true;
  evaluation.value = null;
  evaluationError.value = "";
  try {
    const result = await caseApi(
      "/" + route.params.id + "/practice/evaluation",
      {
        method: "POST",
        timeoutMs: 70000,
        body: {
          ...practiceSnapshot(),
          viewedReports: [...viewedReports.value],
        },
      },
    );
    if (current === version) evaluation.value = result;
  } catch (e) {
    if (current === version) evaluationError.value = e.message;
  } finally {
    if (current === version) evaluating.value = false;
  }
}
async function nextStage() {
  if (
    loading.value ||
    saving.value ||
    busy.value ||
    evaluating.value ||
    completed.value ||
    examClosed.value
  )
    return;
  saving.value = true;
  error.value = "";
  const current = version;
  // Keep the exact request after an uncertain network outcome, so retry is idempotent.
  pendingSubmission ||= practiceSnapshot();
  try {
    const saved = await caseApi("/" + route.params.id + "/practice/stages", {
      method: "POST",
      body: pendingSubmission,
    });
    if (current !== version) return;
    pendingSubmission = null;
    completed.value = saved.completed || saved.nextStage >= 4;
    if (completed.value) {
      feedbackPracticeId.value = saved.practiceId;
      notice.value = isExam.value
        ? "考试已提交，各阶段记录已保存，正在后台评分。"
        : "练习已完成，各阶段记录已保存。";
      if (isStudentSession.value) {
        window.clearInterval(examTimer);
        window.sessionStorage.removeItem(examDraftKey());
      }
      return;
    }
    priorOrders.value = [
      ...priorOrders.value,
      ...orders.value.filter((r) => !r.isDelete),
    ];
    stageIndex.value = saved.nextStage;
    if (discharge.value) dischargeData.value = { followups: [] };
    notes.value = {};
    operationTimes.value = {};
    orders.value = [];
    examinations.value = [];
    applied.value = [];
    viewedReports.value = [];
    evaluationOpen.value = false;
    evaluation.value = null;
    evaluating.value = false;
    selected.value = [];
    results.value = null;
    preview.value = null;
    expandedHistory.value = null;
    expandedRecord.value = null;
    question.value = "";
    reportSearch.value = "";
    tab.value = wardRound.value ? "病情变化" : "病史采集";
    messages.value = [
      {
        role: "assistant",
        time: new Date().toISOString(),
        content:
          stage.value.opening ||
          (intervention.value
            ? "医生，我现在的病情怎么样，为什么需要介入治疗？"
            : "医生，您好。"),
      },
    ];
    notice.value = "上一阶段已保存，正在后台评分";
  } catch (e) {
    if (current === version) {
      if (e.status >= 400 && e.status < 500) pendingSubmission = null;
      error.value = e.message + "；当前记录已保留，请重试保存。";
    }
  } finally {
    if (current === version) saving.value = false;
  }
}
const categories = computed(() => [
  ...new Set(items.value.map((i) => i.category)),
]);
const sections = computed(() => [
  ...new Set(
    items.value
      .filter((i) => i.category === (category.value || categories.value[0]))
      .map((i) => i.section),
  ),
]);
const historyIcons = {
  general: "user",
  complaint: "asterisk",
  illnessHistory: "clipboard",
  pastHistory: "heart",
  allergyHistory: "warning",
  personalHistory: "user",
  familyHistory: "family",
  maritalHistory: "heart",
  information: "list",
};
const historyFields = {
  general: "门诊病历 / 一般资料",
  complaint: "主诉",
  illnessHistory: "现病史",
  pastHistory: "既往史",
  allergyHistory: "过敏史",
  personalHistory: "个人史",
  familyHistory: "家族史",
  maritalHistory: "婚育史",
  information: "其他信息",
};
const moduleIcons = {
  病史采集: "stethoscope",
  体格检查: "pulse",
  辅助检查: "clipboard",
  诊断与鉴别: "list",
  病情变化: "list",
  处置计划: "pill",
  病历: "clipboard",
};
const recordFields = {
  general: "门诊病历 / 一般资料",
  complaint: "主诉",
  illnessHistory: "现病史",
  pastHistory: "既往史",
  allergyHistory: "过敏史",
  personalHistory: "个人史",
  maritalHistory: "婚育史",
  familyHistory: "家族史",
  information: "病史要点 / 病例特点",
  auxiliary: "辅助检查摘要",
  diagnosis: "临床诊断",
  evidence: "诊断依据",
  differential: "鉴别诊断",
  plan: "诊疗计划",
  treatment: "处置与医嘱",
};
const recordText = (key) =>
  key === "treatment"
    ? ["treatment", "orders", "procedure"]
        .map((k) => notes.value[k])
        .filter(Boolean)
        .join("\n")
    : notes.value[key] || "";
const progress = computed(
  () => Object.keys(historyFields).filter((k) => notes.value[k]?.trim()).length,
);
const reports = computed(() =>
  (stage.value.reports || [])
    .map((r, index) => ({ ...r, index }))
    .filter((r) => r.kind === reportKind.value),
);
const conclusion = computed({
  get: () => notes.value.auxiliary || "",
  set: (value) => {
    notes.value.auxiliary = value;
  },
});
const reportSearch = ref("");
const filteredReports = computed(() =>
  reports.value.filter((r) =>
    [r.title, r.exam, r.subtitle, r.department]
      .join(" ")
      .toLowerCase()
      .includes(reportSearch.value.trim().toLowerCase()),
  ),
);
const appliedReports = computed(() =>
  (stage.value.reports || [])
    .map((r, index) => ({ ...r, index }))
    .filter((r) => applied.value.includes(r.index)),
);
function importReportConclusion() {
  const report = preview.value;
  if (!report?.conclusion?.trim()) return;
  const text = `检查项目：${report.exam?.trim() || report.title}\n影像结论：${report.conclusion.trim()}`;
  if (intervention.value) {
    notes.value.keyResults = [notes.value.keyResults?.trim(), text]
      .filter(Boolean)
      .join("\n\n");
    preview.value = null;
    return;
  }
  conclusion.value = [conclusion.value.trim(), text]
    .filter(Boolean)
    .join("\n\n");
  preview.value = null;
}
let version = 0;
watch(
  () => [route.params.id, route.params.examId, route.params.practiceSessionId],
  async ([id]) => {
    const current = ++version;
    window.clearInterval(examTimer);
    examClosed.value = false;
    loading.value = true;
    stageIndex.value = 0;
    tab.value = "病史采集";
    completed.value = false;
    feedbackPracticeId.value = null;
    saving.value = false;
    examinations.value = [];
    pendingSubmission = null;
    attemptKey = newAttemptKey();
    dischargeData.value = { followups: [] };
    priorOrders.value = [];
    notice.value = "";
    error.value = "";
    notes.value = {};
    operationTimes.value = {};
    expandedHistory.value = null;
    expandedRecord.value = null;
    orders.value = [];
    conclusion.value = "";
    reportSearch.value = "";

    messages.value = [];
    applied.value = [];
    viewedReports.value = [];
    evaluationOpen.value = false;
    evaluation.value = null;
    evaluating.value = false;
    selected.value = [];
    preview.value = null;
    results.value = null;
    question.value = "";
    try {
      const [response, meta] =
        (!isStudentSession.value && takePreparedPractice(id)) ||
        (await Promise.all([caseApi("/" + id), caseApi("/metadata")]));
      if (current !== version) return;
      const data = isStudentSession.value ? response.draft : response;
      draft.value = data;
      items.value = meta.bodyItems;
      if (isStudentSession.value) {
        const session = response.session;
        attemptKey = session.attemptKey;
        stageIndex.value = session.nextStage;
        examClosed.value = session.status !== "IN_PROGRESS";
        completed.value = session.status === "COMPLETED";
        remainingSeconds.value = session.remainingSeconds;
        if (examClosed.value) {
          feedbackPracticeId.value = session.practiceId;
          notice.value = completed.value
            ? isExam.value
              ? "考试已提交"
              : "练习已完成"
            : "考试时间已结束，已提交阶段的记录已保留。";
        }
        tab.value = stageIndex.value === 2 ? "病情变化" : "病史采集";
        window.clearInterval(examTimer);
        const endsAt = Date.now() + session.remainingSeconds * 1000;
        if (isExam.value && !examClosed.value)
          examTimer = window.setInterval(() => {
            remainingSeconds.value = Math.max(
              0,
              Math.ceil((endsAt - Date.now()) / 1000),
            );
            if (!remainingSeconds.value) {
              examClosed.value = true;
              window.clearInterval(examTimer);
              notice.value =
                "考试时间已结束，不能继续作答。已提交阶段的记录已保留。";
            }
          }, 1000);
      }
      messages.value = [
        {
          role: "assistant",
          time: new Date().toISOString(),
          content: data.scenes[stageIndex.value]?.opening || "医生，您好。",
        },
      ];
      if (isStudentSession.value && !examClosed.value) {
        try {
          const saved = JSON.parse(
            window.sessionStorage.getItem(examDraftKey()) || "null",
          );
          if (
            saved?.attemptKey === attemptKey &&
            saved.stageIndex === stageIndex.value
          ) {
            notes.value = saved.notes || {};
            operationTimes.value = saved.operationTimes || {};
            messages.value = saved.messages || messages.value;
            orders.value = saved.orders || [];
            priorOrders.value = saved.priorOrders || [];
            dischargeData.value = saved.discharge || { followups: [] };
            examinations.value = saved.examinations || [];
            applied.value = saved.applied || [];
            viewedReports.value = saved.viewedReports || [];
          }
        } catch {
          /* Ignore a stale or damaged local draft. */
        }
      }
    } catch (e) {
      if (current === version) error.value = e.message;
    } finally {
      if (current === version) loading.value = false;
    }
  },
  { immediate: true },
);
onBeforeRouteLeave(() => {
  keepExamDraft();
  window.clearInterval(examTimer);
  version++;
});
watch(
  [
    notes,
    messages,
    orders,
    dischargeData,
    examinations,
    applied,
    viewedReports,
  ],
  keepExamDraft,
  { deep: true, flush: "post" },
);
// Track edits synchronously so an immediate submission includes their actual time.
watch(
  () => ({
    ...Object.fromEntries(
      Object.entries(notes.value).map(([k, v]) => ["note:" + k, v]),
    ),
    ...Object.fromEntries(
      orders.value.map((o, i) => ["order:" + (o.id ?? i), JSON.stringify(o)]),
    ),
    ...Object.fromEntries(
      applied.value.map((i) => [
        "report:" + i,
        viewedReports.value.includes(i) ? "viewed" : "applied",
      ]),
    ),
    discharge: JSON.stringify(dischargeData.value),
  }),
  (values, previous = {}) => {
    if (loading.value || saving.value) return;
    const now = new Date().toISOString();
    for (const [key, value] of Object.entries(values))
      if (value !== previous[key]) operationTimes.value[key] = now;
  },
  { flush: "sync" },
);
async function send() {
  if(voiceActive.value)return;
  if (
    busy.value ||
    saving.value ||
    completed.value ||
    examClosed.value ||
    pendingSubmission ||
    !question.value.trim()
  )
    return;
  unlockPatientAudio();
  const text = question.value.trim(),
    current = version;
  const sentAt = new Date().toISOString();
  busy.value = true;
  error.value = "";
  try {
    const answer = await caseApi(
      "/" + route.params.id + "/practice/conversation",
      {
        method: "POST",
        body: {
          stageIndex: stageIndex.value,
          question: text,
          ...(discharge.value ? { attemptKey } : {}),
          history: messages.value
            .slice(1)
            .slice(-40)
            .map(({ role, content }) => ({ role, content })),
          ...(intervention.value
            ? {
                attemptKey,
                patientTurns: messages.value
                  .filter((message) => message.role === "assistant")
                  .map((message) => message.content),
              }
            : {}),
        },
        timeoutMs: 55000,
      },
    );
    if (current !== version) return;
    messages.value.push(
      { role: "user", content: text, time: sentAt },
      { role: "assistant", content: answer, time: new Date().toISOString() },
    );
    question.value = "";
    await nextTick();
    chat.value?.scrollTo({ top: chat.value.scrollHeight, behavior: "smooth" });
  } catch (e) {
    if (current === version) error.value = e.message;
  } finally {
    busy.value = false;
  }
}
async function examine() {
  if (!selected.value.length) return;
  if (isStudentSession.value) {
    try {
      results.value = await caseApi(`/${route.params.id}/examine`, {
        body: [...selected.value],
      });
      examinations.value.push({
        performedAt: new Date().toISOString(),
        itemIds: [...selected.value],
      });
    } catch (e) {
      error.value = e.message;
    }
    return;
  }
  examinations.value.push({
    performedAt: new Date().toISOString(),
    itemIds: [...selected.value],
  });
  results.value = items.value
    .filter((i) => selected.value.includes(i.id))
    .map((i) => ({
      name: i.name,
      value:
        draft.value.bodyValues.find((v) => v.itemId === i.id)?.value ??
        i.defaultValue ??
        "未配置结果",
    }));
}
function apply(index) {
  if (!applied.value.includes(index)) applied.value.push(index);
}
</script>
<template>
  <div class="practice-page">
    <header class="practice-banner">
      <strong>四川大学华西临床医学院 / 华西医院</strong
      ><span>临床思维训练系统</span
      ><small>{{
        isExam ? "学生考试" : isStudentPractice ? "学生练习" : "教师模式运行"
      }}</small>
    </header>
    <nav class="practice-toolbar">
      <RouterLink
        :to="
          isExam
            ? '/student/tasks'
            : isStudentPractice
              ? '/student/tasks?tab=practice'
              : '/teacher/case-library'
        "
        class="practice-nav-button"
        ><CaseIcon name="back" />{{
          isExam
            ? "返回我的考试"
            : isStudentPractice
              ? "返回我的练习"
              : "返回案例列表"
        }}</RouterLink
      ><b>{{ draft.info.name }}</b
      ><span>{{
        completed ? "练习反馈" : `${stage.name} · 第 ${stageIndex + 1} 阶段`
      }}</span
      ><RouterLink
        v-if="!isStudentSession"
        :to="'/teacher/case-library/' + route.params.id"
        class="practice-nav-button practice-nav-button--edit"
        ><CaseIcon name="edit" />返回案例编辑</RouterLink
      >
      <strong v-if="isExam && !completed" class="exam-clock" role="timer">{{
        examClosed ? "考试已结束" : `剩余时间 ${examTime}`
      }}</strong>
      <div v-if="!completed" class="practice-toolbar-actions">
        <button v-if="!isExam" class="practice-nav-button" :disabled="loading || saving" @click="openSenior"><CaseIcon name="list" />请教上级医师</button>
        <button
          v-if="!isExam"
          class="practice-nav-button practice-evaluate"
          :disabled="
            loading || saving || busy || evaluating || !!pendingSubmission
          "
          @click="evaluateStage"
        >
          <CaseIcon name="list" />{{ evaluating ? "评价中…" : "实时评价" }}
        </button>
        <button
          v-if="!completed"
          class="practice-nav-button practice-next-stage"
          :disabled="
            loading || saving || busy || evaluating || completed || examClosed
          "
          @click="nextStage"
        >
          {{
            saving
              ? "正在保存…"
              : completed
                ? "已完成练习"
                : stageIndex === draft.scenes.length - 1
                  ? isExam
                    ? "提交考试"
                    : "完成练习"
                  : "下一阶段"
          }}
        </button>
      </div>
    </nav>
    <nav v-if="!loading" class="practice-stage-flow" aria-label="练习阶段流程">
      <span
        v-for="(name, index) in [
          ...draft.scenes.slice(0, 4).map((s) => s.name),
          '反馈',
        ]"
        :key="index"
        :class="{
          active: completed
            ? index === Math.min(draft.scenes.length, 4)
            : index === stageIndex,
        }"
        ><b>{{ index + 1 }}</b
        >{{ name }}</span
      >
    </nav>
    <p v-if="notice" class="practice-saved-notice" role="status">
      {{ notice }}
    </p>
    <p v-if="error" class="practice-error" role="alert">{{ error }}</p>
    <p v-if="loading">正在加载案例…</p>
    <PracticeFeedback
      v-else-if="feedbackPracticeId"
      :key="feedbackPracticeId"
      :case-id="route.params.id"
      :practice-id="feedbackPracticeId"
      :draft="draft"
    />
    <main
      v-else
      class="practice-layout"
      :inert="saving || completed || examClosed || !!pendingSubmission"
      :aria-busy="saving"
    >
      <div class="practice-left">
        <section class="practice-scene">
          <CaseImage
            :image="stage.image || draft.info.cover"
            :alt="stage.name || '当前阶段场景'"
          />
          <aside>
            <h3>患者基本信息</h3>
            <p>
              {{ draft.patient.name }} · {{ draft.patient.age ?? "—" }} 岁 ·
              {{ ["未知", "男", "女"][draft.patient.gender] }}
            </p>
            <p>
              {{ draft.patient.profession || "职业未填写" }} ·
              {{ draft.patient.maritalStatus || "婚姻状况未填写" }}
            </p>
            <details>
              <summary>案例背景</summary>
              <p>{{ draft.info.overview }}</p>
            </details>
          </aside>
          <div class="practice-scene-caption">
            <h2>{{ stage.name }}</h2>
            <span
              >当前阶段 · {{ intervention ? "患者沟通练习" : "问诊练习" }}</span
            >
          </div>
        </section>
        <section class="practice-chat">
          <div ref="chat" class="practice-messages" aria-live="polite">
            <PatientMessages
              :key="stageIndex"
              :messages="messages"
              :patient="draft.patient"
              :case-id="route.params.id"
            />
            <p v-if="busy">
              {{ intervention ? "患者正在思考…" : "患者正在回答…" }}
            </p>
          </div>
          <form @submit.prevent="send">
            <textarea
              v-model="question"
              aria-label="问诊内容"
              :placeholder="
                intervention
                  ? '回应患者的问题，解释病情和治疗安排…'
                  : '输入你想询问患者的话…'
              "
              maxlength="2000"
              :disabled="busy"
              @keydown.ctrl.enter.prevent="send"
            />
            <div>
              <VoiceInputButton :key="String(route.params.id)+':'+stageIndex" :disabled="busy || saving || examClosed" @active="voiceActive=$event" @text="appendVoice" /><small>Ctrl + Enter 发送</small
              ><button :disabled="busy || voiceActive || !question.trim()">
                {{ busy ? "回答中…" : "发送" }}
              </button>
            </div>
          </form>
        </section>
      </div>
      <section v-if="intervention" class="practice-workspace">
        <InterventionRecord v-model="notes" />
      </section>
      <section v-else-if="discharge" class="practice-workspace">
        <DischargeRecord
          v-model="dischargeData"
          v-model:notes="notes"
          v-model:orders="orders"
          :prior-orders="priorOrders"
          :patient="draft.patient"
        />
      </section>
      <section v-else class="practice-workspace">
        <nav>
          <button
            v-for="name in moduleTabs"
            :key="name"
            :class="{ active: tab === name }"
            @click="tab = name"
          >
            <CaseIcon :name="moduleIcons[name]" />{{ name }}
          </button>
        </nav>
        <div
          class="practice-content"
          :class="{ 'practice-content--examination': tab === '体格检查' }"
        >
          <template v-if="tab === '病史采集'"
            ><section class="practice-card">
              <h3 class="practice-progress-title">
                <CaseIcon name="list" />病史采集进度
              </h3>
              <div class="practice-progress-content">
                <div
                  class="practice-progress-ring"
                  role="progressbar"
                  aria-label="病史采集进度"
                  :aria-valuenow="progress"
                  :aria-valuemax="Object.keys(historyFields).length"
                  aria-valuemin="0"
                  :style="{
                    '--progress':
                      (progress / Object.keys(historyFields).length) * 100 +
                      '%',
                  }"
                >
                  <strong
                    >{{
                      Math.round(
                        (progress / Object.keys(historyFields).length) * 100,
                      )
                    }}%</strong
                  >
                </div>
                <div class="practice-progress-count">
                  <span>核心信息</span
                  ><strong
                    >{{ progress }} /
                    {{ Object.keys(historyFields).length }}</strong
                  >
                </div>
                <p class="practice-progress-summary">
                  已记录 {{ progress }} 项，待补充
                  {{ Object.keys(historyFields).length - progress }} 项
                </p>
              </div>
            </section>
            <section class="practice-card">
              <h3 class="practice-history-title">
                <CaseIcon name="list" />病史要点清单
              </h3>
              <details
                v-for="(label, key) in historyFields"
                :key="key"
                class="practice-history-item"
                :open="expandedHistory === key"
              >
                <summary
                  @click.prevent="
                    expandedHistory = expandedHistory === key ? null : key
                  "
                >
                  <span class="practice-history-chevron" aria-hidden="true"
                    >›</span
                  >
                  <CaseIcon :name="historyIcons[key]" />
                  <span class="practice-history-label">{{ label }}</span>
                  <small>{{ notes[key]?.trim() ? "已记录" : "待采集" }}</small>
                </summary>
                <textarea
                  v-model="notes[key]"
                  :aria-label="label"
                  :placeholder="'记录问诊中采集的' + label"
                  maxlength="10000"
                />
              </details></section
          ></template>
          <template v-else-if="tab === '体格检查'"
            ><div class="practice-exams">
              <aside>
                <button
                  v-for="c in categories"
                  :key="c"
                  :class="{ active: (category || categories[0]) === c }"
                  @click="category = c"
                >
                  {{ c }}
                </button>
              </aside>
              <section class="practice-card">
                <h3>{{ category || categories[0] }}</h3>
                <div v-for="s in sections" :key="s" class="practice-exam-row">
                  <b>{{ s }}</b
                  ><label
                    v-for="i in items.filter(
                      (i) =>
                        i.category === (category || categories[0]) &&
                        i.section === s,
                    )"
                    :key="i.id"
                    ><input
                      v-model="selected"
                      type="checkbox"
                      :value="i.id"
                    />{{ i.name }}</label
                  >
                </div>
              </section>
            </div>
            <section class="practice-card practice-selected-exams">
              <h3>已选项目（{{ selected.length }}）</h3>
              <p>
                {{
                  items
                    .filter((i) => selected.includes(i.id))
                    .map((i) => i.name)
                    .join("、") || "请选择需要检查的项目"
                }}
              </p>
              <div class="practice-exam-actions">
                <button
                  class="practice-exam-confirm"
                  :disabled="!selected.length"
                  @click="examine"
                >
                  确认本次查体
                </button>
                <button :disabled="!selected.length" @click="selected = []">
                  清空选择
                </button>
              </div>
            </section></template
          >
          <template v-else-if="tab === '辅助检查'">
            <div class="practice-report-tabs">
              <button
                :class="{ active: reportKind === 'test' }"
                @click="reportKind = 'test'"
              >
                检验检查</button
              ><button
                :class="{ active: reportKind === 'check' }"
                @click="reportKind = 'check'"
              >
                影像检查
              </button>
            </div>
            <div class="practice-auxiliary-columns">
              <section class="practice-card">
                <h3 class="practice-history-title">
                  <CaseIcon name="clipboard" />检查申请单
                </h3>
                <input
                  v-model="reportSearch"
                  class="practice-report-search"
                  aria-label="搜索检查项目"
                  placeholder="搜索检查项目…"
                />
                <p v-if="!filteredReports.length">暂无匹配的检查项目</p>
                <div
                  v-for="r in filteredReports"
                  :key="r.index"
                  class="practice-report"
                >
                  <div>
                    <b>{{ r.title }}</b
                    ><small
                      >{{ r.exam || r.subtitle }} · {{ r.department }}</small
                    >
                  </div>
                  <button
                    v-if="!applied.includes(r.index)"
                    @click="apply(r.index)"
                  >
                    申请</button
                  ><span v-else class="practice-applied-label">已申请</span>
                </div>
              </section>
              <section class="practice-card practice-conclusion">
                <h3 class="practice-history-title">
                  <CaseIcon name="document" />检查结论
                </h3>
                <label
                  for="practice-conclusion"
                  class="practice-conclusion-note"
                  >实时同步至病历 · 辅助检查摘要</label
                >
                <textarea
                  id="practice-conclusion"
                  v-model="conclusion"
                  placeholder="结合已查看的检查报告，填写检查结论"
                  maxlength="10000"
                />
              </section>
            </div>
            <div class="practice-auxiliary-hint">
              <CaseIcon
                name="warning"
              />申请前请核对已有报告，结合待解决的临床问题选择检查。
            </div>
            <section class="practice-card practice-applied-reports">
              <h3 class="practice-history-title">
                <CaseIcon name="clipboard" />已申请的检查
                <small>{{ appliedReports.length }}</small>
              </h3>
              <div class="practice-report-table">
                <table>
                  <thead>
                    <tr>
                      <th>检查项目</th>
                      <th>申请阶段</th>
                      <th>状态</th>
                      <th>操作</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr v-for="r in appliedReports" :key="r.index">
                      <td>{{ r.title }}</td>
                      <td>{{ stage.name }}</td>
                      <td>可查看</td>
                      <td><button @click="viewReport(r)">查看报告</button></td>
                    </tr>
                    <tr v-if="!appliedReports.length">
                      <td colspan="4" class="practice-report-empty">
                        尚未申请检查
                      </td>
                    </tr>
                  </tbody>
                </table>
              </div>
            </section>
          </template>
          <PracticeOrders v-else-if="tab === '处置计划'" v-model="orders" />
          <template v-else-if="tab === '诊断与鉴别' || tab === '病情变化'">
            <section
              v-for="(label, key) in judgmentFields"
              :key="key"
              class="practice-card"
            >
              <h3>{{ label }}</h3>
              <textarea
                v-model="notes[key]"
                :aria-label="label"
                maxlength="10000"
              /></section
          ></template>
          <template v-else>
            <section class="practice-record">
              <header class="practice-record__header">
                <h3>病历记录</h3>
                <small>只读</small>
              </header>
              <details
                v-for="(label, key) in recordFields"
                :key="key"
                class="practice-record__item"
                :open="expandedRecord === key"
              >
                <summary
                  @click.prevent="
                    expandedRecord = expandedRecord === key ? null : key
                  "
                >
                  <CaseIcon name="clipboard" /><strong>{{ label }}</strong
                  ><span
                    class="practice-record__status"
                    :class="{ complete: recordText(key).trim() }"
                    >{{
                      recordText(key).trim() ? "✓ 已记录" : "◷ 待完善"
                    }}</span
                  ><span class="practice-record__chevron" aria-hidden="true"
                    >⌄</span
                  >
                </summary>
                <p>{{ recordText(key) || "尚未记录" }}</p>
              </details>
            </section>
          </template>
        </div>
      </section>
    </main>
    <CaseModal
      v-if="results"
      label="体格检查结果"
      close-on-backdrop
      @close="results = null"
      ><section class="practice-results">
        <header class="practice-results__header">
          <span class="practice-results__icon"><CaseIcon name="pulse" /></span>
          <div>
            <h2>体格检查结果</h2>
            <p>本次查体 · {{ results.length }} 项</p>
          </div>
          <button
            class="practice-results__close"
            aria-label="关闭查体结果"
            @click="results = null"
          >
            ×
          </button>
        </header>
        <dl>
          <div v-for="(r, i) in results" :key="i">
            <dt>{{ r.name }}</dt>
            <dd>{{ r.value }}</dd>
          </div>
        </dl>
        <footer>
          <span>共 {{ results.length }} 项检查结果</span
          ><button @click="results = null">确定</button>
        </footer>
      </section></CaseModal
    >
    <PracticeEvaluation
      v-if="evaluationOpen"
      :busy="evaluating"
      :result="evaluation"
      :error="evaluationError"
      @close="evaluationOpen = false"
      @retry="evaluateStage"
    />
    <ReportPreview
      v-if="preview"
      :report="preview"
      allow-import-conclusion
      :patient="draft.patient"
      @import-conclusion="importReportConclusion"
      @close="preview = null"
      @pacs="openReport(stageIndex, preview.index, preview.kind, 'pacs')"
    />
  </div>
</template>
