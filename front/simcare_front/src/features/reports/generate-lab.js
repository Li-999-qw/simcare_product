import { caseApi } from "../cases/case-api";

export async function generateLab(body, signal, onRetry = () => {}) {
  for (let attempt = 0; attempt < 3; attempt++) {
    if (signal.aborted) throw new Error("已取消生成");
    try {
      const rows = await caseApi("/lab-items/generate", {
        body,
        signal,
        timeoutMs: 55000,
      });
      const limits = {
        name: 200,
        code: 64,
        result: 500,
        unit: 64,
        reference: 200,
      };
      if (
        !Array.isArray(rows) ||
        !rows.length ||
        rows.length > 50 ||
        rows.some(
          (row) =>
            !row ||
            Object.entries(limits).some(
              ([key, max]) =>
                typeof row[key] !== "string" || row[key].length > max,
            ) ||
            !row.name.trim() ||
            !row.result.trim(),
        )
      )
        throw new Error("生成格式错误");
      if (signal.aborted) throw new Error("已取消生成");
      return rows;
    } catch (error) {
      if (signal.aborted) throw error;
      if (attempt < 2) onRetry(attempt + 1);
    }
  }
  throw new Error("AI生成失败，请重试。");
}
