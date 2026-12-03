// Each exam contributes once per dimension, even when that dimension spans stages.
export function averageDimensions(rows, examIds) {
  const groups = new Map();
  for (const row of rows) {
    if (!examIds.has(String(row.examId))) continue;
    if (!groups.has(row.dimension)) groups.set(row.dimension, new Map());
    const exams = groups.get(row.dimension);
    const total = exams.get(String(row.examId)) || { score: 0, max: 0 };
    total.score += Number(row.score);
    total.max += Number(row.maxScore);
    exams.set(String(row.examId), total);
  }
  return [...groups].map(([name, exams]) => ({
    name,
    count: exams.size,
    score:
      [...exams.values()].reduce((sum, e) => sum + e.score, 0) / exams.size,
    max: [...exams.values()].reduce((sum, e) => sum + e.max, 0) / exams.size,
  }));
}
