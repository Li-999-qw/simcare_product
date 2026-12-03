import { caseApi, readFile } from "../cases/case-api";

const fields = [
  "title",
  "subtitle",
  "exam",
  "area",
  "number",
  "sampleId",
  "operator",
  "reviewer",
  "barcode",
  "department",
  "sample",
  "diagnosis",
  "note",
  "date",
  "collected",
  "received",
  "reported",
  "findings",
  "conclusion",
];
export function emptyReport(kind) {
  const now = new Date();
  const pad = (value) => String(value).padStart(2, "0");
  const date = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;
  const time = `${date}T${pad(now.getHours())}:${pad(now.getMinutes())}:${pad(now.getSeconds())}`;
  return {
    kind,
    ...Object.fromEntries(fields.map((key) => [key, ""])),
    title: kind === "check" ? "检查报告单" : "检验报告单",
    number: kind === "check" ? "HX8763876373" : "HX6873876373",
    sampleId: kind === "test" ? time.replace(/\D/g, "") : "",
    date,
    collected: time,
    received: time,
    reported: time,
    operator: "王老师",
    reviewer: "张老师",
    barcode: kind === "test" ? time.replace(/\D/g, "") + "0989" : "",
    rows: [],
    images: [],
    series: [],
  };
}
function dataFile(src, name) {
  const [header, encoded] = src.split(",");
  const bytes = Uint8Array.from(window.atob(encoded), (c) => c.charCodeAt(0));
  return new window.File([bytes], name, {
    type: header.slice(5).split(";")[0],
  });
}
export async function hydrateReport(report, patient) {
  const result = JSON.parse(JSON.stringify(report));
  Object.assign(result, {
    name: patient.name || "",
    sex: ["未知", "男", "女"][patient.gender] || "未知",
    age: patient.age == null ? "" : `${patient.age}岁`,
  });
  for (const image of result.images || [])
    image.src = await caseApi("/report-media/" + image.key);
  for (const series of result.series || []) {
    for (const file of series.files)
      file.file = dataFile(
        await caseApi("/report-media/" + file.key),
        file.name,
      );
  }
  return result;
}
export async function prepareReport(kind, content, progress) {
  const report = {
    ...(content.id ? { id: content.id } : {}),
    kind,
    ...Object.fromEntries(
      fields.map((key) => [key, String(content[key] || "").trim()]),
    ),
    images: [],
    series: [],
    rows: [],
  };
  if (!report.title || (kind === "check" && !report.exam))
    throw new Error("请填写报告标题及检查项目名称");
  if (kind === "test") {
    if (
      !content.rows?.length ||
      content.rows.length > 500 ||
      content.rows.some((row) => !row.name?.trim())
    )
      throw new Error("请添加1～500项检验项目，并填写项目名称");
    report.rows = content.rows.map((row) => ({
      ...(row.id ? { id: row.id } : {}),
      ...Object.fromEntries(
        ["name", "code", "result", "unit", "reference"].map((key) => [
          key,
          String(row[key] || "").trim(),
        ]),
      ),
    }));
  } else {
    if ((content.images?.length || 0) > 4) throw new Error("最多4张关键影像");
    if (
      (content.series?.length || 0) > 20 ||
      (content.series || []).reduce(
        (sum, series) => sum + series.files.length,
        0,
      ) > 500
    )
      throw new Error("最多20组序列、共500个影像文件");
    for (const series of content.series || [])
      if (!series.name?.trim() || !series.files.length)
        throw new Error("请填写序列名称并上传文件，或移除空序列");
    let uploaded = 0;
    async function asset(entry) {
      if (entry.key)
        return {
          ...(entry.id ? { id: entry.id } : {}),
          name: entry.name,
          key: entry.key,
        };
      progress(`正在上传影像 ${++uploaded}…`);
      const key = await caseApi("/report-media", {
        body: await readFile(entry.file || dataFile(entry.src, entry.name)),
      });
      entry.key = key;
      return { ...(entry.id ? { id: entry.id } : {}), name: entry.name, key };
    }
    for (const image of content.images || [])
      report.images.push(await asset(image));
    for (const series of content.series || []) {
      const files = [];
      for (const file of series.files) files.push(await asset(file));
      report.series.push({
        ...(series.id ? { id: series.id } : {}),
        name: series.name.trim(),
        modality: series.modality,
        direction: series.direction,
        files,
      });
    }
  }
  return report;
}
