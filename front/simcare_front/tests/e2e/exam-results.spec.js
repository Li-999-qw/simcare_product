import { test, expect } from "@playwright/test";
test("teacher results filters, detail evidence and export", async ({
  page,
  context,
}) => {
  await page.addInitScript(() =>
    window.sessionStorage.setItem("simcare.auth.token", "test"),
  );
  const exam = {
    id: "12",
    name: "临床思维阶段考核",
    groupId: "3",
    groupName: "临床教学一组",
    caseId: "20",
    caseName: "胸痛患者接诊",
    endDate: "2026-12-20",
  };
  let queried = false;
  await context.route("**/api/v1/**", async (route) => {
    const u = new globalThis.URL(route.request().url());
    let data;
    if (u.pathname.endsWith("/auth/me"))
      data = { id: "200", permissionId: 200, nickName: "教师" };
    else if (u.pathname.endsWith("/exam-results/exams")) data = [exam];
    else if (u.pathname.endsWith("/exam-results/analytics"))
      data = {
        students: [
          {
            attemptId: "90",
            studentName: "张同学",
            studyId: "2026001",
            status: "COMPLETED",
            aiScoreStatus: "SUCCEEDED",
            aiScore: 8,
          },
        ],
        items: [
          {
            attemptId: "90",
            stage: 0,
            id: "1",
            name: "胸痛特征",
            dimension: "问诊",
            score: 5,
            maxScore: 5,
          },
          {
            attemptId: "90",
            stage: 0,
            id: "2",
            name: "心肺查体",
            dimension: "查体",
            score: 3,
            maxScore: 5,
          },
        ],
      };
    else if (u.pathname.endsWith("/exam-results/export")) {
      expect(u.searchParams.get("keyword")).toBe("张");
      data = { name: "考试成绩.xlsx", content: "UEs=" };
    } else if (
      u.pathname.endsWith("/exam-results/90") ||
      u.pathname.endsWith("/exam-results/90/manual")
    )
      data = {
        student: {
          studentName: "张同学",
          studyId: "2026001",
          groupName: exam.groupName,
          name: exam.name,
          caseName: exam.caseName,
          submittedAt: "2026-11-27 15:00:00",
          usedSeconds: 1320,
        },
        feedback: {
          stages: [
            {
              index: 0,
              name: "接诊",
              status: "SUCCEEDED",
              answers: [
                {
                  id: "E1",
                  source: "问诊对话",
                  content: {
                    question: "什么时候开始胸痛？",
                    answer: "今天早上开始的。",
                  },
                },
              ],
              items: [
                {
                  id: "1",
                  name: "胸痛特征与时间轴",
                  dimension: "问诊",
                  score: 5,
                  maxScore: 5,
                  reason: "明确询问起病时间。",
                  evidenceIds: ["E1"],
                  full: "完整询问时间与特点",
                },
              ],
            },
            {
              index: 1,
              name: "介入治疗",
              status: "SUCCEEDED",
              answers: [],
              items: [],
            },
          ],
        },
      };
    else if (u.pathname.endsWith("/exam-results")) {
      queried = true;
      data = {
        exam,
        total: 1,
        stats: {
          expected: 26,
          submitted: 20,
          pending: 2,
          graded: 18,
          failed: 0,
          average: 78.5,
          highest: 96,
          lowest: 52,
        },
        items: [
          {
            studentId: "100",
            studentName: "张同学",
            studyId: "2026001",
            attemptId: "90",
            status: "COMPLETED",
            submittedAt: "2026-11-27 15:00:00",
            usedSeconds: 1320,
            aiScoreStatus: "SUCCEEDED",
            aiScore: 85,
          },
        ],
      };
    } else throw new Error(u.pathname);
    await route.fulfill({ json: { code: "OK", data } });
  });
  await page.goto("/teacher/results");
  await expect(
    page.getByRole("heading", { name: "成绩统计", exact: true }),
  ).toBeVisible();
  await expect(page.locator("tbody")).toContainText("85.00");
  expect(queried).toBeTruthy();
  await expect(
    page.getByRole("link", { name: "自主评分", exact: true }),
  ).toHaveAttribute("href", "/teacher/results/90/manual?examId=12");
  const newPage = page.waitForEvent("popup");
  await page.getByRole("link", { name: "自主评分", exact: true }).click();
  const child = await newPage;
  await expect(
    child.getByRole("heading", { name: "自主评分", exact: true }),
  ).toBeVisible();
  await child.close();
  await page.getByRole("textbox", { name: "姓名或学号" }).fill("张");
  await page.getByRole("button", { name: "查询", exact: true }).click();
  await page.screenshot({
    path: "test-results/teacher-results.png",
    fullPage: true,
  });
  await page.getByRole("button", { name: "考试分析", exact: true }).click();
  await expect(
    page.getByRole("heading", { name: "评分维度雷达图" }),
  ).toBeVisible();
  await expect(
    page.getByRole("heading", { name: "维度失分占比" }),
  ).toBeVisible();
  await page.getByLabel("雷达图对比学生").selectOption("90");
  await expect(page.getByText("维度评分明细", { exact: true })).toHaveCount(0);
  await page.screenshot({
    path: "test-results/exam-analytics.png",
    fullPage: true,
  });
  await page.getByRole("button", { name: "学生成绩", exact: true }).click();
  const download = page.waitForEvent("download");
  await page.getByRole("button", { name: "导出成绩" }).click();
  expect((await download).suggestedFilename()).toBe("考试成绩.xlsx");
  await page.getByRole("link", { name: "查看详情" }).click();
  await expect(
    page.getByRole("heading", { name: "答卷与评分详情" }),
  ).toBeVisible();
  await page.getByRole("button", { name: "E1", exact: true }).click();
  await expect(
    page.getByText("什么时候开始胸痛？", { exact: true }),
  ).toBeVisible();
  await page.getByRole("button", { name: "E1", exact: true }).click();
  await page.screenshot({
    path: "test-results/teacher-result-detail.png",
    fullPage: true,
  });
  await page.getByRole("button", { name: "介入治疗", exact: false }).click();
  await expect(page.getByText("暂无对话记录")).toBeVisible();
});
