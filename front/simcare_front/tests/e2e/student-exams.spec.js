import { test, expect } from "@playwright/test";
test("student exam table, search, pagination, entry and resume", async ({
  page,
}) => {
  let stage = 0;
  const exams = Array.from({ length: 11 }, (_, i) => ({
    id: String(i + 1),
    name: `教学组考试${i + 1}`,
    groupName: "临床一组",
    teacherName: "教师",
    caseName: "胸痛案例",
    endDate: "2026-12-30",
    publishedDate: "2026-11-27",
    duration: 60,
    status: i === 10 ? "EXPIRED" : "AVAILABLE",
  }));
  const draft = {
    version: 1,
    info: { name: "胸痛案例" },
    patient: { name: "患者", age: 65, gender: 1 },
    bodyValues: [],
    scores: [],
    scenes: [
      { id: "10", name: "接诊", opening: "医生，我胸口疼。", reports: [] },
      {
        id: "11",
        name: "介入治疗",
        opening: "医生，需要怎么治疗？",
        reports: [],
      },
    ],
  };
  await page.addInitScript(() =>
    window.sessionStorage.setItem("simcare.auth.token", "test"),
  );
  await page.route("**/api/v1/**", async (route) => {
    const req = route.request(),
      url = new globalThis.URL(req.url());
    let data;
    if (url.pathname.endsWith("/auth/me"))
      data = { id: "100", permissionId: 100, nickName: "测试学生" };
    else if (url.pathname.endsWith("/start"))
      data = { caseId: "20", status: "IN_PROGRESS" };
    else if (url.pathname.endsWith("/metadata")) data = { bodyItems: [] };
    else if (url.pathname.endsWith("/cases/20"))
      data = {
        draft,
        session: {
          attemptKey: "server-attempt",
          nextStage: stage,
          status: "IN_PROGRESS",
          remainingSeconds: 3600,
        },
      };
    else if (url.pathname.endsWith("/practice/stages")) {
      expect(req.postDataJSON().attemptKey).toBe("server-attempt");
      stage++;
      data = { practiceId: "90", nextStage: stage, completed: false };
    } else if (url.pathname.endsWith("/student/exams")) {
      const list = exams.filter(
        (r) =>
          r.name.includes(url.searchParams.get("keyword") || "") &&
          (!url.searchParams.get("status") ||
            r.status === url.searchParams.get("status")),
      );
      const p = Number(url.searchParams.get("page"));
      data = {
        items: list.slice((p - 1) * 10, p * 10),
        total: list.length,
        stats: { available: 10, completed: 0, inProgress: 0, dueThisWeek: 2 },
      };
    } else if (url.pathname.endsWith("/speech")) data = { audio: "" };
    else throw new Error("Unexpected request: " + url.pathname);
    await route.fulfill({ json: { code: "OK", data } });
  });
  await page.goto("/student/tasks");
  await expect(page.getByRole("heading", { name: "我的考试" })).toBeVisible();
  await expect(page.locator("tbody tr")).toHaveCount(10);
  await expect(page.locator(".stat-card")).toHaveCount(4);
  await expect(page.locator(".stat-card").first()).toContainText("10");
  await page.getByLabel("考试状态").selectOption("EXPIRED");
  await expect(page.locator("tbody tr")).toHaveCount(1);
  await page.getByLabel("考试状态").selectOption("");
  await expect(page.locator("tbody tr")).toHaveCount(10);
  await page.screenshot({
    path: "test-results/student-exams.png",
    fullPage: true,
  });
  await page.getByRole("button", { name: "下一页" }).click();
  await expect(page.getByRole("button", { name: "已截止" })).toBeDisabled();
  await page.getByLabel("考试名称").fill("教学组考试2");
  await page.getByRole("button", { name: "查询", exact: true }).click();
  await expect(page.locator("tbody tr")).toHaveCount(1);
  await page.getByRole("button", { name: "进入考试" }).click();
  await expect(page.getByRole("dialog")).toContainText("开始后即计时");
  await page.screenshot({ path: "test-results/exam-confirm.png" });
  await page.getByRole("button", { name: "开始考试", exact: true }).click();
  await expect(page).toHaveURL(/student\/exams\/2\/practice\/20/);
  await expect(page.getByText("学生考试", { exact: true })).toBeVisible();
  await expect(page.getByRole("link", { name: "返回案例编辑" })).toHaveCount(0);
  await expect(page.getByRole("button", { name: "实时评价" })).toHaveCount(0);
  await expect(page.getByRole("timer")).toContainText("剩余时间");
  await expect(
    page.getByText("医生，我胸口疼。", { exact: true }),
  ).toBeVisible();
  await page.getByRole("button", { name: "下一阶段", exact: true }).click();
  await expect(
    page.getByText("医生，需要怎么治疗？", { exact: true }),
  ).toBeVisible();
  await page.reload();
  await expect(
    page.getByText("医生，需要怎么治疗？", { exact: true }),
  ).toBeVisible();
});
