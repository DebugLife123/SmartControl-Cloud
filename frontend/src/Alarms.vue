<script setup>
import { ref, watch } from "vue";
import { useRoute } from "vue-router";
import { api } from "./session.js";
import { feedback } from "./production.js";
import { alarmCode, ticketCode, time } from "./maintenance.js";
const route = useRoute(),
  rows = ref([]),
  detail = ref(null),
  device = ref(""),
  active = ref(""),
  error = ref(""),
  busy = ref(false);
let generation = 0;
async function load() {
  const seq = ++generation;
  error.value = "";
  busy.value = true;
  detail.value = null;
  try {
    const q = new URLSearchParams();
    if (device.value.trim()) q.set("device", device.value.trim());
    if (active.value) q.set("active", active.value);
    const id = route.params.id;
    const result = await api(
      id ? "/alarms/" + encodeURIComponent(id) : "/alarms?" + q,
    );
    if (seq === generation) {
      if (id) detail.value = result;
      else rows.value = result;
    }
  } catch (e) {
    if (seq === generation) error.value = feedback(e);
  } finally {
    if (seq === generation) busy.value = false;
  }
}
watch(() => route.params.id, load, { immediate: true });
</script>
<template>
  <p
    v-if="error"
    class="notice"
    role="alert"
  >
    {{ error }} <button
      class="link"
      @click="load"
    >
      刷新
    </button>
  </p>
  <template v-if="!route.params.id">
    <h1>设备告警</h1>
    <form
      class="filters"
      @submit.prevent="load"
    >
      <label>设备 <input
        v-model="device"
        placeholder="设备编码"
      ></label><label>状态
        <select v-model="active">
          <option value="">全部</option>
          <option value="true">活动中</option>
          <option value="false">已恢复</option>
        </select></label><button class="primary">
        查询
      </button>
    </form>
    <section class="panel scroll">
      <table>
        <thead>
          <tr>
            <th>告警编号</th>
            <th>设备</th>
            <th>类型</th>
            <th>触发时间</th>
            <th>恢复时间</th>
            <th>状态</th>
            <th>维修单</th>
          </tr>
        </thead>
        <tbody>
          <tr
            v-for="r in rows"
            :key="r.alarm_id"
          >
            <td>
              <RouterLink :to="'/alarms/' + r.alarm_id">{{
                alarmCode(r.alarm_id)
              }}</RouterLink>
            </td>
            <td>{{ r.device }}</td>
            <td>温度超限</td>
            <td>{{ time(r.opened_at) }}</td>
            <td>{{ time(r.recovered_at) }}</td>
            <td :class="r.recovered_at ? 'resolved' : 'active-alarm'">
              {{ r.recovered_at ? "已恢复" : "活动中" }}
            </td>
            <td>
              <span v-if="!r.ticket_id">待派单</span><RouterLink
                v-else
                :to="'/repairs/' + r.ticket_id"
              >{{
                ticketCode(r.ticket_id)
              }}</RouterLink>
            </td>
          </tr>
        </tbody>
      </table>
      <p
        v-if="!rows.length && !busy && !error"
        class="state"
      >
        暂无匹配告警
      </p>
    </section>
  </template>
  <template v-else-if="detail">
    <RouterLink to="/alarms">← 返回告警列表</RouterLink>
    <h1>{{ alarmCode(detail.alarm_id) }} · 温度超限</h1>
    <p class="scope">
      {{ detail.workshop }} · {{ detail.device }} {{ detail.device_name }} ·
      {{ detail.recovered_at ? "已恢复" : "活动中" }}
    </p>
    <div class="metrics">
      <article>
        触发温度<strong>{{ detail.opening_value }}°C</strong>
      </article>
      <article>模拟阈值<strong>70°C</strong></article>
      <article>
        关联维修单<span v-if="!detail.ticket_id">待派单</span><RouterLink
          v-else
          :to="'/repairs/' + detail.ticket_id"
        >{{
          ticketCode(detail.ticket_id)
        }}</RouterLink>
      </article>
    </div>
    <section class="panel block scroll">
      <h2>事件过程</h2>
      <table>
        <thead>
          <tr>
            <th>时间</th>
            <th>事件</th>
            <th>温度</th>
          </tr>
        </thead>
        <tbody>
          <tr>
            <td>{{ time(detail.opened_at) }}</td>
            <td>首次超限</td>
            <td>{{ detail.opening_value }}°C</td>
          </tr>
          <tr v-if="detail.recovered_at">
            <td>{{ time(detail.recovered_at) }}</td>
            <td>恢复</td>
            <td>{{ detail.recovery_value }}°C</td>
          </tr>
        </tbody>
      </table>
      <p>本次连续超限读数 {{ detail.sample_count }} 条</p>
    </section>
  </template>
</template>
