import { test, expect } from "@playwright/test";
test("login layout, captcha refresh and registration roles", async ({
  page,
}) => {
  let requests = 0;
  await page.route("**/api/v1/auth/captcha", async (route) => {
    requests++;
    await route.fulfill({
      json: {
        code: "OK",
        data: {
          captchaId: String(requests),
          image:
            "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+a7l8AAAAASUVORK5CYII=",
        },
      },
    });
  });
  await page.goto("/");
  await expect(page.getByRole("heading", { name: "欢迎登录" })).toBeVisible();
  await page.getByRole("button", { name: "点击验证码换图" }).click();
  await expect.poll(() => requests).toBe(2);
  await expect(page.getByRole("button", { name: "刷新验证码" })).toHaveCount(0);
  await page.getByRole("button", { name: "注册账号" }).click();
  await expect(page.getByRole("radio", { name: "学生" })).toBeVisible();
  await expect(page.getByRole("radio", { name: "教师" })).toBeVisible();
  await expect(page.getByRole("radio", { name: "管理员" })).toHaveCount(0);
  await expect(page.getByRole("dialog", { name: "创建账号" })).toBeVisible();
  await expect(
    page.locator("dialog details, dialog select, dialog #captcha-code"),
  ).toHaveCount(0);
  await expect.poll(() => requests).toBe(2);
  await page.getByRole("heading", { name: "个人资料" }).click();
  await expect(page.getByLabel("学号", { exact: true })).toBeVisible();
  const fits = await page
    .getByRole("dialog")
    .evaluate((node) => node.scrollHeight <= node.clientHeight);
  expect(fits).toBeTruthy();
  await page.getByRole("button", { name: "立即登录" }).click();
  await expect(page.getByRole("dialog")).not.toBeVisible();
  await expect(page.getByRole("heading", { name: "欢迎登录" })).toBeVisible();
  await page.getByRole("button", { name: "注册账号" }).click();
  await page.keyboard.press("Escape");
  await expect(page.getByRole("dialog")).not.toBeVisible();
  await page.getByRole("button", { name: "注册账号" }).click();
  await page.setViewportSize({ width: 390, height: 844 });
  expect(
    await page.evaluate(
      () => document.documentElement.scrollWidth <= window.innerWidth,
    ),
  ).toBeTruthy();

  let registration;
  await page.route("**/api/v1/auth/register", async (route) => {
    registration = route.request().postDataJSON();
    await route.fulfill({
      status: 201,
      json: { code: "OK", data: { id: "42" } },
    });
  });
  await page
    .getByRole("dialog")
    .getByLabel("用户名", { exact: true })
    .fill("student-test");
  await page
    .getByRole("dialog")
    .getByLabel("姓名", { exact: true })
    .fill("测试用户");
  await page
    .getByRole("dialog")
    .getByLabel("密码", { exact: true })
    .fill("test-password");
  await page
    .getByRole("dialog")
    .getByLabel("确认密码", { exact: true })
    .fill("test-password");
  await page.getByRole("button", { name: "创建账号", exact: true }).click();
  await expect(page.getByRole("dialog")).not.toBeVisible();
  await expect(page.getByRole("status")).toHaveText(
    "注册成功，请使用新账号登录",
  );
  expect(registration).not.toHaveProperty("captchaId");
  expect(registration).not.toHaveProperty("captchaCode");
});
