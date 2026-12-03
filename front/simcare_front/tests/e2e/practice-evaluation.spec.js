import { test, expect } from "@playwright/test";
test("evaluation sits between edit and next stage and shows per-item evidence", async ({
  page,
}) => {
  const draft = {
    version: 0,
    info: { name: "接诊练习", overview: "模拟教学场景" },
    patient: { name: "模拟患者", age: 58, gender: 1 },
    scenes: [
      { id: "10", name: "接诊", opening: "医生，我胸口有些疼。", reports: [] },
      { id: "11", name: "复诊", reports: [] },
    ],
    bodyValues: [],
    scores: [],
  };
  let payload;
  await page.addInitScript(() =>
    window.sessionStorage.setItem("simcare.auth.token", "test-session"),
  );
  await page.route("**/api/v1/**", async (route) => {
    const path = new globalThis.URL(route.request().url()).pathname;
    let data;
    if (path.endsWith("/auth/me")) data = { id: "1", permissionId: 200 };
    else if (path.endsWith("/metadata"))
      data = { bodyItems: [], dimensions: [] };
    else if (path.endsWith("/evaluation")) {
      payload = route.request().postDataJSON();
      data = {
        stage: "接诊",
        total: "3",
        maxTotal: "10",
        items: [
          {
            id: "1",
            name: "主诉采集",
            dimension: "问诊",
            score: "3",
            maxScore: "5",
            reason: "已记录症状部位，尚未明确发作持续时间及诱因。",
            evidence: [{ id: "E1", source: "主诉", content: "胸口疼痛" }],
          },
          {
            id: "2",
            name: "生命体征检查",
            dimension: "查体",
            score: "0",
            maxScore: "5",
            reason: "尚未确认任何生命体征查体项目。",
            evidence: [],
          },
        ],
      };
    } else if (path.endsWith("/speech")) {
      await route.fulfill({
        status: 503,
        json: { message: "模拟测试不启用语音" },
      });
      return;
    } else data = draft;
    await route.fulfill({ json: { code: "OK", data } });
  });
  await page.setViewportSize({ width: 1440, height: 1000 });
  await page.goto("/teacher/case-library/1/practice");
  const edit = await page
    .getByRole("link", { name: "返回案例编辑" })
    .boundingBox();
  const evaluate = page.getByRole("button", { name: "实时评价", exact: true });
  const box = await evaluate.boundingBox();
  const next = await page
    .getByRole("button", { name: "下一阶段" })
    .boundingBox();
  expect(box.x).toBeGreaterThan(edit.x);
  expect(box.x).toBeLessThan(next.x);
  await evaluate.click();
  await expect(page.getByRole("dialog", { name: "实时评价" })).toBeVisible();
  await expect(page.getByText("1. 主诉采集")).toBeVisible();
  await expect(page.getByText("查看操作依据", { exact: false })).toHaveCount(0);
  await expect(page.getByRole("button", { name: "关闭实时评价" })).toHaveCount(
    0,
  );
  expect(payload.stageIndex).toBe(0);
  expect(payload.viewedReports).toEqual([]);
  await page.screenshot({
    path: "test-results/practice-evaluation.png",
    fullPage: true,
  });
  await page.mouse.click(10, 10);
  await expect(page.getByRole("dialog")).toHaveCount(0);
  await expect(page.getByRole("button", { name: "下一阶段" })).toBeEnabled();
});
