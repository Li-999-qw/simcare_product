import { test, expect } from "@playwright/test";
test("refresh retains validated login and expired tokens return to login", async ({
  page,
}) => {
  let expired = false;
  await page.route("**/api/v1/auth/me", (route) =>
    route.fulfill({
      status: expired ? 401 : 200,
      json: expired
        ? { message: "登录已过期" }
        : {
            code: "OK",
            data: {
              id: "1",
              username: "student",
              nickName: "测试学生",
              permissionId: 100,
            },
          },
    }),
  );
  await page.route("**/api/v1/auth/captcha", (route) =>
    route.fulfill({
      json: { code: "OK", data: { captchaId: "test", image: "" } },
    }),
  );
  await page.goto("/");
  await page.evaluate(() =>
    globalThis.sessionStorage.setItem("simcare.auth.token", "saved-token"),
  );
  await page.goto("/student");
  await expect(page).toHaveURL(/\/student$/);
  await page.reload();
  await expect(page).toHaveURL(/\/student$/);
  expired = true;
  await page.reload();
  await expect(page).toHaveURL(/\/$/);
  expect(
    await page.evaluate(() =>
      globalThis.sessionStorage.getItem("simcare.auth.token"),
    ),
  ).toBeNull();
});
