import { test, expect } from "@playwright/test";
test("student practice cards, search, pagination and entry", async ({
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
      data = { sessionId:"31", caseId: "20", status: "IN_PROGRESS" };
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
    } else if (url.pathname.endsWith("/student/practices")) {
      const list = exams.filter(
        (r) =>
          r.name.includes(url.searchParams.get("keyword") || "") &&
          (!url.searchParams.get("status") ||
            r.status === url.searchParams.get("status")),
      );
      const p = Number(url.searchParams.get("page"));
      data = {
        items: list.slice((p - 1) * 9, p * 9),
        total: list.length,
        stats: { available: 10, completed: 0, inProgress: 0, dueThisWeek: 2 },
      };
    } else if (url.pathname.endsWith("/speech")) data = { audio: "" };
    else throw new Error("Unexpected request: " + url.pathname);
    await route.fulfill({ json: { code: "OK", data } });
  });
  await page.goto("/student/tasks?tab=practice");
  await expect(page.getByRole("heading", { name: "我的练习" })).toBeVisible();
  await expect(page.locator(".practice-card")).toHaveCount(9);
  await page.getByRole("button",{name:"下一页"}).click();
  await expect(page.locator(".practice-card")).toHaveCount(2);
  await page.getByLabel("查找案例").fill("教学组考试3");
  await page.getByRole("button",{name:"搜索",exact:true}).click();
  await expect(page.locator(".practice-card")).toHaveCount(1);
  await page.screenshot({path:"test-results/my-practices.png",fullPage:true});
  await page.locator(".practice-card").click();
  await expect(page).toHaveURL(/student\/practices\/31\/practice\/20/);
  await expect(page.getByRole("link",{name:"返回我的练习"})).toBeVisible();
  await expect(page.getByRole("timer")).toHaveCount(0);
  await expect(page.getByRole("button",{name:"实时评价"})).toBeVisible();
});
