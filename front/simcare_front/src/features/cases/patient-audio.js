let context;
export function patientAudioContext() {
  const AudioContext = window.AudioContext || window.webkitAudioContext;
  if (!AudioContext) throw new Error("当前浏览器不支持语音播放");
  if (!context || context.state === "closed") context = new AudioContext();
  return context;
}
// Called synchronously inside a user gesture, before awaiting navigation or AI.
export function unlockPatientAudio() {
  try {
    const audio = patientAudioContext();
    if (audio.state === "suspended") void audio.resume().catch(() => {});
  } catch {
    /* The chat shows a non-blocking fallback if audio is unavailable. */
  }
}

export function speechChunks(text) {
  const result = [];
  let chunk = "";
  for (const character of text) {
    if (chunk.length + character.length > 120) {
      result.push(chunk);
      chunk = "";
    }
    chunk += character;
    if (chunk.length >= 50 && /[。！？；\n]/.test(character)) {
      result.push(chunk);
      chunk = "";
    }
  }
  if (chunk.trim()) result.push(chunk);
  return result;
}
