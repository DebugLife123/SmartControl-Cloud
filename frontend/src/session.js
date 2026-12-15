import { reactive } from "vue";
export const session = reactive({
  token: sessionStorage.getItem("scc.session") || "",
  user: null,
});
export function remember(token) {
  session.token = token;
  sessionStorage.setItem("scc.session", token);
}
export function clear() {
  session.token = "";
  session.user = null;
  sessionStorage.removeItem("scc.session");
}
export async function api(path, options = {}) {
  const token = session.token;
  const response = await fetch("/api" + path, {
    ...options,
    headers: {
      ...(token ? { Authorization: "Bearer " + token } : {}),
      ...options.headers,
    },
  });
  if (!response.ok) {
    if (response.status === 401 && token && token === session.token) {
      clear();
      window.dispatchEvent(new Event("scc:expired"));
    }
    throw Object.assign(new Error("请求失败"), { status: response.status });
  }
  return response.json();
}
