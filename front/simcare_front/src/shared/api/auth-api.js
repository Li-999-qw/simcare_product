import { ref } from "vue";

let token = "";
export const currentUser = ref(null);

export function clearSession() {
  token = "";
  currentUser.value = null;
}

export function request(path, options) {
  return apiRequest("/auth" + path, options);
}

export async function apiRequest(path, { body, signal, method } = {}) {
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 20000);
  const abort = () => controller.abort();
  signal?.addEventListener("abort", abort, { once: true });
  if (signal?.aborted) controller.abort();
  try {
    const response = await fetch("/api/v1" + path, {
      method: method || (body === undefined ? "GET" : "POST"),
      headers: {
        ...(body === undefined ? {} : { "Content-Type": "application/json" }),
        ...(token ? { Authorization: "Bearer " + token } : {}),
      },
      body: body === undefined ? undefined : JSON.stringify(body),
      signal: controller.signal,
      cache: "no-store",
    });
    const result = await response.json();
    if (!response.ok) {
      if (response.status === 401 && token) clearSession();
      throw new Error(result.message || "服务暂时不可用，请稍后重试");
    }
    return result.data;
  } catch (error) {
    if (error.name === "AbortError") {
      throw new Error("请求已取消或超时，请重试", { cause: error });
    }
    if (error instanceof TypeError || error instanceof SyntaxError) {
      throw new Error("暂时无法连接服务，请稍后重试", { cause: error });
    }
    throw error;
  } finally {
    clearTimeout(timeout);
    signal?.removeEventListener("abort", abort);
  }
}

export async function login(input) {
  const result = await request("/login", { body: input });
  token = result.token;
  currentUser.value = result.user;
}

export async function logout() {
  await request("/logout", { body: {} });
  clearSession();
}
