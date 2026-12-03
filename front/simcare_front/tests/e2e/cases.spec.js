import { Buffer } from "node:buffer";
import { URL } from "node:url";
import { test, expect } from "@playwright/test";
const draft = {
  version: 0,
  info: {
    name: "急性胸痛诊疗案例",
    subject: "心血管内科",
    type: "INTERNAL",
    diagnosis: "胸痛",
    keywords: "胸痛",
    objectives: "病史采集与诊断",
    overview: "模拟临床教学案例",
    duration: 35,
    cover: "",
  },
  patient: {
    name: "模拟患者",
    age: 58,
    gender: 1,
    height: "170",
    weight: "65",
    nationality: "汉族",
    profession: "职员",
    maritalStatus: "已婚",
    residence: "成都",
    photo: "",
    complaint: "持续胸痛1小时",
    background: "模拟背景",
    information: "",
    illnessHistory: "现病史",
    pastHistory: "既往史",
    personalHistory: "",
    familyHistory: "",
    allergyHistory: "",
  },
  scenes: ["接诊", "介入治疗", "病房查房", "出院日"].map((name) => ({
    name,
    image: "",
    status: "模拟病情",
    opening: "",
    teaching: "",
  })),
  scores: [],
  bodyValues: [],
};
const score = {
  dimension: "问诊",
  name: "主诉采集",
  value: "100",
  stage: 1,
  detail: "记录主诉",
  full: "完整记录",
  partial: "部分记录",
  zero: "未记录",
};
test("teacher case authoring, imports, body defaults and list", async ({
  page,
}) => {
  await page.setViewportSize({ width: 1536, height: 864 });
  let saved = null,
    deleted = false;
  await page.route("**/api/v1/**", async (route) => {
    const url = new URL(route.request().url()),
      p = url.pathname,
      m = route.request().method();
    let data = null;
    if (p.endsWith("/captcha"))
      data = {
        captchaId: "test",
        image:
          "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+a7l8AAAAASUVORK5CYII=",
      };
    else if (p.endsWith("/login"))
      data = {
        token: "test",
        user: { id: "1", nickName: "测试教师", permissionId: 200 },
      };
    else if (p.endsWith("/teaching-groups/stats"))
      data = { groups: 0, students: 0 };
    else if (p.endsWith("/teaching-groups")) data = { items: [], total: 0 };
    else if (p.endsWith("/cases/metadata"))
      data = {
        dimensions: [
          "问诊",
          "查体",
          "辅助检查",
          "诊断与鉴别",
          "用药与处置",
          "沟通记录交接",
          "患者安全",
        ].map((name, index) => ({ id: String(index + 1), name })),
        bodyItems: [
          {
            id: "10",
            categoryId: "1",
            category: "一般情况",
            section: "意识与精神",
            name: "意识状态",
            defaultValue: "清醒",
          },
        ],
      };
    else if (p.endsWith("/cases/import/word")) data = draft;
    else if (p.endsWith("/cases/import/scores"))
      data = [
        { ...score, stage: 0, targetStage: "接诊", safetyCritical: true },
      ];
    else if (p.endsWith("/cases") && m === "POST") {
      saved = route.request().postDataJSON();
      data = { id: "99", version: 0 };
    } else if (p.endsWith("/cases/99") && m === "DELETE") deleted = true;
    else if (p.endsWith("/cases/99")) data = saved;
    else if (p.endsWith("/cases"))
      data = {
        items:
          saved && !deleted
            ? [
                {
                  id: "99",
                  name: saved.info.name,
                  overview: saved.info.overview,
                  cover: "",
                  published: 0,
                  version: 0,
                  createdAt: "2026-11-12T06:00:00Z",
                  updatedAt: "2026-11-12T06:00:00Z",
                },
              ]
            : [],
        total: saved && !deleted ? 1 : 0,
        stats: {
          total: saved && !deleted ? 1 : 0,
          published: 0,
          unpublished: saved && !deleted ? 1 : 0,
        },
      };
    await route.fulfill({ status: 200, json: { code: "OK", data } });
  });
  await page.goto("/");
  await page.getByLabel("用户名", { exact: true }).fill("teacher");
  await page.getByLabel("密码", { exact: true }).fill("password123");
  await page.getByLabel("验证码", { exact: true }).fill("1234");
  await page.getByRole("button", { name: "登 录", exact: true }).click();
  await page.getByRole("link", { name: "案例管理" }).click();
  await expect(
    page.getByRole("heading", { name: "案例管理", exact: true }),
  ).toBeVisible();
  await page.getByRole("button", { name: "新建案例" }).click();
  await expect(
    page.getByRole("heading", { name: "编写教学案例" }),
  ).toBeVisible();
  await page.locator('input[accept=".docx"]').setInputFiles({
    name: "case.docx",
    mimeType:
      "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    buffer: Buffer.from("mock"),
  });
  await page.getByRole("button", { name: "确认导入草稿" }).click();
  await expect(page.getByLabel("案例名称")).toHaveValue(draft.info.name);
  await page.screenshot({
    path: "test-results/case-step-1.png",
    fullPage: true,
  });
  await page.getByRole("button", { name: "下一步 →" }).click();
  await page.getByText("生命体征与体格检查", { exact: true }).click();
  await expect(page.getByLabel("意识状态")).toHaveValue("清醒");
  await page.getByLabel("意识状态").fill("嗜睡");
  await page.screenshot({
    path: "test-results/case-step-2.png",
    fullPage: true,
  });
  await page.getByRole("button", { name: "下一步 →" }).click();
  await expect(page.getByLabel("阶段名称")).toHaveValue("接诊");
  await expect(page.locator(".scene-editor-grid > section > h3")).toHaveText([
    "场景",
    "对话与教学",
    "阶段设定",
  ]);
  await expect(
    page.locator(".scene-visual").getByLabel("阶段名称"),
  ).toBeVisible();
  await expect(page.locator(".author-stepper")).not.toContainText("✓");
  await expect(page.locator(".scene-nav")).not.toContainText("✓");
  await expect(page.getByText("不展示给学生")).toHaveCount(0);
  await expect(
    page.getByText("PNG / JPEG · 5MB以内 · 最大4096像素"),
  ).toHaveCount(0);
  const condition = await page.getByLabel("本阶段患者病情").boundingBox();
  const teaching = await page.getByLabel("教学参考").boundingBox();
  expect(
    Math.abs(condition.y + condition.height - teaching.y - teaching.height),
  ).toBeLessThan(2);
  await page.locator('.scene-editor-grid input[type="file"]').setInputFiles({
    name: "large.png",
    mimeType: "image/png",
    buffer: Buffer.alloc(5 * 1024 * 1024 + 1),
  });
  await expect(
    page.getByRole("dialog", { name: "图片上传提示" }),
  ).toContainText("5MB");
  await page.getByRole("button", { name: "我知道了" }).click();
  const wideImage = await page.evaluate(() => {
    const canvas = document.createElement("canvas");
    canvas.width = 4097;
    canvas.height = 1;
    return canvas.toDataURL("image/png").split(",")[1];
  });
  await page.locator('.scene-editor-grid input[type="file"]').setInputFiles({
    name: "wide.png",
    mimeType: "image/png",
    buffer: Buffer.from(wideImage, "base64"),
  });
  await expect(
    page.getByRole("dialog", { name: "图片上传提示" }),
  ).toContainText("4096");
  await page.getByRole("button", { name: "我知道了" }).click();
  await expect(page.locator(".scene-nav .case-nav-icon").first()).toBeVisible();
  await expect
    .poll(() =>
      page
        .locator(".scene-nav .case-nav-icon")
        .first()
        .evaluate((img) => img.complete && img.naturalWidth > 0),
    )
    .toBe(true);
  await page.screenshot({
    path: "test-results/case-step-3.png",
    fullPage: true,
  });
  await page.getByRole("button", { name: "下一步 →" }).click();
  await page.locator('input[accept=".xlsx"]').setInputFiles({
    name: "scores.xlsx",
    mimeType:
      "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    buffer: Buffer.from("mock"),
  });
  await page.getByRole("button", { name: "确认导入草稿" }).click();
  await expect(page.getByText("主诉采集", { exact: true })).toBeVisible();
  await page.getByRole("button", { name: "编辑", exact: true }).click();
  await page.getByLabel("满分 *", { exact: true }).fill("99");
  await page.getByRole("button", { name: "下一步 →" }).click();
  await expect(page.getByRole("alert")).toContainText("100分");
  await page.getByLabel("满分 *", { exact: true }).fill("100");
  await page.screenshot({
    path: "test-results/case-step-4.png",
    fullPage: true,
  });
  await page.getByRole("button", { name: "下一步 →" }).click();
  await page.screenshot({
    path: "test-results/case-step-5.png",
    fullPage: true,
  });
  await page.getByRole("button", { name: "保存案例" }).click();
  await page.getByRole("button", { name: "确认保存", exact: true }).click();
  await expect(page).toHaveURL(/case-library$/);
  expect(saved.bodyValues).toEqual([{ itemId: "10", value: "嗜睡" }]);
  expect(saved.scores[0].value).toBe("100");
  expect(saved.scenes).toHaveLength(4);
  await expect(page.getByText(draft.info.name, { exact: true })).toBeVisible();
  await page.screenshot({ path: "test-results/case-list.png", fullPage: true });
  await page.getByRole("button", { name: "预览" }).click();
  await expect(
    page.getByRole("button", { name: "开始接诊" }),
  ).toBeVisible();
  await expect(page.getByRole("button", { name: "保存案例" })).toHaveCount(0);
  await page.getByRole("button", { name: "开始接诊" }).click();
  await page.getByRole("link", { name: "返回案例列表" }).click();
  await page.getByRole("button", { name: "删除", exact: false }).click();
  await page.getByRole("button", { name: "确认删除" }).click();
  await expect(
    page.getByText("暂无案例，点击“新建案例”开始编写"),
  ).toBeVisible();
  await page.getByRole("button", { name: "新建案例" }).click();
  await page.setViewportSize({ width: 390, height: 844 });
  await expect(page.getByLabel("案例名称")).toBeVisible();
  expect(
    await page.evaluate(
      () => document.documentElement.scrollWidth <= window.innerWidth,
    ),
  ).toBe(true);
});
