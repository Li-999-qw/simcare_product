import { mount, flushPromises } from "@vue/test-utils";
import { afterEach, expect, it, vi } from "vitest";
import PatientMessages from "../../src/features/cases/PatientMessages.vue";
import { speechChunks } from "../../src/features/cases/patient-audio";
import { caseApi } from "../../src/features/cases/case-api";

const mocks = vi.hoisted(() => ({ start: vi.fn(), stop: vi.fn(), decode: vi.fn() }));
vi.mock("../../src/features/cases/case-api", () => ({ caseApi: vi.fn() }));
vi.mock("../../src/features/cases/patient-audio", async (original) => ({
  ...(await original()),
  unlockPatientAudio: vi.fn(),
  patientAudioContext: () => ({
    state: "running", destination: {}, decodeAudioData: mocks.decode,
    createBufferSource: () => ({ start: mocks.start, stop: mocks.stop, connect() {}, disconnect() {} }),
  }),
}));
let wrapper;
afterEach(() => { wrapper?.unmount(); vi.clearAllMocks(); });
function mountMessages() {
  mocks.decode.mockResolvedValue({});
  return mount(PatientMessages, {
    props: { caseId: "1", patient: { photo: "avatar" }, messages: [{ role: "assistant", content: "医生您好" }] },
    global: { stubs: { CaseImage: true } },
  });
}
it("splits long replies without dropping text or splitting surrogate pairs", () => {
  const text = "医生，" + "我有些不舒服。".repeat(60) + "😀".repeat(70);
  const chunks = speechChunks(text);
  expect(chunks.join("")).toBe(text);
  expect(chunks.every((part) => part.length <= 120)).toBe(true);
  expect(chunks.every((part) => !/[\uD800-\uDBFF]$/.test(part))).toBe(true);
});
it("autoplays replies, stops when muted, and ignores new replies while muted", async () => {
  caseApi.mockResolvedValue({ audio: "SUQz" });
  wrapper = mountMessages();
  await flushPromises();
  expect(mocks.start).toHaveBeenCalledOnce();
  await wrapper.get(".patient-voice-toolbar button").trigger("click");
  expect(mocks.stop).toHaveBeenCalledOnce();
  await wrapper.setProps({ messages: [...wrapper.props("messages"), { role: "assistant", content: "两天了" }] });
  await flushPromises();
  expect(caseApi).toHaveBeenCalledTimes(1);
});
it("does not play a late response after muting", async () => {
  let resolve;
  caseApi.mockImplementation(() => new Promise((done) => { resolve = done; }));
  wrapper = mountMessages();
  await flushPromises();
  const signal = caseApi.mock.calls[0][1].signal;
  await wrapper.get(".patient-voice-toolbar button").trigger("click");
  expect(signal.aborted).toBe(true);
  resolve({ audio: "SUQz" });
  await flushPromises();
  expect(mocks.start).not.toHaveBeenCalled();
});
it("keeps text visible when speech fails and allows retry", async () => {
  caseApi.mockRejectedValueOnce(new Error("语音暂时不可用"));
  wrapper = mountMessages();
  await flushPromises();
  expect(wrapper.text()).toContain("医生您好");
  expect(wrapper.text()).toContain("语音暂时不可用");
  caseApi.mockResolvedValue({ audio: "SUQz" });
  await wrapper.get(".patient-voice-bar").trigger("click");
  await flushPromises();
  expect(mocks.start).toHaveBeenCalledOnce();
});
