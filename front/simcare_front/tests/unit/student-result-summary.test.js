import { it, expect } from "vitest";
import { averageDimensions } from "../../src/features/student/student-result-summary";
it("averages per exam after combining stages and excludes other cases or pending scores", () => {
  const rows = [
    { examId: "1", dimension: "问诊", score: 2, maxScore: 5 },
    { examId: "1", dimension: "问诊", score: 4, maxScore: 5 },
    { examId: "2", dimension: "问诊", score: 8, maxScore: 10 },
    { examId: "3", dimension: "问诊", score: 100, maxScore: 100 },
  ];
  expect(averageDimensions(rows, new Set(["1", "2"]))).toEqual([
    { name: "问诊", count: 2, score: 7, max: 10 },
  ]);
  expect(averageDimensions(rows, new Set(["1"]))[0].score).toBe(6);
  expect(averageDimensions(rows, new Set())).toEqual([]);
});
