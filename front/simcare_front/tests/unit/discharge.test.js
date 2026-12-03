import { mount } from "@vue/test-utils";
import { it, expect } from "vitest";
import Orders from "../../src/features/cases/PracticeOrders.vue";
it("discharge medicines show a compact list with delete only", async () => {
  const w = mount(Orders, {
    props: {
      modelValue: [
        {
          id: "1",
          kind: "药物医嘱",
          name: "测试药",
          reconciliation: "继续",
          isDelete: false,
        },
      ],
      discharge: true,
      "onUpdate:modelValue": (v) => w.setProps({ modelValue: v }),
    },
  });
  expect(w.text()).not.toContain("新增处置医嘱");
  expect(w.text()).not.toContain("用药调整");
  expect(w.findAll("button").some((b) => b.text() === "编辑")).toBe(false);
  expect(w.findAll("thead th")).toHaveLength(5);
  await w.get(".order-delete").trigger("click");
  expect(w.props("modelValue")[0].isDelete).toBe(true);
  w.unmount();
});
