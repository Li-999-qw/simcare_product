import { ref } from "vue";

const SESSION_KEY = "simcare.auth.token";
function storedToken() {
  try {
    return globalThis.localStorage.getItem(SESSION_KEY) || globalThis.sessionStorage.getItem(SESSION_KEY) || "";
  } catch {
    return "";
  }
}
function persistToken(value) {
  try {
    if (value) {
      globalThis.localStorage.setItem(SESSION_KEY, value);
      globalThis.sessionStorage.setItem(SESSION_KEY, value);
    } else {
      if (globalThis.localStorage.getItem(SESSION_KEY) === token) globalThis.localStorage.removeItem(SESSION_KEY);
      globalThis.sessionStorage.removeItem(SESSION_KEY);
    }
  } catch {
    /* Restricted browser storage falls back to the current in-memory session. */
  }
}
let token = storedToken();
let restoration = null;
export const currentUser = ref(null);

export function clearSession() {
  persistToken("");
  token = "";
  currentUser.value = null;
}

export function request(path, options) {
  return apiRequest("/auth" + path, options);
}

export async function apiRequest(
  path,
  { body, signal, method, timeoutMs = 20000 } = {},
) {
  const requestToken = token;
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), timeoutMs);
  const abort = () => controller.abort();
  signal?.addEventListener("abort", abort, { once: true });
  if (signal?.aborted) controller.abort();
  try {
    const response = await fetch("/api/v1" + path, {
      method: method || (body === undefined ? "GET" : "POST"),
      headers: {
        ...(body === undefined ? {} : { "Content-Type": "application/json" }),
        ...(requestToken ? { Authorization: "Bearer " + requestToken } : {}),
      },
      body: body === undefined ? undefined : JSON.stringify(body),
      signal: controller.signal,
      cache: "no-store",
    });
    const result = await response.json();
    if (!response.ok) {
      if (response.status === 401 && requestToken && requestToken === token)
        clearSession();
      const error = new Error(result.message || "服务暂时不可用，请稍后重试");
      error.status = response.status;
      error.code = result.code;
      throw error;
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
  persistToken(token);
  currentUser.value = result.user;
}

export async function logout() {
  const logoutToken = token;
  await request("/logout", { body: {} });
  if (token === logoutToken) clearSession();
}

export async function restoreSession() {
  if (!token || currentUser.value) return;
  if (restoration) return restoration;
  const restoringToken = token;
  restoration = request("/me")
    .then((user) => {
      if (token === restoringToken) currentUser.value = user;
    })
    .finally(() => {
      restoration = null;
    });
  return restoration;
}
