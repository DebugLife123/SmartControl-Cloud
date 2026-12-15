import { createApp } from "vue";
import { createRouter, createWebHistory } from "vue-router";
import App from "./App.vue";
import Login from "./Login.vue";
import Alarms from "./Alarms.vue";
import Repairs from "./Repairs.vue";
import Orders from "./Orders.vue";
import Inspections from "./Inspections.vue";
import Trace from "./Trace.vue";
import "./production.css";
import Workspace from "./Workspace.vue";
import Register from "./Register.vue";
import Detail from "./Detail.vue";
import { session } from "./session.js";
import "element-plus/theme-chalk/el-input.css";
import "element-plus/theme-chalk/el-button.css";
import "./style.css";

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: "/login", component: Login },
    {
      path: "/",
      component: Workspace,
      children: [
        { path: "", redirect: "/devices" },
        {
          path: "orders/:code?",
          component: Orders,
          meta: { title: "生产工单" },
        },
        {
          path: "inspections",
          component: Inspections,
          meta: { title: "质检录入" },
        },
        { path: "alarms/:id?", component: Alarms, meta: { title: "设备告警" } },
        {
          path: "repairs/:id?",
          component: Repairs,
          meta: { title: "维修工单" },
        },
        { path: "batches", component: Trace, meta: { title: "批次追溯" } },
        { path: "boards/:sn", component: Trace, meta: { title: "单板履历" } },
        { path: "organization", component: () => import("./Organization.vue"), meta:{title:"组织与授权"} },
        { path: "insights", component: () => import("./Insights.vue"), meta:{title:"运营分析"} },
        { path: "reports", component: () => import("./Reports.vue"), meta: { title: "质量看板" } },
        { path: "devices", component: Register },
        { path: "devices/:id", component: Detail },
      ],
    },
    { path: "/:pathMatch(.*)*", redirect: "/devices" },
  ],
});
router.beforeEach((to) => {
  if (to.path !== "/login" && !session.token) return "/login";
  if (to.path === "/login" && session.token) return "/devices";
});
window.addEventListener("scc:expired", () =>
  router.replace("/login?expired=1"),
);
createApp(App).use(router).mount("#app");
