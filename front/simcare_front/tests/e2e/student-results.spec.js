import { test, expect } from "@playwright/test";
test("student results charts and case filtering without grade table", async ({
  page,
}) => {
  await page.addInitScript(() =>
    window.sessionStorage.setItem("simcare.auth.token", "student-test"),
  );
  let empty = false;
  await page.route("**/api/v1/**", async (route) => {
    const path = new globalThis.URL(route.request().url()).pathname;
    if (path.endsWith("/auth/me"))
      return route.fulfill({
        json: { data: { id: "100", permissionId: 100, nickName: "张同学" } },
      });
    expect(path).toBe("/api/v1/student/exams/results");
    await route.fulfill({
      json: {
        data: empty
          ? { exams: [], dimensions: [] }
          : {
              exams: Array.from({ length: 12 }, (_, i) => ({
                id: String(i + 1),
                name: "临床考试" + (i + 1),
                caseName: i === 11 ? "腰痛接诊" : "胸痛患者接诊",
                caseId: i === 11 ? "2" : "1",
                groupName: "教学一组",
                status: i === 11 ? "IN_PROGRESS" : "COMPLETED",
                aiScoreStatus:
                  i === 11
                    ? "NOT_SUBMITTED"
                    : i === 10
                      ? "PENDING"
                      : "SUCCEEDED",
                aiScore: i === 10 ? null : 60 + i,
                aiMaxScore: 100,
                submittedAt: "2026-11-" + String(i + 10) + " 10:00:00",
              })),
              dimensions: [
                { examId: "1", dimension: "问诊", score: 8, maxScore: 10 },
                { examId: "1", dimension: "查体", score: 6, maxScore: 10 },
                { examId: "1", dimension: "诊断", score: 9, maxScore: 10 },
              ],
            },
      },
    });
  });
  await page.goto("/student/results");
  await expect(
    page.getByRole("heading", { name: "成绩统计", exact: true }),
  ).toBeVisible();
  await expect(
    page.getByRole("img", { name: "最近考试得分趋势" }),
  ).toBeVisible();
  await expect(
    page.getByRole("img", { name: "各评分维度得分率雷达图" }),
  ).toBeVisible();
  await expect(page.getByRole("table")).toHaveCount(0);
  await page.getByLabel("案例筛选").selectOption("2");
  await expect(page.getByText("暂无已完成的维度评分")).toBeVisible();
  await page.getByLabel("案例筛选").selectOption("1");
  await expect(
    page.getByRole("img", { name: "各评分维度得分率雷达图" }),
  ).toBeVisible();
  await page.screenshot({
    path: "test-results/student-results.png",
    fullPage: true,
  });
  empty = true;
  await page.getByRole("button", { name: "刷新数据" }).click();
  await expect(page.getByText("暂无已完成的维度评分")).toBeVisible();
});
