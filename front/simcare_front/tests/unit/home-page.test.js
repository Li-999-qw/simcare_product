import { mount, flushPromises } from "@vue/test-utils";
import { expect, it, vi, beforeEach } from "vitest";
import HomePage from "../../src/features/home/pages/HomePage.vue";
import { clearSession } from "../../src/shared/api/auth-api";

beforeEach(() => {
  clearSession();
  document.body.innerHTML = "";
  const prototype = document.createElement("dialog").constructor.prototype;
  prototype.showModal = function () {
    this.setAttribute("open", "");
  };
  prototype.close = function () {
    this.removeAttribute("open");
  };
  vi.stubGlobal(
    "fetch",
    vi.fn().mockResolvedValue({
      ok: true,
      json: async () => ({
        data: { captchaId: "test-id", image: "data:image/png;base64,test" },
      }),
    }),
  );
});
it("renders login and refreshes captcha on image click", async () => {
  const wrapper = mount(HomePage, { attachTo: document.body });
  await flushPromises();
  expect(wrapper.get("h1").text()).toBe("欢迎登录");
  await wrapper.get('[aria-label="点击验证码换图"]').trigger("click");
  await flushPromises();
  expect(fetch).toHaveBeenCalledTimes(2);
  wrapper.unmount();
});
it("offers only student and teacher registration", async () => {
  const wrapper = mount(HomePage, { attachTo: document.body });
  await flushPromises();
  await wrapper.get(".switch-mode button").trigger("click");
  await flushPromises();
  expect(document.querySelector("dialog h1").textContent).toBe("创建账号");
  expect(
    Array.from(
      document.querySelectorAll('dialog .role-picker input[type="radio"]'),
    ).map((node) => node.value),
  ).toEqual(["100", "200"]);
  expect(document.querySelector("dialog #confirm-password")).not.toBeNull();
  wrapper.unmount();
});
