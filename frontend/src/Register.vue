<script setup>
import { ref, onMounted, onBeforeUnmount } from "vue";
import { ElButton, ElInput } from "element-plus";
import { api, session } from "./session.js";
const workshops = session.user.workshops,
  initial = workshops.length === 1 ? String(workshops[0].id) : "";
const code = ref(""),
  workshop = ref(initial),
  rows = ref([]),
  busy = ref(true),
  failed = ref(false);
let latest = 0;
async function search() {
  const seq = ++latest;
  busy.value = true;
  failed.value = false;
  try {
    const params = new URLSearchParams({ code: code.value });
    if (workshop.value) params.set("workshopId", workshop.value);
    const data = await api("/devices?" + params);
    if (seq === latest) rows.value = data;
  } catch {
    if (seq === latest) failed.value = true;
  } finally {
    if (seq === latest) busy.value = false;
  }
}
function reset() {
  code.value = "";
  workshop.value = initial;
  search();
}
onMounted(search);
onBeforeUnmount(() => ++latest);
</script>
<template>
  <h1>设备台账</h1>
  <p class="scope">
    当前数据范围：{{ workshops.map((w) => w.name).join("、") }}
  </p>
  <form
    class="filters"
    @submit.prevent="search"
  >
    <label for="code">设备编码</label><ElInput
      id="code"
      v-model="code"
      placeholder="请输入设备编码"
    /><label
      for="workshop"
    >车间</label><select
      id="workshop"
      v-model="workshop"
    >
      <option value="">
        全部授权车间
      </option>
      <option
        v-for="w in workshops"
        :key="w.id"
        :value="String(w.id)"
      >
        {{ w.name }}
      </option>
    </select><ElButton
      native-type="submit"
      type="primary"
    >
      查询
    </ElButton><button
      type="button"
      class="link"
      @click="reset"
    >
      重置
    </button>
  </form>
  <section class="panel register">
    <table>
      <thead>
        <tr>
          <th>设备编码</th>
          <th>设备名称</th>
          <th>所属车间</th>
          <th>工位</th>
          <th>操作</th>
        </tr>
      </thead>
      <tbody v-if="!busy && !failed">
        <tr
          v-for="d in rows"
          :key="d.id"
        >
          <td class="mono">
            {{ d.code }}
          </td>
          <td>{{ d.name }}</td>
          <td>{{ d.workshop }}</td>
          <td>{{ d.station }}</td>
          <td><RouterLink :to="'/devices/' + d.id">查看详情</RouterLink></td>
        </tr>
      </tbody>
    </table>
    <div
      v-if="busy"
      class="state"
      role="status"
    >
      正在查询…
    </div>
    <div
      v-else-if="failed"
      class="state"
    >
      设备加载失败。<button @click="search">
        重试
      </button>
    </div>
    <div
      v-else-if="!rows.length"
      class="state"
    >
      <h3>暂无匹配设备</h3>
      <p>请调整筛选条件</p>
      <button
        class="link"
        @click="reset"
      >
        重置筛选
      </button>
    </div>
    <footer v-if="!busy && !failed">
      共 {{ rows.length }} 台设备
    </footer>
  </section>
</template>
