import { test, expect } from "@playwright/test";
test("teacher fills all rubric items, submits and reloads saved manual scores", async ({
  page,
  context,
}) => {
  await page.addInitScript(() =>
    window.sessionStorage.setItem("simcare.auth.token", "test"),
  );
  let manual = { version: 0, items: [] };
  await context.route("**/api/v1/**", async (route) => {
    const path = new globalThis.URL(route.request().url()).pathname;
    expect(route.request().headers().authorization).toBe("Bearer test");
    let data;
    if (path.endsWith("/auth/me"))
      data = { id: "200", permissionId: 200, nickName: "教师" };
    else if (path.endsWith("/90/manual") || path.endsWith("/exam-results/90")) {
      if (route.request().method() === "POST") {
        const body = route.request().postDataJSON();
        expect(body.items).toHaveLength(2);
        expect(Number(body.items[0].score)).toBe(3);
        expect(Number(body.items[1].score)).toBe(4.5);
        expect(body.version).toBe(0);
        manual = { ...body, version: 1 };
        data = { version: 1, total: 7.5 };
      } else
        data = {
          manual,
          student: {
            studentName: "张同学",
            studyId: "2026001",
            name: "临床思维考核",
            groupName: "教学一组",
            caseName: "胸痛接诊",
            usedSeconds: 1200,
            submittedAt: "2026-11-30 10:00:00",
          },
          feedback: {
            stages: [
              {
                index: 0,
                name: "接诊",
                status: "SUCCEEDED",
                answers: [
                  {
                    id: "E4",
                    source: "已确认查体",
                    content: {
                      batch: 1,
                      time: "2026-11-30T02:00:00Z",
                      name: "体温",
                      value: "37℃",
                    },
                  },
                  {
                    id: "E2",
                    source: "已确认查体",
                    content: {
                      batch: 1,
                      time: "2026-11-30T02:00:00Z",
                      category: "一般检查",
                      section: "生命体征",
                      name: "心率",
                      value: "80次/分",
                    },
                  },
                  {
                    id: "E3",
                    source: "已确认查体",
                    content: {
                      batch: 2,
                      time: "2026-11-30T02:10:00Z",
                      category: "一般检查",
                      section: "生命体征",
                      name: "心率",
                      value: "90次/分",
                    },
                  },
                  {
                    id: "E1",
                    source: "问诊对话",
                    content: { question: "哪里疼？", answer: "胸口疼。" },
                  },
                ],
                items: [
                  {
                    id: "1",
                    dimension: "问诊",
                    name: "主诉采集",
                    score: 5,
                    maxScore: 5,
                    reason: "已询问疼痛部位。",
                    full: "完整记录主诉",
                    evidenceIds: ["E1"],
                  },
                ],
              },
              {
                index: 1,
                name: "介入治疗",
                status: "SUCCEEDED",
                answers: [
                  {
                    id: "E10",
                    source: "介入治疗沟通",
                    content: {
                      patientQuestion: "治疗有风险吗？",
                      doctorAnswer: "我会说明风险。",
                    },
                  },
                  {
                    id: "E11",
                    source: "风险沟通",
                    content: "已说明主要风险。",
                  },
                ],
                items: [
                  {
                    id: "2",
                    dimension: "沟通",
                    name: "风险沟通",
                    score: 2,
                    maxScore: 5,
                    reason: "沟通不完整",
                    evidenceIds: ["E11"],
                    full: "说明治疗风险",
                  },
                ],
              },
              {
                index: 2,
                name: "病房查房",
                status: "SUCCEEDED",
                answers: [
                  { id: "E20", source: "临床判断", content: "病情稳定" },
                ],
                items: [],
              },
              {
                index: 3,
                name: "出院日",
                status: "SUCCEEDED",
                answers: [
                  { id: "E30", source: "饮食指导", content: "清淡饮食" },
                ],
                items: [],
              },
            ],
          },
        };
    } else throw new Error(path);
    await route.fulfill({ json: { code: "OK", data } });
  });
  await page.goto("/teacher/results/90/manual?examId=12");
  await expect(
    page.getByRole("heading", { name: "自主评分", exact: true }),
  ).toBeVisible();
  await expect(
    page.getByText("已询问疼痛部位。", { exact: false }),
  ).toBeVisible();
  await page.getByRole("button", { name: "提交评分", exact: true }).click();
  await expect(page.getByRole("alert")).toContainText("主诉采集");
  await page.getByLabel("教师得分：主诉采集", { exact: true }).fill("3");
  await page
    .getByLabel("评语：主诉采集", { exact: true })
    .fill("仍需补充起病时间");
  await expect(
    page.getByRole("columnheader", { name: "AI 得分" }),
  ).toBeVisible();
  await page.getByText("已询问疼痛部位。", { exact: true }).hover();
  await expect(page.getByRole("tooltip")).toContainText("已询问疼痛部位。");
  await page.getByRole("button", { name: "E1", exact: true }).click();
  await expect(page.getByText("哪里疼？", { exact: true })).toBeVisible();
  await page.getByRole("button", { name: "病史采集", exact: true }).click();
  await expect(
    page.getByRole("dialog", { name: "病史采集", exact: true }),
  ).toBeVisible();
  await expect(page.locator(".formatted-records>div")).toHaveCount(9);
  await expect(page.locator(".formatted-records dd").first()).toHaveText(
    "未填写",
  );
  await page.getByRole("button", { name: "关闭记录弹框" }).click();
  await page.getByRole("button", { name: "鉴别诊断", exact: true }).click();
  await expect(page.locator(".formatted-records>div")).toHaveCount(4);
  await page.getByRole("button", { name: "关闭记录弹框" }).click();
  await page.getByRole("button", { name: "体格检查", exact: true }).click();
  await expect(page.getByText("80次/分", { exact: true })).toBeVisible();
  await expect(page.getByText("90次/分", { exact: true })).toBeVisible();
  await page.screenshot({
    path: "test-results/reception-examinations.png",
    fullPage: true,
  });
  await page.getByRole("button", { name: "关闭记录弹框" }).click();
  await expect(
    page.getByRole("button", { name: "查看时间线", exact: true }),
  ).toHaveCount(0);
  await expect(page.locator(".record-timeline li")).toHaveCount(3);
  await expect(page.getByText("未记录操作时间", { exact: true })).toBeVisible();
  await page.locator(".timeline-card .full-text").first().hover();
  await expect(page.getByRole("tooltip")).toContainText("37℃");
  await expect(page.getByRole("tooltip")).toContainText("80次/分");
  await page.screenshot({
    path: "test-results/reception-timeline.png",
    fullPage: true,
  });
  const steps = await page.locator(".result-stages").boundingBox();
  const timeline = await page.locator(".stage-timeline").boundingBox();
  const columns = await page.locator(".detail-columns").boundingBox();
  expect(timeline.y).toBeGreaterThanOrEqual(steps.y + steps.height);
  expect(columns.y).toBeGreaterThanOrEqual(timeline.y + timeline.height);
  await page.setViewportSize({ width: 700, height: 1000 });
  const slider = page.getByRole("slider", { name: "拖动查看时间线" });
  await expect(slider).toBeEnabled();
  await slider.focus();
  await slider.press("End");
  await expect
    .poll(() =>
      page.locator(".record-timeline").evaluate((el) => el.scrollLeft),
    )
    .toBeGreaterThan(0);
  await page.setViewportSize({ width: 1280, height: 1000 });
  await expect(
    page.getByLabel("教师得分：主诉采集", { exact: true }),
  ).toHaveValue("3");
  await page.screenshot({
    path: "test-results/manual-scoring.png",
    fullPage: true,
  });
  await page.getByRole("button", { name: "介入治疗", exact: false }).click();
  await page.getByLabel("教师得分：风险沟通", { exact: true }).fill("4.5");
  await expect(page.getByText("治疗有风险吗？", { exact: true })).toBeVisible();
  await page.getByRole("button", { name: "E11", exact: true }).click();
  await expect(
    page.getByRole("dialog", { name: "风险沟通", exact: true }),
  ).toContainText("已说明主要风险。");
  await page.getByRole("button", { name: "关闭记录弹框" }).click();
  for (const [stageName, moduleName, text, count] of [
    ["介入治疗", "风险沟通", "已说明主要风险。", 1],
    ["病房查房", "病情变化", "病情稳定", 5],
    ["出院日", "健康教育", "清淡饮食", 5],
  ]) {
    await page.getByRole("button", { name: stageName, exact: false }).click();
    await page.getByRole("button", { name: moduleName, exact: true }).click();
    await expect(page.locator(".formatted-records>div")).toHaveCount(count);
    await expect(page.getByRole("dialog")).toContainText(text);
    await page.getByRole("button", { name: "关闭记录弹框" }).click();
    await expect(
      page.getByRole("region", { name: stageName + "时间线" }),
    ).toBeVisible();
  }

  await page.getByRole("button", { name: "提交评分", exact: true }).click();
  await expect(page.getByRole("status")).toContainText("评分提交成功");
  await page.reload();
  await expect(
    page.getByLabel("教师得分：主诉采集", { exact: true }),
  ).toHaveValue("3");
  await expect(page.getByLabel("评语：主诉采集", { exact: true })).toHaveValue(
    "仍需补充起病时间",
  );
});
