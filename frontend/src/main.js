import { createApp } from "vue";
import { createRouter, createWebHistory } from "vue-router";
import App from "./App.vue";
import Login from "./Login.vue";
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
