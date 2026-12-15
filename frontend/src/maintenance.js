import { localTime } from "./production.js";
export const alarmCode = (id) => `AL-${String(id).padStart(3, "0")}`;
export const ticketCode = (id) => `MT-${String(id).padStart(3, "0")}`;
export const time = (value) => (value ? localTime(value) : "—");
export const ticketStates = {
  WAITING: "待接单",
  WORKING: "处理中",
  REVIEW: "待复核",
  CLOSED: "已关闭",
};
