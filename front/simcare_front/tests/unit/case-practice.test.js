import { mount, flushPromises } from "@vue/test-utils";
import { createRouter, createMemoryHistory } from "vue-router";
import { it, expect, vi, beforeEach } from "vitest";
import PracticeEvaluation from "../../src/features/cases/PracticeEvaluation.vue";
import PracticeOrders from "../../src/features/cases/PracticeOrders.vue";
import Page from "../../src/features/cases/CasePracticePage.vue";
import { caseApi, newDraft } from "../../src/features/cases/case-api";
vi.mock("../../src/features/cases/case-api", async (original) => ({
  ...(await original()),
  caseApi: vi.fn(),
}));
beforeEach(() => { caseApi.mockReset(); });
it("shows ward-round fields only in the third stage", async () => {
  const draft = newDraft();
  draft.scenes = ["接诊", "介入治疗", "病房查房"].map((name, index) => ({
    id: String(index + 1),
    name,
    opening: "医生，您好",
    reports: [],
  }));
  caseApi.mockImplementation((path, options) =>
    Promise.resolve(
      path.endsWith("/stages")
        ? { nextStage: options.body.stageIndex + 1, completed: false }
        : path === "/metadata"
          ? { bodyItems: [] }
          : draft,
    ),
  );
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: "/cases/:id", component: Page }],
  });
  await router.push("/cases/3");
  await router.isReady();
  const w = mount(Page, {
    global: {
      plugins: [router],
      stubs: { CaseImage: true, PatientMessages: true, ReportPreview: true },
    },
  });
  await flushPromises();
  await w.get(".practice-next-stage").trigger("click");
  await flushPromises();
  await w.get(".practice-next-stage").trigger("click");
  await flushPromises();
  expect(
    w
      .findAll(".practice-workspace > nav button")
      .map((button) => button.text()),
  ).toEqual(["病情变化", "辅助检查", "处置计划"]);
  expect(w.findAll(".practice-card h3").map((title) => title.text())).toEqual([
    "临床判断",
    "诊断依据",
    "后续计划",
    "诊疗计划",
    "查房总结",
  ]);
  await w.get('textarea[aria-label="查房总结"]').setValue("病情稳定，继续观察");
  expect(w.get('textarea[aria-label="查房总结"]').element.value).toBe(
    "病情稳定，继续观察",
  );
  w.unmount();
});
it("starts with opening, reveals selected examination only on confirmation, and gates report preview on application", async () => {
  const d = newDraft();
  d.scenes[0].opening = "医生，我不舒服";
  d.scenes[0].reports = [{ kind: "test", title: "血常规" }];
  d.scenes[0].reports.push({
    kind: "check",
    title: "胸部CT",
    exam: "胸部CT平扫",
    conclusion: "双肺未见明显异常",
  });
  d.bodyValues = [{ itemId: "1", value: "病例体温38度" }];
  caseApi.mockImplementation((path) =>
    Promise.resolve(
      path === "/metadata"
        ? {
            bodyItems: [
              {
                id: "1",
                category: "生命体征",
                section: "体温",
                name: "测量体温",
                defaultValue: "正常36度",
              },
            ],
          }
        : path.endsWith("conversation")
          ? "两天了"
          : d,
    ),
  );
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: "/cases/:id", component: Page }],
  });
  await router.push("/cases/1");
  await router.isReady();
  const w = mount(Page, {
    global: {
      plugins: [router],
      stubs: {
        CaseImage: true,
        CaseModal: { template: "<div><slot/></div>" },
        ReportPreview: true,
      },
    },
  });
  await flushPromises();
  expect(w.text()).toContain("医生，我不舒服");
  expect(w.text()).not.toContain("病例体温38度");
  const button = (text) => w.findAll("button").find((b) => b.text() === text);
  const historyRows = w.findAll(".practice-history-item");
  await historyRows[1].get("summary").trigger("click");
  await historyRows[1].get("textarea").setValue("已填写的主诉");
  await historyRows[2].get("summary").trigger("click");
  expect(historyRows[1].element.open).toBe(false);
  expect(historyRows[2].element.open).toBe(true);
  await historyRows[1].get("summary").trigger("click");
  expect(historyRows[2].element.open).toBe(false);
  expect(historyRows[1].get("textarea").element.value).toBe("已填写的主诉");
  await button("体格检查").trigger("click");
  await w.get("input[type=checkbox]").setValue(true);
  expect(w.text()).not.toContain("病例体温38度");
  await button("确认本次查体").trigger("click");
  expect(w.text()).toContain("病例体温38度");
  expect(w.text()).not.toContain("正常36度");
  await button("确定").trigger("click");
  await button("辅助检查").trigger("click");
  expect(button("查看报告")).toBeUndefined();
  await button("申请").trigger("click");
  expect(button("查看报告")).toBeDefined();
  await w.get('textarea[aria-label="问诊内容"]').setValue("多久了");
  await w.get("form").trigger("submit");
  await flushPromises();
  expect(w.text()).toContain("两天了");
  expect(button("导入病历")).toBeUndefined();
  await button("影像检查").trigger("click");
  await button("申请").trigger("click");
  await w.get("#practice-conclusion").setValue("已有内容");
  await w
    .findAll("button")
    .filter((b) => b.text() === "查看报告")
    .at(-1)
    .trigger("click");
  w.findComponent({ name: "ReportPreview" }).vm.$emit("import-conclusion");
  await flushPromises();
  expect(w.get("#practice-conclusion").element.value).toBe(
    "已有内容\n\n检查项目：胸部CT平扫\n影像结论：双肺未见明显异常",
  );
  expect(w.findComponent({ name: "ReportPreview" }).exists()).toBe(false);
  await button("病历").trigger("click");
  expect(w.text()).not.toContain("病程记录 / 交接要点");
  expect(w.text()).not.toContain("内容汇总自本次练习记录");
  const recordRows = w.findAll(".practice-record__item");
  await recordRows[0].get("summary").trigger("click");
  await recordRows[1].get("summary").trigger("click");
  expect(recordRows[0].element.open).toBe(false);
  expect(recordRows[1].element.open).toBe(true);
  await recordRows[1].get("summary").trigger("click");
  expect(recordRows[1].element.open).toBe(false);
  expect(w.text()).toContain("检查项目：胸部CT平扫");
  await button("辅助检查").trigger("click");
  await w.get("#practice-conclusion").setValue("修改后的结论");
  expect(w.find(".practice-imported-summary").exists()).toBe(false);
  await button("病历").trigger("click");
  expect(w.text()).toContain("修改后的结论");
  expect(w.text()).not.toContain("双肺未见明显异常");
  await button("辅助检查").trigger("click");
  await w.get("#practice-conclusion").setValue("");
  await button("病历").trigger("click");
  expect(w.text()).not.toContain("修改后的结论");
  expect(caseApi).toHaveBeenCalledWith(
    "/1/practice/conversation",
    expect.objectContaining({
      body: { question: "多久了", history: [], stageIndex: 0 },
    }),
  );
  w.unmount();
});

it("keeps stage and exact payload on failure, advances only after saving all five modules", async () => {
  const draft = newDraft();
  draft.scenes = [
    { id: "10", name: "接诊", opening: "第一句", reports: [] },
    {
      id: "11",
      name: "介入治疗",
      opening: "医生，为什么需要介入治疗？",
      reports: [],
    },
  ];
  let fails = true;
  const submissions = [];
  caseApi.mockImplementation((path, options) => {
    if (path.endsWith("/evaluation"))
      return Promise.resolve({
        stage: "接诊",
        total: "0",
        maxTotal: "5",
        items: [
          {
            id: "5",
            name: "主诉采集",
            score: "0",
            maxScore: "5",
            reason: "尚未记录",
            evidence: [],
          },
        ],
      });
    if (path.endsWith("/stages")) {
      submissions.push(options.body);
      return fails
        ? Promise.reject(new Error("网络错误"))
        : Promise.resolve({
            practiceId: "1",
            nextStage: options.body.stageIndex + 1,
            completed: options.body.stageIndex === 1,
          });
    }
    if (path.endsWith("/conversation")) return Promise.resolve("胸口不舒服");
    return Promise.resolve(path === "/metadata" ? { bodyItems: [] } : draft);
  });
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: "/cases/:id", component: Page }],
  });
  await router.push("/cases/2");
  await router.isReady();
  const w = mount(Page, {
    global: {
      plugins: [router],
      stubs: {
        CaseImage: true,
        PatientMessages: true,
        ReportPreview: true,
        CaseModal: { template: "<div><slot/></div>" },
      },
    },
  });
  await flushPromises();
  await w
    .findAll("button")
    .find((b) => b.text() === "处置计划")
    .trigger("click");
  w.findComponent(PracticeOrders).vm.$emit("update:modelValue", [
    { kind: "药物医嘱", name: "测试药品", dose: 5 },
  ]);
  await flushPromises();
  await w.get('textarea[aria-label="问诊内容"]').setValue("哪里不舒服？");
  await w.get(".practice-chat form").trigger("submit");
  await flushPromises();
  await w.get(".practice-evaluate").trigger("click");
  await flushPromises();
  expect(w.text()).toContain("主诉采集");
  expect(submissions).toHaveLength(0);
  expect(caseApi).toHaveBeenCalledWith(
    "/2/practice/evaluation",
    expect.objectContaining({
      body: expect.objectContaining({
        stageIndex: 0,
        notes: expect.objectContaining({orders: "测试药品 5"}),
        dialogues: [{ question: "哪里不舒服？", answer: "胸口不舒服", occurredAt: expect.any(String) }],
        viewedReports: [],
      }),
    }),
  );
  w.findComponent(PracticeEvaluation).vm.$emit("close");
  await flushPromises();
  const next = () => w.get(".practice-next-stage");
  await next().trigger("click");
  await flushPromises();
  expect(w.text()).toContain("网络错误");
  expect(next().text()).toBe("下一阶段");
  expect(submissions[0]).toMatchObject({
    sceneId: "10",
    stageIndex: 0,
    dialogues: [{ question: "哪里不舒服？", answer: "胸口不舒服", occurredAt: expect.any(String) }],
    examinations: [],
    applied: [],
    orders: [{ kind: "药物医嘱", name: "测试药品", dose: "5" }],
  });
  fails = false;
  await next().trigger("click");
  await flushPromises();
  expect(submissions[1]).toEqual(submissions[0]);
  expect(next().text()).toBe("完成练习");
  expect(w.get(".practice-toolbar").text()).toContain("介入治疗");
  expect(w.text()).toContain("交接与处置记录");
  expect(w.findAll(".intervention-record__card")).toHaveLength(4);
  expect(w.text()).not.toContain("已获取关键结果");
  expect(w.text()).not.toContain("隐藏记录");
  expect(w.find(".practice-history-item").exists()).toBe(false);
  await w.get('textarea[aria-label="风险沟通"]').setValue("已解释获益与风险");
  await w
    .get('textarea[aria-label="问诊内容"]')
    .setValue("我来向您解释治疗的目的。");
  await w.get(".practice-chat form").trigger("submit");
  await flushPromises();
  expect(caseApi).toHaveBeenCalledWith(
    "/2/practice/conversation",
    expect.objectContaining({
      body: expect.objectContaining({
        stageIndex: 1,
        patientTurns: ["医生，为什么需要介入治疗？"],
      }),
    }),
  );
  await next().trigger("click");
  await flushPromises();
  expect(submissions[2].dialogues).toEqual([
    {
      question: "医生，为什么需要介入治疗？",
      answer: "我来向您解释治疗的目的。",
      occurredAt: expect.any(String),
    },
  ]);
  expect(submissions[2].notes.riskCommunication).toBe("已解释获益与风险");
  expect(w.find(".practice-next-stage").exists()).toBe(false);
  expect(w.get(".practice-stage-flow .active").text()).toContain("反馈");
  w.unmount();
});
import VoiceInputButton from '../../src/shared/components/VoiceInputButton.vue';
it.each(['exams','practices'])('student %s supports patient voice input without auto-send',async(kind)=>{
 const draft=newDraft();draft.scenes[0].opening='医生您好';
 caseApi.mockImplementation(path=>Promise.resolve(path==='/metadata'?{bodyItems:[]}:{draft,session:{attemptKey:'00000000-0000-0000-0000-000000000001',nextStage:0,status:'IN_PROGRESS',remainingSeconds:3600}}));
 const param=kind==='exams'?'examId':'practiceSessionId';
 const router=createRouter({history:createMemoryHistory(),routes:[{path:'/student/'+kind+'/:'+param+'/practice/:id',component:Page}]});
 await router.push('/student/'+kind+'/1/practice/3');await router.isReady();
 const w=mount(Page,{global:{plugins:[router],stubs:{CaseImage:true,PatientMessages:true,ReportPreview:true}}});
 await flushPromises();const voice=w.getComponent(VoiceInputButton);expect(voice.props('disabled')).toBe(false);expect(voice.text()).toContain('按住说话');
 await w.get('textarea[aria-label="问诊内容"]').setValue('你好');voice.vm.$emit('text','哪里不舒服？');await flushPromises();
 expect(w.get('textarea[aria-label="问诊内容"]').element.value).toBe('你好 哪里不舒服？');
 expect(caseApi.mock.calls.some(([path])=>path.endsWith('/conversation'))).toBe(false);w.unmount();caseApi.mockClear();
});
