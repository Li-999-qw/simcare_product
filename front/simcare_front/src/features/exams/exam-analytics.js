export const colors = [
  "#66cbb7",
  "#8aa8ff",
  "#e8b66e",
  "#bd9aed",
  "#6fc5e7",
  "#e58caa",
  "#a9cd7a",
];
export const stageNames = ["接诊", "介入治疗", "病房查房", "出院日"];
export function summarize(payload) {
  const students = (payload.students || []).filter(
    (s) => s.aiScoreStatus === "SUCCEEDED",
  );
  const eligible = new Set(students.map((s) => s.attemptId));
  const items = (payload.items || []).filter((i) => eligible.has(i.attemptId));
  const group = (key) => {
    const map = new Map();
    for (const i of items) {
      const id = key(i);
      if (!map.has(id))
        map.set(id, {
          id,
          name: i.name,
          dimension: i.dimension || "其他",
          stage: i.stage,
          score: 0,
          max: 0,
          lost: 0,
          count: 0,
          missed: 0,
          people: new Set(),
        });
      const r = map.get(id),
        score = Number(i.score),
        max = Number(i.maxScore);
      r.score += score;
      r.max += max;
      r.lost += Math.max(0, max - score);
      r.count++;
      r.missed += score < max ? 1 : 0;
      r.people.add(i.attemptId);
    }
    return [...map.values()].map((r, index) => ({
      ...r,
      average: r.score / r.people.size,
      averageMax: r.max / r.people.size,
      color: colors[index % colors.length],
    }));
  };
  return {
    students,
    items,
    dimensions: group((i) => i.dimension || "其他"),
    stages: group((i) => i.stage).sort((a, b) => a.stage - b.stage),
    rules: group((i) => `${i.stage}:${i.id}`).sort(
      (a, b) => b.missed / b.count - a.missed / a.count || b.lost - a.lost,
    ),
  };
}
