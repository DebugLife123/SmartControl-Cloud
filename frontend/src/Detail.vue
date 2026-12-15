<script setup>
import { ref, watch } from "vue";
import { useRoute } from "vue-router";
import { api } from "./session.js";
const route = useRoute(),
  device = ref(null),
  status = ref("loading");
async function load(id) {
  status.value = "loading";
  device.value = null;
  try {
    const result = await api("/devices/" + encodeURIComponent(id));
    if (route.params.id === id) {
      device.value = result;
      status.value = "ready";
    }
  } catch (e) {
    if (route.params.id === id)
      status.value = e.status === 404 ? "missing" : "error";
  }
}
watch(() => route.params.id, load, { immediate: true });
</script>
<template>
  <RouterLink to="/devices">← 返回台账</RouterLink>
  <section v-if="device">
    <h1>{{ device.code }} {{ device.name }}</h1>
    <p class="scope">
      {{ device.workshop }} · {{ device.station }}
    </p>
    <div class="panel profile">
      <div>
        <h2>设备档案</h2>
        <dl>
          <template
            v-for="[label, value] in [
              ['设备编码', device.code],
              ['设备名称', device.name],
              ['所属车间', device.workshop],
              ['所属工位', device.station],
            ]"
            :key="label"
          >
            <dt>{{ label }}</dt>
            <dd>{{ value }}</dd>
          </template>
        </dl>
      </div>
      <figure>
        <img
          src="/test-station.webp"
          alt="功能测试台示意图"
        >
        <figcaption>功能测试台 / 设备示意</figcaption>
      </figure>
    </div>
  </section>
  <section
    v-else-if="status === 'missing'"
    class="state panel"
  >
    <h2>设备不存在</h2>
    <p>请返回台账查看设备</p>
    <RouterLink to="/devices">返回台账</RouterLink>
  </section>
  <p v-else-if="status === 'error'">
    设备加载失败。<button @click="load(route.params.id)">
      重试
    </button>
  </p>
  <p v-else>
    正在读取档案…
  </p>
</template>
