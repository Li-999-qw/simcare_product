import { expect, it } from "vitest";
import { prepareReport } from "../../src/features/reports/report-api";

it("preserves database identifiers when editing reports and nested rows", async () => {
  const report = await prepareReport("test", {
    id: "9007199254740993",
    title: "检验",
    rows: [{ id: "9007199254740994", name: "WBC", result: "9.2" }],
  });
  expect(report.id).toBe("9007199254740993");
  expect(report.rows[0].id).toBe("9007199254740994");
  const check = await prepareReport("check", {
    id: "91",
    title: "检查",
    exam: "CT",
    images: [{ id: "92", key: "image.png", name: "image.png" }],
    series: [
      {
        id: "93",
        name: "CT",
        modality: "CT",
        files: [{ key: "scan.dcm", name: "scan.dcm" }],
      },
    ],
  });
  expect(check.id).toBe("91");
  expect(check.images[0].id).toBe("92");
  expect(check.series[0].id).toBe("93");
});
