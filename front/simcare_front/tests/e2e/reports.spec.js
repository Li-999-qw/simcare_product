import { URL } from "node:url";
import { test, expect } from "@playwright/test";
import { Buffer } from "node:buffer";
import { mkdir, writeFile, copyFile } from "node:fs/promises";
const png =
  "iVBORw0KGgoAAAANSUhEUgAAACAAAAAgCAIAAAD8GO2jAAAAKUlEQVR4nO3NMQEAAAjDMED5pGMCvlRA00nqs3m9AwAAAAAAAAAAgMMWvj0BwDVKG0sAAAAASUVORK5CYII=";
test("scene reports open in independent pages, return to correct scene and persist in case payload", async ({
  page,
  context,
}, info) => {
  await page.setViewportSize({ width: 1536, height: 960 });
  let saved;
  let aiAttempts = 0;
  const assets = new Map();
  const draft = {
    version: 0,
    info: {
      name: "报告流程验证",
      diagnosis: "肺炎",
      keywords: "发热,细菌感染",
      subject: "内科",
      type: "INTERNAL",
      objectives: "教学目标",
      overview: "病例简介",
      duration: 30,
    },
    patient: { name: "模拟患者", gender: 1, age: 45, complaint: "胸痛" },
    scenes: ["接诊", "介入治疗"].map((name) => ({
      name,
      status: "病情",
      reports: [],
    })),
    scores: [
      {
        dimension: "问诊",
        name: "评分",
        detail: "要点",
        value: "100",
        stage: 1,
      },
    ],
    bodyValues: [],
  };
  await context.addInitScript(() =>
    window.sessionStorage.setItem("simcare.auth.token", "report-test"),
  );
  await context.route("**/api/v1/**", async (route) => {
    const path = new URL(route.request().url()).pathname;
    let data = null;
    if (path.endsWith("/lab-items/generate")) {
      expect(route.request().postDataJSON()).toEqual({
        description: "生成血常规教学模拟项目",
        gender: 1,
        age: 45,
        diagnosis: "肺炎",
        keywords: "发热,细菌感染",
        reportName: "血常规",
      });
      if (++aiAttempts <= 5)
        return route.fulfill({
          status: 503,
          json: { message: "AI 服务暂时不可用，请重试" },
        });
      return route.fulfill({
        json: {
          data: [
            {
              name: "白细胞",
              code: "WBC",
              result: "7",
              unit: "10^9/L",
              reference: "3.5–9.5",
            },
            {
              name: "红细胞",
              code: "RBC",
              result: "4.6",
              unit: "10^12/L",
              reference: "4.3–5.8",
            },
          ],
        },
      });
    }
    if (path.endsWith("/auth/me"))
      data = { id: "1", permissionId: 200, nickName: "测试教师" };
    else if (path.endsWith("/cases/metadata"))
      data = { dimensions: [{ id: "1", name: "问诊" }], bodyItems: [] };
    else if (path.endsWith("/cases/1") && route.request().method() === "PUT") {
      saved = route.request().postDataJSON();
      data = saved;
    } else if (path.endsWith("/cases/1")) data = draft;
    else if (path.endsWith("/cases"))
      data = {
        items: [],
        total: 0,
        stats: { total: 0, published: 0, unpublished: 0 },
      };
    else if (path.endsWith("/report-media")) {
      const file = route.request().postDataJSON();
      data = "image-" + assets.size;
      assets.set(
        data,
        "data:" +
          (file.name.endsWith(".dcm") ? "application/dicom" : "image/png") +
          ";base64," +
          file.content,
      );
    } else if (path.includes("/report-media/"))
      data = assets.get(path.split("/").at(-1));
    await route.fulfill({ json: { code: "OK", data } });
  });
  await page.goto("/teacher/case-library/1");
  await page.getByRole("button", { name: "3 场景设计" }).click();
  await expect(
    page.getByRole("heading", { name: "本场景检查与检验" }),
  ).toBeVisible();
  const pending = page.waitForEvent("popup");
  await page.getByRole("button", { name: "＋ 添加检查报告" }).click();
  const report = await pending;
  const form = report.frameLocator('iframe[title="报告配置与预览"]');
  await form.locator('[data-key="title"]').fill("胸部CT检查报告");
  await form.locator('[data-key="exam"]').fill("胸部CT平扫");
  await expect(form.locator('[data-key="number"]')).toHaveValue("HX8763876373");
  await expect(form.locator('[data-key="operator"]')).toHaveValue("王老师");
  await form.locator("#preview").evaluate((frame) => {
    window.originalPreviewDocument = frame.contentDocument;
  });
  await form.locator('[data-key="findings"]').fill("持续更新预览");
  expect(
    await form
      .locator("#preview")
      .evaluate(
        (frame) => frame.contentDocument === window.originalPreviewDocument,
      ),
  ).toBe(true);
  await form.locator('[data-key="conclusion"]').fill("双肺影像教学示例");
  await expect(form.locator('[data-key="name"]')).toHaveValue("模拟患者");
  await form.locator("#file").setInputFiles({
    name: "关键影像.png",
    mimeType: "image/png",
    buffer: Buffer.from(png, "base64"),
  });
  await form.getByRole("button", { name: "＋ 添加序列" }).click();
  const folder = info.outputPath("series");
  await mkdir(folder, { recursive: true });
  await writeFile(folder + "/001.png", Buffer.from(png, "base64"));
  await copyFile("tests/fixtures/report-synthetic.dcm", folder + "/002.dcm");
  await form.locator("#seriesRows input[type=file]").setInputFiles(folder);
  await form.getByRole("textbox", { name: "序列名称" }).fill("胸部轴位");
  await report.screenshot({
    path: info.outputPath("check-report.png"),
    fullPage: true,
  });
  // Switching stages while editing must not change the report's destination.
  await page
    .locator(".scene-nav")
    .getByRole("button", { name: /介入治疗/ })
    .click();
  const closed = report.waitForEvent("close");
  await report.getByRole("button", { name: "保存报告并返回案例" }).click();
  await closed;
  await expect(page.locator(".scene-reports")).not.toContainText(
    "胸部CT检查报告",
  );
  await page
    .locator(".scene-nav")
    .getByRole("button", { name: /接诊/ })
    .click();
  await expect(page.locator(".scene-reports")).toContainText("胸部CT检查报告");
  const pageCount = context.pages().length;
  await page.getByRole("button", { name: "预览", exact: true }).click();
  await expect(page.getByRole("dialog", { name: "报告预览" })).toBeVisible();
  await expect(
    page
      .frameLocator('iframe[title="报告正文"]')
      .getByRole("heading", { name: "胸部CT检查报告" }),
  ).toBeVisible();
  expect(context.pages().length).toBe(pageCount);
  await expect
    .poll(() =>
      page.locator(".report-paper").evaluate((frame) => {
        const paper = frame.getBoundingClientRect(),
          box = frame.parentElement.getBoundingClientRect();
        return (
          paper.height <= box.height &&
          paper.width <= box.width &&
          paper.bottom <= box.bottom
        );
      }),
    )
    .toBe(true);
  await page.screenshot({ path: info.outputPath("report-preview-fit.png") });
  expect(
    await page
      .locator(".report-actions")
      .first()
      .evaluate((el) =>
        [...el.childNodes]
          .filter((n) => n.nodeType === 3)
          .map((n) => n.textContent)
          .join("")
          .trim(),
      ),
  ).toBe("");
  const pp = page.waitForEvent("popup");
  await page
    .frameLocator('iframe[title="报告正文"]')
    .getByRole("button", { name: "PACS阅片" })
    .click();
  const pacs = await pp;
  const viewer = pacs.frameLocator("iframe");
  await expect(viewer.locator("#imageName")).toContainText("001.png");
  await viewer.getByRole("button", { name: "›", exact: true }).click();
  await expect(viewer.locator("#imageName")).toContainText("002.dcm");
  await pacs.screenshot({ path: info.outputPath("pacs.png") });
  await pacs.close();
  await page.mouse.click(8, 8);
  await expect(page.getByRole("dialog", { name: "报告预览" })).toHaveCount(0);
  await page.getByRole("button", { name: /检验报告 0/ }).click();
  const lp = page.waitForEvent("popup");
  await page.getByRole("button", { name: "＋ 添加检验报告" }).click();
  const lab = await lp;
  const lf = lab.frameLocator('iframe[title="报告配置与预览"]');
  await expect(lf.locator('[data-key="sampleId"]')).toHaveValue(/^[0-9]{14}$/);
  const sampleId = await lf.locator('[data-key="sampleId"]').inputValue();
  const labPreview = lf.frameLocator('iframe[title="报告预览"]');
  await expect(labPreview.locator(".meta")).toContainText(sampleId);
  await lf.locator('[data-key="sampleId"]').fill("s12928jk5678");
  await expect(labPreview.locator(".meta")).toContainText(
    "标本编号：s12928jk5678",
  );
  await expect(lf.locator('[data-key="subtitle"]')).toHaveCount(0);
  await lf.locator('[data-key="title"]').fill("血常规");
  await expect(labPreview.locator(".sign")).not.toContainText(/\dT\d/);
  await expect(labPreview.locator("header h1")).toHaveCSS(
    "text-align",
    "center",
  );
  await expect(labPreview.locator(".meta span")).toHaveText([
    /姓名/,
    /性别/,
    /年龄/,
    /门诊号/,
    /科室/,
    /临床诊断/,
    /标本类型/,
    /标本编号/,
    /检查日期/,
  ]);
  await lf.getByRole("button", { name: "＋ 添加项目" }).click();
  await lf.locator("[data-cell=name]").fill("白细胞");
  await lf.locator("[data-cell=result]").fill("8.2");
  await lf.locator("[data-cell=unit]").fill("10^9/L");
  await lf.locator("[data-cell=reference]").fill("3.5–9.5");
  await lf.getByRole("button", { name: "✦ AI 生成" }).click();
  await lf.locator("#lab-ai-description").fill("生成血常规教学模拟项目");
  await lf.getByRole("button", { name: "生成并添加" }).click();
  await expect(lf.locator("#lab-ai-error")).toContainText(
    "AI生成失败，请重试。",
  );
  await expect(lf.locator("[data-cell=name]")).toHaveCount(1);
  await expect(lf.locator("#lab-ai-description")).toHaveValue(
    "生成血常规教学模拟项目",
  );
  await lf.getByRole("button", { name: "生成并添加" }).click();
  await expect(lf.locator("[data-cell=name]")).toHaveCount(2);
  await expect(lf.locator("[data-cell=result]").first()).toHaveValue("8.2");
  await expect(lf.locator("[data-cell=name]").last()).toHaveValue("红细胞");
  await expect(lf.locator("#status")).toContainText("跳过 1 个同名项目");
  await lab.screenshot({
    path: info.outputPath("test-report.png"),
    fullPage: true,
  });
  const lc = lab.waitForEvent("close");
  await lab.getByRole("button", { name: "保存报告并返回案例" }).click();
  await lc;
  await page.getByRole("button", { name: "预览", exact: true }).click();
  await expect(
    page.frameLocator('iframe[title="报告正文"]').locator(".meta"),
  ).toContainText("标本编号：s12928jk5678");
  await page.mouse.click(8, 8);
  await page.screenshot({
    path: info.outputPath("scene-reports.png"),
    fullPage: true,
  });
  await page.getByRole("button", { name: "5 确认保存" }).click();
  await page.getByRole("button", { name: "▣ 保存案例" }).click();
  await page.getByRole("dialog").getByRole("button", { name: "确认" }).click();
  await expect.poll(() => saved?.scenes[0].reports.length).toBe(2);
  expect(saved.scenes[1].reports).toHaveLength(0);
  expect(saved.scenes[0].reports[0].images[0].key).toBeTruthy();
  expect(saved.scenes[0].reports[0].series[0].files).toHaveLength(2);
  expect(saved.scenes[0].reports[1].rows[0].result).toBe("8.2");
  expect(saved.scenes[0].reports[1].sampleId).toBe("s12928jk5678");
});
