<script setup>
import { ref, onMounted } from "vue";
import { useRoute, useRouter } from "vue-router";
import { api, session, clear } from "./session.js";
import Brand from "./Brand.vue";
const route = useRoute(),
  router = useRouter(),
  error = ref(false);
async function profile() {
  error.value = false;
  try {
    session.user = await api("/me");
  } catch {
    error.value = true;
  }
}
function logout() {
  clear();
  router.replace("/login");
}
onMounted(profile);
</script>
<template>
  <div class="workspace">
    <aside class="rail">
      <Brand />
      <nav class="module-nav">
        <RouterLink to="/devices">设备台账</RouterLink><RouterLink to="/orders">生产工单</RouterLink><RouterLink
          v-if="session.user?.roles.includes('质检员')"
          to="/inspections"
        >质检录入</RouterLink><RouterLink
          to="/batches"
          :class="{ 'router-link-active': route.params.sn }"
        >批次追溯</RouterLink>
        <RouterLink to="/alarms">设备告警</RouterLink><RouterLink to="/repairs">维修工单</RouterLink>
        <RouterLink to="/reports">质量看板</RouterLink>
        <RouterLink to="/insights">运营分析</RouterLink>
        <RouterLink
          v-if="session.user?.roles.includes('平台管理员')"
          to="/organization"
        >组织与授权</RouterLink>
      </nav>
    </aside>
    <section class="desk">
      <header>
        <span>{{
          route.meta.title
            ? "工作台 / " + route.meta.title
            : route.params.id
              ? "设备台账 / 设备详情"
              : "工作台 / 设备台账"
        }}</span>
        <div v-if="session.user">
          {{ session.user.workshops.map((w) => w.name).join("、") }} ·
          {{ session.user.roles.join("、") }}
          <button
            class="link"
            @click="logout"
          >
            退出
          </button>
        </div>
      </header>
      <main
        v-if="session.user"
        class="content"
      >
        <RouterView />
      </main>
      <p
        v-else-if="error"
        class="content"
      >
        账号信息加载失败。<button @click="profile">
          重试
        </button>
      </p>
      <p
        v-else
        class="content"
      >
        正在读取账号信息…
      </p>
    </section>
  </div>
</template>
