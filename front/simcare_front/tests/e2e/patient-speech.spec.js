import { test, expect } from "@playwright/test";
import { Buffer } from "node:buffer";

test("patient voice layout, automatic playback and mute", async ({ page }) => {
  const wav = Buffer.alloc(44 + 16000 * 2 * 2);
  wav.write("RIFF", 0); wav.writeUInt32LE(wav.length - 8, 4); wav.write("WAVEfmt ", 8);
  wav.writeUInt32LE(16, 16); wav.writeUInt16LE(1, 20); wav.writeUInt16LE(1, 22);
  wav.writeUInt32LE(16000, 24); wav.writeUInt32LE(32000, 28); wav.writeUInt16LE(2, 32);
  wav.writeUInt16LE(16, 34); wav.write("data", 36); wav.writeUInt32LE(wav.length - 44, 40);
  const draft = {
    info: { name: "问诊练习", overview: "模拟病例", cover: "" },
    patient: { name: "模拟患者", age: 58, gender: 1, photo: "", profession: "教师", maritalStatus: "已婚" },
    scenes: [{ name: "接诊", opening: "医生，我最近有些不舒服，想来检查一下。", reports: [] }],
    scores: [], bodyValues: [],
  };
  let speechCalls = 0;
  await page.addInitScript(() => window.sessionStorage.setItem("simcare.auth.token", "test-session"));
  await page.route("**/api/v1/**", async (route) => {
    const path = new globalThis.URL(route.request().url()).pathname;
    let data;
    if (path.endsWith("/auth/me")) data = { id: "1", permissionId: 200 };
    else if (path.endsWith("/metadata")) data = { bodyItems: [], dimensions: [] };
    else if (path.endsWith("/speech")) { speechCalls++; data = { audio: wav.toString("base64") }; }
    else if (path.endsWith("/conversation")) data = "大概有两天了。";
    else data = draft;
    await route.fulfill({ json: { code: "OK", data } });
  });
  await page.setViewportSize({ width: 1440, height: 1000 });
  await page.goto("/teacher/case-library/1?preview=1");
  await page.getByRole("button", { name: "开始接诊" }).click();
  await expect(page.locator(".patient-voice-bar.playing")).toBeVisible();
  await expect(page.locator(".patient-message__avatar")).toBeVisible();
  await page.screenshot({ path: "test-results/patient-voice-layout.png", fullPage: true });
  await page.getByRole("button", { name: "关闭语音" }).click();
  await expect(page.locator(".patient-voice-bar")).toBeDisabled();
  const previous = speechCalls;
  await page.getByRole("textbox", { name: "问诊内容" }).fill("持续多久了？");
  await page.getByRole("button", { name: "发送", exact: true }).click();
  await expect(page.getByText("大概有两天了。")).toBeVisible();
  expect(speechCalls).toBe(previous);
});
