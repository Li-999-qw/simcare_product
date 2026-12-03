const labels = {
  question: "医生",
  answer: "患者",
  patientQuestion: "患者",
  doctorAnswer: "医生",
  name: "名称",
  value: "结果",
  time: "时间",
  category: "类别",
  section: "部位",
  batch: "查体批次",
  title: "报告名称",
  conclusion: "检查结论",
  findings: "检查所见",
  type: "类型",
  kind: "类型",
  dose: "单次剂量",
  unit: "单位",
  frequency: "频次",
  route: "给药途径",
  duration: "疗程",
  quantity: "总量",
  note: "备注",
  status: "状态",
  parameters: "操作参数",
  date: "复诊日期",
  department: "科室",
  purpose: "目的",
  content: "内容",
  medicineName: "药物名称",
  operationName: "操作名称",
  reason: "理由",
  adjustment: "调整",
  action: "操作",
  instruction: "说明",
  location: "地点",
  items: "项目",
  result: "结果",
  results: "检查结果",
  exam: "检查项目",
  reportName: "报告名称",
};
export function readable(value) {
  if (value == null) return "";
  if (typeof value !== "object") return String(value);
  if (Array.isArray(value))
    return value.map(readable).filter(Boolean).join("\n");
  return Object.entries(value)
    .filter(
      ([k, v]) =>
        !["id", "isDelete", "medicineId", "itemId"].includes(k) &&
        v != null &&
        v !== "",
    )
    .map(([k, v]) => `${labels[k] || k}：${readable(v)}`)
    .join("\n");
}

export function recordGroup(source = "") {
  if (/对话|治疗沟通/.test(source)) return "问诊与沟通";
  if (/查体/.test(source)) return "体格检查";
  if (/检查|报告/.test(source)) return "辅助检查";
  if (/诊断|诊疗计划|临床判断|后续计划|查房总结/.test(source))
    return "诊断与计划";
  if (/医嘱|药物|处置/.test(source)) return "用药与处置";
  if (/随访|出院|教育|饮食|运动|复诊|预警/.test(source)) return "出院与随访";
  if (/风险|术后|交接/.test(source)) return "治疗与交接";
  return "病史与其他记录";
}
export function batches(answers = []) {
  const grouped = new Map();
  for (const answer of answers.filter(
    (a) => recordGroup(a.source) === "体格检查",
  )) {
    const key = String(answer.content?.batch ?? "未标记");
    if (!grouped.has(key))
      grouped.set(key, { id: key, time: answer.content?.time, items: [] });
    grouped.get(key).items.push(answer);
  }
  return [...grouped.values()];
}
export function recordTime(value) {
  if (!value) return "未记录时间";
  const date = new Date(value);
  return Number.isNaN(date.getTime())
    ? String(value)
    : date.toLocaleString("zh-CN", {
        timeZone: "Asia/Shanghai",
        hour12: false,
      });
}
export function openExamWindow(url) {
  const win = window.open(
    url,
    "_blank",
    "popup,width=1500,height=960,resizable=yes,scrollbars=yes",
  );
  if (win) win.opener = null;
  return Boolean(win);
}

export function timelineEntries(answers = []) {
  const entries = [],
    grouped = new Map();
  for (const a of answers) {
    const physical = recordGroup(a.source) === "体格检查";
    const key =
      physical && a.content?.batch != null ? `exam:${a.content.batch}` : a.id;
    if (physical && grouped.has(key)) {
      grouped.get(key).items.push(a);
      continue;
    }
    const entry = {
      id: key,
      source: a.source,
      time: a.time || a.content?.time || null,
      items: [a],
      physical,
    };
    entries.push(entry);
    if (physical) grouped.set(key, entry);
  }
  return entries
    .map((e) => ({
      ...e,
      source: e.physical
        ? `第 ${e.items[0].content?.batch ?? "未标记"} 次查体`
        : e.source,
      summary: e.physical
        ? `检查 ${e.items.length} 项 · ${e.items
            .map((a) => a.content?.name)
            .filter(Boolean)
            .join("、")}`
        : readable(e.items[0].content),
      detail: e.items
        .map((a) =>
          e.physical
            ? `${a.content?.name || "查体"}：${readable(a.content?.value)}`
            : readable(a.content),
        )
        .join("\n\n"),
    }))
    .sort(
      (a, b) =>
        (Date.parse(a.time) || Infinity) - (Date.parse(b.time) || Infinity),
    );
}
