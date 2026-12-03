import { apiRequest } from "../../shared/api/auth-api";
export const caseApi = (path = "", options) => {
  const exam = globalThis.location?.pathname.match(
    /^\/student\/(exams|practices)\/(\d+)\/(?:practice|reports)\//,
  );
  return apiRequest(
    (exam ? `/student/${exam[1]}/${exam[2]}/cases` : "/cases") + path,
    options,
  );
};
export async function readFile(file, extension) {
  if (!file || file.size > 5 * 1024 * 1024)
    throw new Error("请选择5MB以内的文件");
  if (extension && !file.name.toLowerCase().endsWith(extension))
    throw new Error("请选择" + extension + "文件");
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () =>
      resolve({ name: file.name, content: reader.result.split(",")[1] });
    reader.onerror = () => reject(new Error("文件读取失败"));
    reader.readAsDataURL(file);
  });
}
export async function downloadTemplate(kind) {
  const file = await caseApi("/templates/" + kind);
  const bytes = Uint8Array.from(window.atob(file.content), (c) =>
    c.charCodeAt(0),
  );
  const url = window.URL.createObjectURL(new window.Blob([bytes]));
  const a = document.createElement("a");
  a.href = url;
  a.download = file.name;
  a.click();
  setTimeout(() => window.URL.revokeObjectURL(url), 1000);
}
export const types = {
  INTERNAL: "内科",
  SURGERY: "外科",
  OBGYN: "妇产科",
  PEDIATRICS: "儿科",
  EMERGENCY: "急诊科",
  OTHER: "其他",
};
export function newDraft() {
  return {
    version: 0,
    info: {
      name: "",
      subject: "",
      type: "INTERNAL",
      diagnosis: "",
      keywords: "",
      objectives: "",
      overview: "",
      duration: 35,
      cover: "",
    },
    patient: {
      name: "",
      age: null,
      gender: 0,
      height: "",
      weight: "",
      nationality: "",
      profession: "",
      maritalStatus: "",
      residence: "",
      photo: "",
      complaint: "",
      background: "",
      information: "",
      illnessHistory: "",
      pastHistory: "",
      personalHistory: "",
      familyHistory: "",
      allergyHistory: "",
    },
    scenes: ["接诊", "介入治疗", "病房查房", "出院日"].map((name) => ({
      name,
      image: "",
      status: "",
      opening: "",
      teaching: "",
      reports: [],
    })),
    scores: [],
    bodyValues: [],
  };
}
export function scoreTotal(scores) {
  return (
    scores.reduce((sum, s) => sum + Math.round(Number(s.value || 0) * 100), 0) /
    100
  );
}

// Keep matching scene media when a Word document replaces the textual draft.
export function mergeWordDraft(previous, imported) {
  const present = (data) =>
    Object.fromEntries(
      Object.entries(data).filter(
        ([key, value]) =>
          value !== null &&
          value !== undefined &&
          value !== "" &&
          !["scores", "bodyValues", "reports"].includes(key),
      ),
    );

  const scenes = imported.scenes.length
    ? imported.scenes.map((scene, index) => {
        const matching = previous.scenes.filter(
          (old) => old.name === scene.name,
        );
        const old =
          previous.scenes[index]?.name === scene.name
            ? previous.scenes[index]
            : matching.length === 1
              ? matching[0]
              : null;
        return { ...old, ...present(scene), image: old?.image || "" };
      })
    : previous.scenes;
  const scores = imported.scenes.length
    ? previous.scores.map((score) => {
        const old = previous.scenes[score.stage - 1];
        const matches = scenes
          .map((scene, index) => ({ name: scene.name, stage: index + 1 }))
          .filter((scene) => scene.name === old?.name);
        if (
          !old ||
          matches.length !== 1 ||
          previous.scenes.filter((scene) => scene.name === old.name).length !==
            1
        )
          throw new Error(
            `评分项“${score.name}”的原阶段“${old?.name || score.stage}”无法唯一匹配，请保留场景名称或先调整评分后再导入`,
          );
        return { ...score, stage: matches[0].stage };
      })
    : previous.scores;
  return {
    ...previous,
    scores,
    info: {
      ...previous.info,
      ...present(imported.info),
      cover: previous.info.cover,
    },
    patient: {
      ...previous.patient,
      ...present(imported.patient),
      photo: previous.patient.photo,
    },
    scenes,
  };
}
