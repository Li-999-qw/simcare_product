import { describe, it, expect } from "vitest";
import { timelineEntries } from "../../src/features/exams/exam-records";
describe("operation timeline", () => {
  it("groups each examination, sorts real times, keeps unknown times without inventing dates", () => {
    const rows = timelineEntries([
      { id: "E1", source: "主诉", content: "胸痛" },
      {
        id: "E2",
        source: "已确认查体",
        content: {
          batch: 1,
          time: "2026-11-30T02:00:00Z",
          name: "心率",
          value: "80",
        },
      },
      {
        id: "E3",
        source: "已确认查体",
        content: {
          batch: 1,
          time: "2026-11-30T02:00:00Z",
          name: "体温",
          value: "37",
        },
      },
      {
        id: "E4",
        source: "问诊对话",
        time: "2026-11-30T01:00:00Z",
        content: { question: "哪里痛", answer: "胸口" },
      },
      {
        id: "E5",
        source: "已确认查体",
        content: {
          batch: 2,
          time: "2026-11-30T03:00:00Z",
          name: "心率",
          value: "90",
        },
      },
    ]);
    expect(rows).toHaveLength(4);
    expect(rows[0].id).toBe("E4");
    expect(rows[1].items).toHaveLength(2);
    expect(rows[1].detail).toContain("体温：37");
    expect(rows[2].items).toHaveLength(1);
    expect(rows[3].time).toBeNull();
  });
});
