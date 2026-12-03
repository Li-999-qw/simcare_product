import { URL } from "node:url";
import { test, expect } from "@playwright/test";
test("管理员登录进入审核页，处理申请后刷新列表", async ({ page }) => {
  await page.setViewportSize({ width: 1568, height: 1003 });
  const applicant = {
    id: "27",
    name: "陈思远",
    username: "chensy",
    staff: "T02618",
    created: "2026-11-06T01:32:00Z",
  };
  let approved = false;
  await page.route("**/api/v1/**", async (route) => {
    const url = new URL(route.request().url());
    let data;
    if (url.pathname.endsWith("/captcha"))
      data = {
        captchaId: "test",
        image:
          "data:image/gif;base64,R0lGODlhAQABAIAAAAAAAP///ywAAAAAAQABAAACAUwAOw==",
      };
    else if (url.pathname.endsWith("/login"))
      data = { token: "test", user: { permissionId: 300, nickName: "管理员" } };
    else if (url.pathname.endsWith("/27/APPROVED")) {
      approved = true;
      data = null;
    } else {
      const items =
        url.searchParams.get("status") === (approved ? "APPROVED" : "PENDING")
          ? [applicant]
          : [];
      data = { pending: approved ? 0 : 1, total: items.length, items };
    }
    await route.fulfill({ json: { code: "OK", data } });
  });
  await page.goto("/");
  await page.getByLabel("用户名", { exact: true }).fill("admin");
  await page.getByLabel("密码", { exact: true }).fill("testpassword");
  await page.getByLabel("验证码", { exact: true }).fill("1234");
  await page.getByRole("button", { name: "登 录", exact: true }).click();
  await expect(page).toHaveURL(/admin\/reviews/);
  await expect(page.locator(".identity")).toContainText("陈思远");
  const panels = await page
    .locator(".panels section")
    .evaluateAll((nodes) =>
      nodes.map((node) => node.getBoundingClientRect().width),
    );
  expect(panels[0] / panels[1]).toBeCloseTo(761 / 530, 1);
  await page.getByRole("button", { name: "✓ 通过" }).click();
  await expect(page.locator(".detail")).toContainText("暂无申请详情");
  await page.getByRole("button", { name: "已通过", exact: true }).click();
  await expect(page.locator(".identity")).toContainText("陈思远");
  const account = {
    ...applicant,
    studyId: "T02618",
    createdAt: "2026-11-06T01:32:00Z",
    roleId: 200,
  };
  await page.route("**/api/v1/admin/accounts**", async (route) => {
    const detail = new URL(route.request().url()).pathname.endsWith("/27");
    await route.fulfill({
      json: {
        code: "OK",
        data: detail
          ? account
          : {
              items: [account],
              total: 1,
              stats: { students: 0, teachers: 1, total: 1 },
            },
      },
    });
  });
  await page.getByRole("link", { name: /账号管理/ }).click();
  await expect(page).toHaveURL(/admin\/accounts/);
  await expect(
    page.getByRole("cell", { name: "2026-11-06 09:32" }),
  ).toBeVisible();
  await page.getByRole("button", { name: /修改/ }).click();
  const editor = page.getByRole("dialog", { name: "修改账号信息" });
  await expect(editor.getByLabel("用户名")).toHaveAttribute("readonly", "");
  await editor.getByRole("switch").check();
  await expect(editor.getByLabel("新密码", { exact: true })).toBeVisible();
  await editor.getByRole("button", { name: "显示新密码" }).click();
  await expect(editor.getByLabel("新密码", { exact: true })).toHaveAttribute(
    "type",
    "text",
  );
  await expect(editor.getByLabel("确认密码", { exact: true })).toHaveAttribute(
    "type",
    "password",
  );
  await editor.getByRole("button", { name: "取消" }).click();
  await page.getByRole("button", { name: "删除", exact: true }).click();
  const confirmation = page.getByRole("dialog", { name: "删除账号" });
  await expect(confirmation).toContainText("陈思远");
  await confirmation.getByRole("button", { name: "取消" }).click();
  await page.getByRole("link", { name: /注册审核/ }).click();
  await expect(page).toHaveURL(/admin\/reviews/);
});
