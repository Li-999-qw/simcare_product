import { mount, flushPromises } from "@vue/test-utils";
import { createRouter, createMemoryHistory } from "vue-router";
import { afterEach, expect, it, vi } from "vitest";
import { defineComponent } from "vue";
import CaseEditor from "../../src/features/cases/CaseEditorPage.vue";
import { caseApi, newDraft } from "../../src/features/cases/case-api";

vi.mock("../../src/features/cases/case-api", async (original) => ({
  ...(await original()),
  caseApi: vi.fn(),
}));
let wrapper;
afterEach(() => {
  wrapper?.unmount();
  vi.restoreAllMocks();
});
const draft = (name) => {
  const data = newDraft();
  data.info.name = name;
  data.info.subject = name;
  return data;
};
async function setup() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: "/cases/:id", component: CaseEditor },
      { path: "/teacher/case-library/:id/practice", component: { template: '<div class="practice-ready" />' } },
      {
        path: "/teacher/case-library",
        component: { template: "<div>list</div>" },
      },
    ],
  });
  await router.push("/cases/1");
  await router.isReady();
  wrapper = mount(defineComponent({ template: "<RouterView />" }), {
    global: {
      plugins: [router],
      stubs: {
        CaseIntroduction: {
          props: ["draft"],
          emits: ["enter"],
          template: '<div class="introduction">{{ draft.info.name }}<button class="enter-practice" @click="$emit(\'enter\')">开始接诊</button></div>',
        },
        InfoStep: {
          props: ["modelValue"],
          emits: ["update:modelValue"],
          template:
            '<input :value="modelValue.name" @input="$emit(\'update:modelValue\', { ...modelValue, name: $event.target.value })" />',
        },
        SummaryStep: {
          props: ["draft"],
          template: '<div class="summary">{{ draft.info.name }}</div>',
        },
      },
    },
  });
  await flushPromises();
  return router;
}
it("guards dirty drafts, reloads IDs and resets preview mode", async () => {
  caseApi.mockImplementation((path) =>
    Promise.resolve(
      path === "/metadata" ? { dimensions: [], bodyItems: [] } : draft(path),
    ),
  );
  const router = await setup();
  await wrapper.get("input").setValue("unsaved");
  const confirm = vi.spyOn(window, "confirm").mockReturnValue(false);
  await router.push("/cases/2");
  await flushPromises();
  expect(router.currentRoute.value.params.id).toBe("1");
  expect(wrapper.get("input").element.value).toBe("unsaved");
  confirm.mockReturnValue(true);
  await router.push("/cases/2");
  await flushPromises();
  expect(wrapper.get("input").element.value).toContain("/2");
  await router.push("/cases/2?preview=1");
  await flushPromises();
  expect(wrapper.get(".introduction").text()).toContain("/2");
  await router.push("/cases/2");
  await flushPromises();
  expect(wrapper.get("input").element.value).toContain("/2");
  expect(confirm).toHaveBeenCalledTimes(2);
});
it("renders the cover without waiting for metadata and reuses requests on entry", async () => {
  caseApi.mockImplementation((path) => Promise.resolve(path === "/metadata" ? { bodyItems: [], dimensions: [] } : draft(path)));
  const router = await setup();
  let resolveMetadata;
  caseApi.mockClear();
  caseApi.mockImplementation((path) => path === "/metadata"
    ? new Promise((resolve) => { resolveMetadata = resolve; })
    : Promise.resolve(draft(path)));
  await router.push("/cases/2?preview=1");
  await flushPromises();
  expect(wrapper.get(".introduction").text()).toContain("/2");
  await wrapper.get(".enter-practice").trigger("click");
  await flushPromises();
  expect(router.currentRoute.value.query.preview).toBe("1");
  resolveMetadata({ bodyItems: [], dimensions: [] });
  await flushPromises();
  await vi.waitFor(() => expect(router.currentRoute.value.path).toBe("/teacher/case-library/2/practice"));
  expect(caseApi.mock.calls.map(([path]) => path).sort()).toEqual(["/2", "/metadata"]);
});
it("shows only a loading state before the preview cover is ready", async () => {
  let resolvePreview;
  caseApi.mockImplementation((path) => {
    if (path === "/metadata")
      return Promise.resolve({ dimensions: [], bodyItems: [] });
    if (path === "/2") return new Promise((resolve) => { resolvePreview = resolve; });
    return Promise.resolve(draft(path));
  });
  const router = await setup();
  await router.push("/cases/2?preview=1");
  await flushPromises();
  expect(wrapper.get('[role="status"]').text()).toContain("正在加载案例");
  expect(wrapper.find(".author-stepper").exists()).toBe(false);
  expect(wrapper.find(".author-banner").exists()).toBe(false);
  expect(wrapper.find(".introduction").exists()).toBe(false);
  resolvePreview(draft("preview case"));
  await flushPromises();
  expect(wrapper.get(".introduction").text()).toContain("preview case");
  expect(wrapper.find(".author-main").exists()).toBe(false);
});
it("ignores late loads and hides previous draft after a failed switch", async () => {
  let resolveSecond;
  caseApi.mockImplementation((path) => {
    if (path === "/metadata")
      return Promise.resolve({ dimensions: [], bodyItems: [] });
    if (path === "/2")
      return new Promise((resolve) => {
        resolveSecond = resolve;
      });
    if (path === "/4") return Promise.reject(new Error("load failed"));
    return Promise.resolve(draft(path));
  });
  const router = await setup();
  await router.push("/cases/2");
  await flushPromises();
  expect(wrapper.find("form").exists()).toBe(false);
  await router.push("/cases/3");
  await flushPromises();
  resolveSecond(draft("stale"));
  await flushPromises();
  expect(wrapper.get("input").element.value).toBe("/3");
  await router.push("/cases/4");
  await flushPromises();
  expect(wrapper.find("form").exists()).toBe(false);
  expect(wrapper.get('[role="alert"]').text()).toContain("load failed");
});
