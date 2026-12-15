import { api } from "./session.js";
export const states = {
  DRAFT: "草稿",
  RELEASED: "已下发",
  RUNNING: "生产中",
  DONE: "已完工",
};
export const nextState = {
  DRAFT: "RELEASED",
  RELEASED: "RUNNING",
  RUNNING: "DONE",
};
export const actions = { DRAFT: "下发", RELEASED: "开工", RUNNING: "完工" };
export const resultLabel = (value) =>
  value == null ? "待检测" : value ? "合格" : "不合格";
export const localTime = (value) =>
  new Date(value).toLocaleString("zh-CN", {
    timeZone: "Asia/Shanghai",
    hour12: false,
  });
export function feedback(e) {
  return (
    {
      400: "请检查录入内容。",
      403: "当前角色没有此操作权限。",
      404: "记录不存在。",
      409: "记录已更新或与现有数据冲突，请刷新核对。",
    }[e.status] || "请求未完成，请重试。"
  );
}
// Keep the same key for a retry after an interrupted response.
export function command() {
  let previous, key;
  return async (url, data) => {
    const body = JSON.stringify(data),
      signature = url + body;
    if (previous !== signature) {
      key = crypto.randomUUID();
      previous = signature;
    }
    const result = await api(url, {
      method: "POST",
      headers: { "Content-Type": "application/json", "Idempotency-Key": key },
      body,
    });
    previous = null;
    return result;
  };
}
