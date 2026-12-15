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
      <Brand /><RouterLink class="nav" to="/devices"
        ><span aria-hidden="true">▤</span> 设备台账</RouterLink
      >
    </aside>
    <section class="desk">
      <header>
        <span>{{
          route.params.id ? "设备台账　/　设备详情" : "工作台　/　设备台账"
        }}</span>
        <div v-if="session.user">
          {{ session.user.workshops.map((w) => w.name).join("、") }} ·
          {{ session.user.roles.join("、") }}
          <button class="link" @click="logout">退出</button>
        </div>
      </header>
      <main v-if="session.user" class="content"><RouterView /></main>
      <p class="content" v-else-if="error">
        账号信息加载失败。<button @click="profile">重试</button>
      </p>
      <p v-else class="content">正在读取账号信息…</p>
    </section>
  </div>
</template>
