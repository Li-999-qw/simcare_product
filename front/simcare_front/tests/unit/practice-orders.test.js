import { mount } from "@vue/test-utils";
import { it, expect } from "vitest";
import Orders from "../../src/features/cases/PracticeOrders.vue";
it("adds procedure orders and logically deletes without removing entries", async () => {
  const w = mount(Orders, {
    props: {
      modelValue: [],
      "onUpdate:modelValue": (v) => w.setProps({ modelValue: v }),
    },
    global: { stubs: { CaseModal: { template: "<div><slot/></div>" } } },
  });
  await w
    .findAll("button")
    .find((b) => b.text().includes("新增处置医嘱"))
    .trigger("click");
  await w.get('input[aria-label="操作名称"]').setValue("吸氧");
  await w.get('input[aria-label="专用参数"]').setValue("鼻导管");
  await w.get('input[aria-label="频次"]').setValue("持续");
  await w.get("form").trigger("submit");
  expect(w.props("modelValue")[0].name).toBe("吸氧");
  expect(w.text()).toContain("处置医嘱");
  await w.get(".order-delete").trigger("click");
  expect(w.props("modelValue")).toHaveLength(1);
  expect(w.props("modelValue")[0].isDelete).toBe(true);
  expect(w.text()).not.toContain("吸氧");
  w.unmount();
});
it("paginates ten orders and returns to previous page after deleting last row", async () => {
  const list = Array.from({ length: 11 }, (_, i) => ({
    id: String(i),
    kind: "处置医嘱",
    name: "操作" + i,
    isDelete: false,
  }));
  const w = mount(Orders, {
    props: {
      modelValue: list,
      "onUpdate:modelValue": (v) => w.setProps({ modelValue: v }),
    },
  });
  expect(w.findAll("tbody tr")).toHaveLength(10);
  await w.get('button[aria-label="下一页"]').trigger("click");
  expect(w.findAll("tbody tr")).toHaveLength(1);
  expect(w.text()).toContain("操作10");
  await w.get(".order-delete").trigger("click");
  expect(w.findAll("tbody tr")).toHaveLength(10);
  expect(w.get('button[aria-label="上一页"]').element.disabled).toBe(true);
  w.unmount();
});
