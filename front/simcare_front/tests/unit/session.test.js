import { test, expect, vi } from "vitest";
import {
  apiRequest,
  clearSession,
  currentUser,
  login,
} from "../../src/shared/api/auth-api";
test("旧请求的401保留新会话，同一会话的401仍会退出", async () => {
  const fetchMock = vi.fn();
  vi.stubGlobal("fetch", fetchMock);
  const success = (token) => ({
    ok: true,
    json: async () => ({ data: { token, user: { username: token } } }),
  });
  const unauthorized = {
    ok: false,
    status: 401,
    json: async () => ({ message: "已过期" }),
  };
  try {
    fetchMock.mockResolvedValueOnce(success("old"));
    await login({});
    let finish;
    fetchMock.mockImplementationOnce(
      () =>
        new Promise((resolve) => {
          finish = resolve;
        }),
    );
    const pending = apiRequest("/teaching-groups");
    fetchMock.mockResolvedValueOnce(success("new"));
    await login({});
    finish(unauthorized);
    await expect(pending).rejects.toThrow("已过期");
    expect(currentUser.value.username).toBe("new");
    fetchMock.mockResolvedValueOnce(unauthorized);
    await expect(apiRequest("/teaching-groups")).rejects.toThrow("已过期");
    expect(currentUser.value).toBeNull();
  } finally {
    clearSession();
    vi.unstubAllGlobals();
  }
});

test("refresh restores the token and verifies identity with the server", async () => {
  vi.resetModules();
  globalThis.sessionStorage.setItem("simcare.auth.token", "saved-token");
  const fetchMock = vi.fn().mockResolvedValue({
    ok: true,
    json: async () => ({ data: { username: "teacher", permissionId: 200 } }),
  });
  vi.stubGlobal("fetch", fetchMock);
  const api = await import("../../src/shared/api/auth-api");
  try {
    expect(api.currentUser.value).toBeNull();
    await api.restoreSession();
    expect(fetchMock.mock.calls[0][0]).toBe("/api/v1/auth/me");
    expect(fetchMock.mock.calls[0][1].headers.Authorization).toBe(
      "Bearer saved-token",
    );
    expect(api.currentUser.value.permissionId).toBe(200);
    api.clearSession();
    expect(globalThis.sessionStorage.getItem("simcare.auth.token")).toBeNull();
  } finally {
    api.clearSession();
    vi.unstubAllGlobals();
  }
});
