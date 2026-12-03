// One-use handoff: keep the cover visible while practice data is loading.
let prepared = null;
export function preparePractice(id, data, meta) {
  prepared = { id: String(id), data, meta };
}
export function takePreparedPractice(id) {
  const entry = prepared;
  prepared = null;
  return entry?.id === String(id) ? [entry.data, entry.meta] : null;
}
