import { describe, it, expect } from "vitest";
import { mergeWordDraft, newDraft } from "../../src/features/cases/case-api";
describe("Word draft replacement", () => {
  it("preserves media for matching scenes even if reordered", () => {
    const previous = newDraft();
    previous.info.cover = "cover";
    previous.patient.photo = "portrait";
    previous.scenes[0].image = "clinic";
    previous.scenes[1].image = "room";
    previous.scores = [{ name: "existing", stage: 1 }];
    const imported = newDraft();
    imported.scenes = [
      imported.scenes[1],
      imported.scenes[0],
      { name: "新场景", status: "" },
    ];
    const result = mergeWordDraft(previous, imported);
    expect(result.info.cover).toBe("cover");
    expect(result.patient.photo).toBe("portrait");
    expect(result.scenes.map((s) => s.image)).toEqual(["room", "clinic", ""]);
    expect(result.scores).toEqual([{ name: "existing", stage: 2 }]);
    expect(previous.scores[0].stage).toBe(1);
  });
});

it("refuses missing or ambiguous scoring stages without mutating the draft", () => {
  const previous = newDraft();
  previous.scores = [{ name: "问诊", stage: 1 }];
  const original = JSON.stringify(previous);
  for (const names of [["病房查房"], ["接诊", "接诊"]]) {
    const imported = newDraft();
    imported.scenes = names.map((name) => ({ name }));
    expect(() => mergeWordDraft(previous, imported)).toThrow("无法唯一匹配");
    expect(JSON.stringify(previous)).toBe(original);
  }
  const imported = newDraft();
  imported.scenes = [];
  expect(mergeWordDraft(previous, imported).scores).toEqual(previous.scores);
  previous.scenes[1].name = "接诊";
  imported.scenes = [{ name: "接诊" }];
  expect(() => mergeWordDraft(previous, imported)).toThrow("无法唯一匹配");
});

it("preserves existing values when Word fields are blank or unavailable", () => {
  const previous = newDraft();
  previous.patient.height = "175";
  previous.patient.gender = 2;
  previous.info.subject = "内科";
  previous.scenes[0].status = "原病情";
  const imported = {
    info: { subject: "" },
    patient: { height: null, gender: null },
    scenes: [{ name: "接诊", status: "", opening: "新开场白" }],
  };
  const result = mergeWordDraft(previous, imported);
  expect(result.patient.height).toBe("175");
  expect(result.patient.gender).toBe(2);
  expect(result.info.subject).toBe("内科");
  expect(result.scenes[0].status).toBe("原病情");
  expect(result.scenes[0].opening).toBe("新开场白");
});
