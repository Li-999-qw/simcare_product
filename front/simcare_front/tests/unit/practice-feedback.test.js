import { mount, flushPromises } from "@vue/test-utils";
import { it, expect, vi, afterEach } from "vitest";
import Feedback from "../../src/features/cases/PracticeFeedback.vue";
import { caseApi } from "../../src/features/cases/case-api";
vi.mock("../../src/features/cases/case-api", () => ({ caseApi: vi.fn() }));
afterEach(() => vi.useRealTimers());
it("shows submitted answers, filters stages and refreshes unfinished scoring", async () => {
  vi.useFakeTimers();
  const stages = [0, 1].map((index) => ({
    index,
    name: index ? "介入治疗" : "接诊",
    status: index ? "PENDING" : "SUCCEEDED",
    answers: [
      {
        id: "E1",
        source: "问诊对话",
        content: { question: "哪里不舒服？", answer: "胸痛" },
      },
    ],
    items: [
      {
        id: String(index),
        name: index ? "风险沟通" : "病史采集",
        dimension: "问诊",
        maxScore: 10,
        score: index ? null : 8,
        reason: "仍需补充",
      },
    ],
  }));
  caseApi.mockImplementation(async () =>
    JSON.parse(JSON.stringify({ stages })),
  );
  const w = mount(Feedback, {
    props: {
      caseId: "1",
      practiceId: "2",
      draft: { info: {}, patient: { name: "模拟患者" }, scenes: [] },
    },
    global: { stubs: { CaseImage: true } },
  });
  await flushPromises();
  expect(w.text()).toContain("评分中");
  expect(w.get(".feedback-ring").text()).toContain("待评");
  await w.get("select").setValue(1);
  expect(w.findAll(".feedback-item")).toHaveLength(1);
  expect(w.get(".feedback-item").text()).toContain("风险沟通");
  await w.findAll(".feedback-tabs button")[1].trigger("click");
  expect(w.text()).toContain("医生：哪里不舒服？");
  stages[1].status = "SUCCEEDED";
  stages[1].items[0].score = 10;
  await vi.advanceTimersByTimeAsync(5000);
  await flushPromises();
  expect(w.get(".feedback-ring").text()).toContain("18");
  expect(caseApi).toHaveBeenCalledTimes(2);
  w.unmount();
  await vi.advanceTimersByTimeAsync(10000);
  expect(caseApi).toHaveBeenCalledTimes(2);
});
