<script setup>
import { ref, watch } from "vue";
import { api } from "./session.js";
import { feedback } from "./production.js";
import { time, alarmCode } from "./maintenance.js";
const props = defineProps({ history: { type: Array, required: true } }),
  device = ref(""),
  start = ref(""),
  end = ref(""),
  rows = ref([]),
  error = ref("");
let query = 0;
// Inputs and display both use plant time (UTC+8), independent of the browser's timezone.
function inputTime(ms) {
  return new Date(ms + 8 * 3600000).toISOString().slice(0, 16);
}
async function search() {
  const seq = ++query;
  error.value = "";
  rows.value = [];
  if (!device.value) return;
  try {
    const params = new URLSearchParams({
      device: device.value,
      from: new Date(start.value + ":00+08:00").toISOString(),
      to: new Date(end.value + ":59+08:00").toISOString(),
    });
    const data = await api("/alarms?" + params);
    if (seq === query) rows.value = data;
  } catch (e) {
    if (seq === query) error.value = feedback(e);
  }
}
watch(
  () => props.history,
  (history) => {
    const first = history[0],
      last = history.at(-1);
    if (!first) return;
    device.value = first.device;
    start.value = inputTime(Date.parse(first.recorded_at) - 600000);
    end.value = inputTime(Date.parse(last.recorded_at) + 300000);
    search();
  },
  { immediate: true },
);
</script>
<template>
  <section
    v-if="history.length"
    class="panel block scroll"
  >
    <h2>同工位相关告警</h2>
    <form
      class="filters"
      @submit.prevent="search"
    >
      <label>设备
        <select v-model="device">
          <option
            v-for="d in [...new Set(history.map((h) => h.device))]" :key="d"
            :value="d"
          >
            {{ d }}
          </option>
        </select></label><label>起始 <input
        v-model="start"
        type="datetime-local"
        required
      ></label><label>结束
        <input
          v-model="end"
          type="datetime-local"
          required
          :min="start"
        ></label><button class="primary">
        查询
      </button>
    </form>
    <p
      v-if="error"
      role="alert"
    >
      {{ error }}
    </p>
    <table>
      <thead>
        <tr>
          <th>告警编号</th>
          <th>告警内容</th>
          <th>触发时间</th>
          <th>恢复时间</th>
          <th>操作</th>
        </tr>
      </thead>
      <tbody>
        <tr
          v-for="r in rows"
          :key="r.alarm_id"
        >
          <td>{{ alarmCode(r.alarm_id) }}</td>
          <td>温度超限</td>
          <td>{{ time(r.opened_at) }}</td>
          <td>{{ time(r.recovered_at) }}</td>
          <td>
            <RouterLink :to="'/alarms/' + r.alarm_id">查看告警</RouterLink>
          </td>
        </tr>
      </tbody>
    </table>
    <p v-if="!rows.length && !error">
      当前时间范围暂无告警
    </p>
    <p class="scope">
      按设备与时间匹配，仅供排查。
    </p>
  </section>
</template>
