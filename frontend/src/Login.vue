<script setup>
import { ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElInput, ElButton } from "element-plus";
import Brand from "./Brand.vue";
import { api, remember } from "./session.js";
const route = useRoute(),
  router = useRouter(),
  username = ref(""),
  password = ref(""),
  busy = ref(false),
  message = ref("");
async function submit() {
  if (busy.value) return;
  busy.value = true;
  message.value = "";
  try {
    const data = await api("/auth/login", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        username: username.value.trim(),
        password: password.value,
      }),
    });
    remember(data.token);
    await router.replace("/devices");
  } catch (e) {
    message.value =
      e.status === 401
        ? "账号或密码错误，请重新输入。"
        : "无法连接服务，请稍后重试。";
  } finally {
    busy.value = false;
  }
}
</script>
<template>
  <main class="login">
    <aside class="poster">
      <Brand /><img
        src="/test-fixture-blueprint.webp"
        alt="控制板功能测试工装工程图"
      >
      <div class="caption">
        <i />
        <h2>智能控制器制造运营平台</h2>
      </div>
    </aside>
    <section class="login-area">
      <form @submit.prevent="submit">
        <h1>账号登录</h1>
        <p
          v-if="route.query.expired"
          role="alert"
        >
          登录已过期，请重新登录后继续。
        </p>
        <label for="account">账号</label><ElInput
          id="account"
          v-model="username"
          required
          autocomplete="username"
          placeholder="请输入账号"
        /><label for="password">密码</label><ElInput
          id="password"
          v-model="password"
          type="password"
          show-password
          required
          autocomplete="current-password"
          placeholder="请输入密码"
        />
        <p
          v-if="message"
          class="error"
          role="alert"
        >
          {{ message }}
        </p>
        <ElButton
          native-type="submit"
          type="primary"
          :loading="busy"
        >
          登录
        </ElButton>
      </form>
    </section>
  </main>
</template>
