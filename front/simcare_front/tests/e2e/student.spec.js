import { test, expect } from "@playwright/test";
test("学生登录进入工作台并访问三个模块", async ({ page }) => {
  await page.route("**/api/v1/auth/captcha", (r) =>
    r.fulfill({
      json: {
        data: {
          captchaId: "test",
          image:
            "data:image/gif;base64,R0lGODlhAQABAIAAAAAAAP///ywAAAAAAQABAAACAUwAOw==",
        },
      },
    }),
  );
  await page.route("**/api/v1/auth/login", (r) =>
    r.fulfill({
      json: {
        data: {
          token: "test",
          user: {
            permissionId: 100,
            username: "student01",
            nickName: "测试学生01",
          },
        },
      },
    }),
  );
  await page.route("**/api/v1/student/exams?**", (r) =>
    r.fulfill({
      json: {
        data: {
          items: [],
          total: 0,
          stats: { available: 0, completed: 0, inProgress: 0, dueThisWeek: 0 },
        },
      },
    }),
  );
  await page.route("**/api/v1/student/exams/results", (r) => r.fulfill({json:{data:{exams:[],dimensions:[]}}}));
  await page.goto("/");
  await page.getByLabel("用户名", { exact: true }).fill("student01");
  await page.getByLabel("密码", { exact: true }).fill("testpassword");
  await page.getByLabel("验证码", { exact: true }).fill("1234");
  await page.getByRole("button", { name: "登 录", exact: true }).click();
  await expect(page).toHaveURL(/\/student$/);
  await expect(
    page.getByRole("heading", { name: "你好，测试学生01" }),
  ).toBeVisible();
  for (const [label, id] of [
    ["我的首页", "home"],
    ["学习任务", "tasks"],
    ["成绩统计", "results"],
  ]) {
    const card = page.getByRole("link", { name: label, exact: true });
    await card.hover();
    await expect(card).toHaveCSS("outline-color", "rgb(0, 124, 115)");
    await card.click();
    await expect(page).toHaveURL(new RegExp("/student/" + id + "$"));
    await page
      .getByRole("link", { name: "返回学生工作台", exact: false })
      .click();
  }
  await page.setViewportSize({ width: 390, height: 844 });
  expect(
    await page.evaluate(
      () => document.documentElement.scrollWidth <= window.innerWidth,
    ),
  ).toBe(true);
});
