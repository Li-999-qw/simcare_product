import { beforeEach, expect, it, vi } from "vitest";
import { caseApi } from "../../src/features/cases/case-api";
import { generateLab } from "../../src/features/reports/generate-lab";
vi.mock("../../src/features/cases/case-api", () => ({ caseApi: vi.fn() }));
const rows = [
  { name: "测试项目", code: "TEST", result: "1", unit: "", reference: "0–2" },
];
beforeEach(() => vi.resetAllMocks());
it("retries twice then succeeds, including malformed results", async () => {
  caseApi
    .mockRejectedValueOnce(new Error("服务错误"))
    .mockResolvedValueOnce([])
    .mockResolvedValueOnce(rows);
  const progress = vi.fn();
  await expect(
    generateLab(
      { description: "检验" },
      new AbortController().signal,
      progress,
    ),
  ).resolves.toEqual(rows);
  expect(caseApi).toHaveBeenCalledTimes(3);
  expect(progress.mock.calls).toEqual([[1], [2]]);
});
it("stops after three failures and uses the requested message", async () => {
  caseApi.mockRejectedValue(new Error("服务错误"));
  await expect(generateLab({}, new AbortController().signal)).rejects.toThrow(
    "AI生成失败，请重试。",
  );
  expect(caseApi).toHaveBeenCalledTimes(3);
});
it("does not retry after cancellation", async () => {
  const controller = new AbortController();
  caseApi.mockImplementation(async () => {
    controller.abort();
    throw new Error("已取消");
  });
  await expect(generateLab({}, controller.signal)).rejects.toThrow("已取消");
  expect(caseApi).toHaveBeenCalledTimes(1);
});
it("does not retry a successful request", async () => {
  caseApi.mockResolvedValue(rows);
  await expect(generateLab({}, new AbortController().signal)).resolves.toEqual(
    rows,
  );
  expect(caseApi).toHaveBeenCalledTimes(1);
});
