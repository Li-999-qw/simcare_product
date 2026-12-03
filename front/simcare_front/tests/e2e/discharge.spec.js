import { test, expect } from "@playwright/test";
test("discharge submits guidance without a diagnosis module", async ({
  page,
}) => {
  const draft = {
    version: 0,
    info: { name: "出院教学案例", diagnosis: "不应带入的标准答案" },
    patient: { name: "模拟患者", age: 62, gender: 1 },
    scenes: ["接诊", "介入治疗", "病房查房", "出院日"].map((name, i) => ({
      id: String(i + 10),
      name,
      opening: "医生，您好。",
      reports: [],
    })),
    bodyValues: [],
    scores: [],
  };
  let saved;
  await page.addInitScript(() =>
    window.sessionStorage.setItem("simcare.auth.token", "test-session"),
  );
  await page.route("**/api/v1/**", async (route) => {
    const url = route.request().url();
    let data = draft;
    if (url.endsWith("/auth/me")) data = { id: "1", permissionId: 200 };
    else if (url.includes("/medicines?"))
      data = [{ id: "123", name: "测试药品", unit: "mg" }];
    else if (url.endsWith("/metadata"))
      data = { bodyItems: [], dimensions: [] };
    else if (url.endsWith("/stages")) {
      saved = route.request().postDataJSON();
      data = {
        practiceId: "123",
        nextStage: saved.stageIndex + 1,
        completed: saved.stageIndex === 3,
      };
    } else if (url.endsWith("/feedback")) {
      data = {
        stages: draft.scenes.map((s, index) => ({
          index,
          name: s.name,
          status: "SUCCEEDED",
          answers: [
            {
              id: "E1",
              source: "临床记录",
              content: "已完成病情评估，向患者说明治疗和随访安排。",
            },
          ],
          items: [
            {
              id: String(index),
              name: "病情评估与沟通",
              dimension: "临床思维",
              maxScore: 25,
              score: 20,
              reason: "能够说明治疗安排，需进一步完善风险沟通。",
              full: "完整说明病情、治疗及注意事项",
              safetyCritical: false,
            },
          ],
        })),
      };
    } else if (url.endsWith("/speech")) {
      await route.fulfill({ status: 503, json: { message: "测试关闭语音" } });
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
  await page.getByRole("button", { name: "下一阶段", exact: true }).click();
  await expect(
    page.getByRole("heading", { name: "临床判断", exact: true }),
  ).toBeVisible();
  await page
    .locator(".practice-card")
    .filter({
      has: page.getByRole("heading", { name: "临床判断", exact: true }),
    })
    .locator("textarea")
    .fill("实际临床判断，病因待排");
  await page.getByRole("button", { name: "下一阶段", exact: true }).click();
  await expect(page.getByLabel("诊断名称")).toHaveCount(0);
  await expect(
    page.getByRole("button", { name: "出院诊断", exact: true }),
  ).toHaveCount(0);
  await expect(
    page.getByRole("button", { name: "病史采集", exact: true }),
  ).toHaveCount(0);
  await page.getByLabel("出院情况", { exact: true }).fill("症状改善，仍需随访");
  await page
    .getByRole("button", { name: "＋ 新增出院用药", exact: true })
    .click();
  await page.getByLabel("药品名称", { exact: true }).fill("测试");
  await page.getByRole("button", { name: "测试药品", exact: true }).click();
  await page.getByLabel("单次剂量", { exact: true }).fill("10");
  await page.getByLabel("频次", { exact: true }).fill("每日一次");
  await page.getByLabel("给药途径", { exact: true }).selectOption("口服");
  await page.getByLabel("疗程或时长", { exact: true }).fill("7天");
  await page.getByRole("button", { name: "确定", exact: true }).click();
  await expect(page.locator(".order-panel--discharge")).toContainText(
    "测试药品",
  );
  await expect(page.locator(".order-panel--discharge")).not.toContainText(
    "用药调整",
  );
  await expect(
    page.getByRole("button", { name: "编辑", exact: true }),
  ).toHaveCount(0);
  await page.screenshot({
    path: "test-results/discharge-medicines.png",
    fullPage: true,
  });
  await page.getByRole("button", { name: "随访计划", exact: true }).click();
  await page.getByRole("button", { name: "＋ 添加随访" }).click();
  await expect(
    page.getByRole("button", { name: "关闭添加随访", exact: true }),
  ).toHaveCount(0);
  await page.mouse.click(5, 5);
  await expect(page.locator(".followup-dialog")).toHaveCount(0);
  await page.getByRole("button", { name: "＋ 添加随访" }).click();
  await expect(page.getByLabel("复诊时间", { exact: true })).toHaveAttribute(
    "type",
    "date",
  );
  await page.getByLabel("复诊时间", { exact: true }).fill("2026-12-02");
  await page.getByLabel("复诊科室／地点", { exact: true }).fill("内科门诊");
  await page.getByLabel("复查项目", { exact: true }).fill("复查相关指标");
  await page.getByRole("button", { name: "确定添加", exact: true }).click();
  await expect(page.locator(".followup-table tbody tr")).toHaveCount(1);
  await expect(page.locator(".followup-table")).toContainText("2026-12-02");
  await expect(page.locator(".followup-table tbody button")).toHaveText("删除");
  await page.getByRole("button", { name: "＋ 添加随访" }).click();
  await page.getByLabel("复诊时间", { exact: true }).fill("2026-12-09");
  await page.getByLabel("复诊科室／地点", { exact: true }).fill("测试门诊");
  await page.getByRole("button", { name: "确定添加", exact: true }).click();
  await page
    .getByRole("button", { name: "删除随访：2026-12-09 测试门诊", exact: true })
    .click();
  await expect(page.locator(".followup-table tbody tr")).toHaveCount(1);
  await page.screenshot({
    path: "test-results/discharge-followups.png",
    fullPage: true,
  });
  await page.getByRole("button", { name: "健康教育", exact: true }).click();
  await expect(
    page.getByLabel("患者／家属理解确认", { exact: true }),
  ).toHaveCount(0);
  await page
    .getByLabel("异常症状与就医指引", { exact: true })
    .fill("按本病例交代的危险信号及时就医");
  await page.screenshot({ path: "test-results/discharge.png", fullPage: true });
  await page.getByRole("button", { name: "出院小结预览" }).click();
  await expect(page.locator(".discharge-preview")).toContainText(
    "症状改善，仍需随访",
  );
  await expect(page.locator(".discharge-preview")).toContainText("2026-12-02");
  await page.screenshot({
    path: "test-results/discharge-summary.png",
    fullPage: true,
  });
  await page.mouse.click(5, 5);
  await expect(page.locator(".discharge-preview")).toHaveCount(0);
  await page.getByRole("button", { name: "完成练习", exact: true }).click();
  expect(saved.stageIndex).toBe(3);
  expect(saved.discharge.diagnoses).toBeUndefined();
  expect(saved.discharge.followups[0].time).toBe("2026-12-02");
  expect(saved.notes.warning).toContain("危险信号");
  expect(saved.orders[0].name).toBe("测试药品");
  await expect(page.getByRole("heading", { name: "各阶段得分" })).toBeVisible();
  await expect(page.locator(".feedback-ring")).toContainText("80");
  await page.screenshot({ path: "test-results/feedback.png", fullPage: true });
  await page.getByRole("button", { name: "答题记录", exact: true }).click();
  await expect(page.locator(".feedback-answer")).toHaveCount(4);
});
