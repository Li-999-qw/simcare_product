import { test, expect } from "@playwright/test";
test("second stage shows handover records and sends patient-led dialogue", async ({
  page,
}) => {
  const draft = {
    version: 0,
    info: { name: "介入治疗教学案例", overview: "模拟教学场景" },
    patient: { name: "模拟患者", age: 62, gender: 1 },
    scenes: [
      { id: "10", name: "接诊", opening: "医生，您好。", reports: [] },
      {
        id: "11",
        name: "介入治疗",
        opening: "医生，为什么需要介入治疗？",
        status: "本阶段病情",
        reports: [],
      },
    ],
    bodyValues: [],
    scores: [],
  };
  let conversation, saved;
  await page.addInitScript(() =>
    window.sessionStorage.setItem("simcare.auth.token", "test-session"),
  );
  await page.route("**/api/v1/**", async (route) => {
    const path = route.request().url();
    let data = draft;
    if (path.endsWith("/auth/me")) data = { id: "1", permissionId: 200 };
    else if (path.endsWith("/metadata"))
      data = { bodyItems: [], dimensions: [] };
    else if (path.endsWith("/stages")) {
      saved = route.request().postDataJSON();
      data = {
        nextStage: saved.stageIndex + 1,
        completed: saved.stageIndex === 1,
      };
    } else if (path.endsWith("/conversation")) {
      conversation = route.request().postDataJSON();
      data = "我明白了，治疗之后需要注意什么？";
    } else if (path.endsWith("/speech")) {
      await route.fulfill({ status: 503, json: { message: "测试不启用语音" } });
      return;
    }
    await route.fulfill({ json: { code: "OK", data } });
  });
  await page.setViewportSize({ width: 1600, height: 1000 });
  await page.goto("/teacher/case-library/1/practice");
  await page.getByRole("button", { name: "下一阶段", exact: true }).click();
  await expect(
    page.getByRole("heading", { name: "交接与处置记录" }),
  ).toBeVisible();
  await expect(
    page.getByRole("button", { name: "病史采集", exact: true }),
  ).toHaveCount(0);
  await page
    .getByLabel("风险沟通", { exact: true })
    .fill("已向患者解释介入治疗的获益、风险及替代方案。");
  await page.getByLabel("问诊内容").fill("我来为您说明治疗的目的。");
  await page.getByRole("button", { name: "发送", exact: true }).click();
  await expect(
    page.getByText("我明白了，治疗之后需要注意什么？", { exact: true }),
  ).toBeVisible();
  expect(conversation.patientTurns).toEqual(["医生，为什么需要介入治疗？"]);
  await page.screenshot({
    path: "test-results/intervention.png",
    fullPage: true,
  });
  await page.getByRole("button", { name: "完成练习", exact: true }).click();
  expect(saved.notes.riskCommunication).toContain("获益、风险");
  expect(saved.dialogues).toEqual([
    {
      question: "医生，为什么需要介入治疗？",
      answer: "我来为您说明治疗的目的。",
      occurredAt: expect.any(String),
    },
  ]);
});
