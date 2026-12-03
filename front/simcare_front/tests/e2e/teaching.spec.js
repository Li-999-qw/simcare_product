import { Buffer } from "node:buffer";
import { URL } from "node:url";
import { test, expect } from "@playwright/test";
test("teacher dashboard, icon library, upload, student search and membership", async ({
  page,
}) => {
  const groups = [];
  const students = [
    {
      id: "11",
      nickName: "张同学",
      username: "student11",
      studyId: "2024001",
      major: "临床医学",
      joined: false,
    },
    {
      id: "12",
      nickName: "李同学",
      username: "student12",
      studyId: "2024002",
      major: "护理学",
      joined: true,
    },
  ];
  let groupBody, search;
  await page.route("**/api/v1/**", async (route) => {
    const url = new URL(route.request().url());
    const path = url.pathname,
      method = route.request().method();
    let data = null;
    if (path.endsWith("/captcha"))
      data = {
        captchaId: "test",
        image:
          "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+a7l8AAAAASUVORK5CYII=",
      };
    else if (path.endsWith("/login"))
      data = {
        token: "test-token",
        user: { id: "1", nickName: "测试教师", permissionId: 200 },
      };
    else if (path.endsWith("/stats"))
      data = {
        groups: groups.length,
        students: students.filter((s) => s.joined).length,
      };
    else if (path.endsWith("/students")) {
      search = url.searchParams;
      const items =
        search.get("membersOnly") === "true"
          ? students.filter((s) => s.joined)
          : students;
      data = { items, total: items.length, page: 1, size: 8 };
    } else if (path.endsWith("/members")) {
      for (const id of route.request().postDataJSON().studentIds)
        students.find((s) => s.id === id).joined = true;
    } else if (path.endsWith("/teaching-groups") && method === "POST") {
      groupBody = route.request().postDataJSON();
      data = {
        id: "101",
        ...groupBody,
        teacherName: "测试教师",
        createdAt: "2026-11-05T08:00:00Z",
        studentCount: 1,
      };
      groups.push(data);
    } else if (path.endsWith("/teaching-groups")) {
      const number = Number(url.searchParams.get("page"));
      data = {
        items: groups.slice((number - 1) * 5, number * 5),
        total: groups.length,
        page: number,
        size: 5,
      };
    } else if (path.endsWith("/101") && method === "PUT") {
      data = Object.assign(
        groups.find((group) => group.id === "101"),
        route.request().postDataJSON(),
      );
    } else if (path.endsWith("/101"))
      data = {
        ...groups[0],
        studentCount: students.filter((s) => s.joined).length,
      };
    await route.fulfill({ status: 200, json: { code: "OK", data } });
  });
  await page.goto("/");
  await page.getByLabel("用户名", { exact: true }).fill("teacher");
  await page.getByLabel("密码", { exact: true }).fill("password123");
  await page.getByLabel("验证码", { exact: true }).fill("1234");
  await page.getByRole("button", { name: "登 录", exact: true }).click();
  await expect(page).toHaveURL(/teacher\/cases/);
  await expect(
    page.getByRole("heading", { name: "我的教学组", exact: true }),
  ).toBeVisible();
  await page.getByRole("button", { name: "＋ 创建教学组" }).first().click();
  const editor = page.getByRole("dialog", { name: "创建教学组" });
  await expect(editor.locator(".icon-library button")).toHaveCount(12);
  await editor.getByLabel("教学组名称").fill("心血管临床教学组");
  await editor.getByRole("button", { name: "心脏", exact: true }).click();
  await editor.locator("input[type=file]").setInputFiles({
    name: "icon.png",
    mimeType: "image/png",
    buffer: Buffer.from(
      "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+a7l8AAAAASUVORK5CYII=",
      "base64",
    ),
  });
  await expect(editor.locator(".icon-preview img")).toHaveAttribute(
    "src",
    /^data:image\/png;base64,/,
  );
  await editor.getByRole("button", { name: "图标库", exact: true }).click();
  await editor.getByRole("button", { name: "心脏", exact: true }).click();
  await editor.getByLabel("备注").fill("教学组测试");
  await editor.getByRole("button", { name: "创建教学组", exact: true }).click();
  await expect(editor).not.toBeVisible();
  expect(groupBody.iconKey).toBe("heart");
  expect(groupBody.iconImage).toBeNull();
  await page.getByRole("button", { name: "＋ 添加学员" }).click();
  const picker = page.getByRole("dialog", { name: "添加学生" });
  await expect(picker.getByText("已加入", { exact: true })).toHaveCount(1);
  await expect(picker.getByLabel("选择李同学")).toBeDisabled();
  await picker.getByLabel("姓名", { exact: true }).fill("张");
  await picker.getByLabel("专业", { exact: true }).fill("临床");
  await picker.getByRole("button", { name: "查询", exact: true }).click();
  await expect.poll(() => search.get("name")).toBe("张");
  expect(search.get("major")).toBe("临床");
  await picker.getByRole("button", { name: "加入张同学", exact: true }).click();
  await expect(picker.getByText("已加入", { exact: true })).toHaveCount(2);
  await page.keyboard.press("Escape");
  await expect(picker).not.toBeVisible();
  await page.setViewportSize({ width: 1590, height: 990 });
  const dimensions = await page
    .locator(".teaching-shell")
    .evaluate((shell) => ({
      rowHeight: shell.querySelector("tbody tr").getBoundingClientRect().height,
      checkboxHeight: shell.querySelector("thead input").getBoundingClientRect()
        .height,
      overflow: document.documentElement.scrollHeight > window.innerHeight,
    }));
  expect(dimensions.rowHeight).toBeLessThanOrEqual(44);
  expect(dimensions.checkboxHeight).toBe(18);
  expect(dimensions.overflow).toBe(false);
  await page.screenshot({
    path: "test-results/reference-dashboard.png",
    fullPage: true,
  });
  await page.getByRole("button", { name: "移出", exact: true }).first().click();
  const removeDialog = page.getByRole("dialog", {
    name: "移出学员",
    exact: true,
  });
  await expect(removeDialog.getByText("张同学", { exact: true })).toBeVisible();
  await page.screenshot({ path: "test-results/remove-student-dialog.png" });
  await removeDialog.getByRole("button", { name: "暂不移出" }).click();
  await expect(removeDialog).not.toBeVisible();
  await page.getByRole("button", { name: "删除教学组", exact: true }).click();
  await expect(page.getByRole("dialog", { name: "删除教学组" })).toBeVisible();
  await page.keyboard.press("Escape");
  await expect(page.getByRole("dialog")).not.toBeVisible();
  await page.setViewportSize({ width: 390, height: 844 });
  expect(
    await page.evaluate(
      () => document.documentElement.scrollWidth <= window.innerWidth,
    ),
  ).toBeTruthy();
  await page.setViewportSize({ width: 1590, height: 990 });
  for (let i = 0; i < 5; i++)
    groups.unshift({ ...groups[0], id: String(i), name: "其他教学组" + i });
  await page.getByRole("button", { name: "搜索教学组", exact: true }).click();
  await page.getByRole("button", { name: "第2页", exact: true }).click();
  await expect(page.locator(".group-description h2")).toHaveText(
    "心血管临床教学组",
  );
  await page.getByRole("button", { name: /编辑资料/ }).click();
  await page.getByRole("dialog").getByLabel("教学组名称").fill("二页编辑验证");
  await page.getByRole("button", { name: "保存修改", exact: true }).click();
  await expect(page.locator(".group-description h2")).toHaveText(
    "二页编辑验证",
  );
  await expect(
    page.getByRole("button", { name: "第2页", exact: true }),
  ).toHaveAttribute("aria-current", "page");
  const listRequest = page.waitForRequest(
    (req) =>
      req.url().includes("/students?") && !req.url().includes("membersOnly"),
  );
  await page.getByRole("button", { name: "＋ 添加学员" }).click();
  expect((await listRequest).url()).toContain("/teaching-groups/101/students?");
});
