<script setup>
import { ref, computed, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import RepairCases from './RepairCases.vue';
import RepairAdvice from "./RepairAdvice.vue";
import { api, session } from "./session.js";
import { feedback } from "./production.js";
import { alarmCode, ticketCode, time, ticketStates } from "./maintenance.js";
const route = useRoute(),
  router = useRouter();
const items = ref([]),
  detail = ref(null),
  filter = ref(""),
  error = ref(""),
  busy = ref(false),
  cause = ref(""),
  treatment = ref(""),
  note = ref("");
const user = session.user,
  repair = user.roles.includes("维修员"),
  supervisor = user.roles.includes("车间主管");
const visible = computed(() =>
  items.value.filter((i) => !filter.value || i.state === filter.value),
);
const edit = computed(
  () =>
    repair &&
    detail.value?.assignee === user.username &&
    detail.value?.state === "WORKING",
);
const review = computed(
  () =>
    supervisor &&
    detail.value?.assignee !== user.username &&
    detail.value?.state === "REVIEW",
);
const verbs = {
  CREATE: "自动派单",
  CLAIM: "接单",
  SUBMIT: "提交复核",
  RETURN: "退回处理",
  APPROVE: "通过并关闭",
};
let generation = 0;
function show(row) {
  detail.value = row;
  cause.value = row.cause || "";
  treatment.value = row.treatment || "";
  note.value = "";
}
async function load() {
  const seq = ++generation;
  error.value = "";
  detail.value = null;
  try {
    const id = route.params.id;
    const result = await api(
      id ? "/repairs/" + encodeURIComponent(id) : "/repairs",
    );
    if (seq === generation) {
      if (id) show(result);
      else items.value = result;
    }
  } catch (e) {
    if (seq === generation) error.value = feedback(e);
  }
}
watch(() => route.params.id, load, { immediate: true });
async function act(row, action) {
  if (busy.value) return;
  if (action === "RETURN" && !note.value.trim()) {
    error.value = "请填写退回意见。";
    return;
  }
  busy.value = true;
  error.value = "";
  try {
    const result = await api("/repairs/" + row.ticket_id + "/actions", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        action,
        version: row.version,
        cause: cause.value,
        treatment: treatment.value,
        note: note.value,
      }),
    });
    if (!route.params.id) await router.push("/repairs/" + row.ticket_id);
    else show(result);
  } catch (e) {
    error.value = feedback(e);
  } finally {
    busy.value = false;
  }
}
</script>
<template>
  <p
    v-if="error"
    role="alert"
    class="notice"
  >
    {{ error }} <button
      class="link"
      @click="load"
    >
      刷新
    </button>
  </p>
  <template v-if="!route.params.id">
    <h1>维修工单</h1>
    <div class="filters buttons">
      <button
        v-for="(text, key) in { '': '全部', ...ticketStates }"
        :key="key"
        :class="{ primary: filter === key }"
        @click="filter = key"
      >
        {{ text }}
      </button><button @click="load">
        刷新
      </button>
    </div>
    <section class="panel scroll">
      <table>
        <thead>
          <tr>
            <th>单号</th>
            <th>设备</th>
            <th>关联告警</th>
            <th>状态</th>
            <th>维修员</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr
            v-for="r in visible"
            :key="r.ticket_id"
          >
            <td>
              <RouterLink :to="'/repairs/' + r.ticket_id">{{
                ticketCode(r.ticket_id)
              }}</RouterLink>
            </td>
            <td>{{ r.device }}</td>
            <td>
              <RouterLink :to="'/alarms/' + r.alarm_id">{{
                alarmCode(r.alarm_id)
              }}</RouterLink>
            </td>
            <td>{{ ticketStates[r.state] }}</td>
            <td>{{ r.assignee || "—" }}</td>
            <td>
              <button
                v-if="repair && r.state === 'WAITING'"
                class="primary"
                :disabled="busy"
                @click="act(r, 'CLAIM')"
              >
                接单
              </button><RouterLink
                v-else
                :to="'/repairs/' + r.ticket_id"
              >查看</RouterLink>
            </td>
          </tr>
        </tbody>
      </table>
      <p
        v-if="!visible.length"
        class="state"
      >
        当前状态下暂无工单
      </p>
    </section>
  </template>
  <template v-else-if="detail">
    <RouterLink to="/repairs">← 返回工单</RouterLink>
    <h1>
      {{ ticketCode(detail.ticket_id) }} · {{ ticketStates[detail.state] }}
    </h1>
    <p class="scope">
      {{ detail.device }} {{ detail.device_name }} · 关联告警
      <RouterLink :to="'/alarms/' + detail.alarm_id">{{
        alarmCode(detail.alarm_id)
      }}</RouterLink>
    </p>
    <div class="split">
      <section class="panel block">
        <h2>维修记录</h2>
        <form
          v-if="edit"
          class="formgrid"
          @submit.prevent="act(detail, 'SUBMIT')"
        >
          <label>实际原因<textarea
            v-model.trim="cause"
            required
          /></label><label>处理措施<textarea
            v-model.trim="treatment"
            required
          /></label><button
            class="primary"
            :disabled="busy"
          >
            提交复核
          </button>
        </form>
        <template v-else>
          <dl class="fields">
            <dt>维修员</dt>
            <dd>{{ detail.assignee || "待接单" }}</dd>
            <dt>实际原因</dt>
            <dd>{{ detail.cause || "—" }}</dd>
            <dt>处理措施</dt>
            <dd>{{ detail.treatment || "—" }}</dd>
          </dl>
          <button
            v-if="repair && detail.state === 'WAITING'"
            class="primary"
            :disabled="busy"
            @click="act(detail, 'CLAIM')"
          >
            接单
          </button>
        </template>
      </section>
      <section class="panel block">
        <h2>{{ review ? "维修复核" : "设备状态" }}</h2>
        <dl class="fields">
          <dt>设备恢复</dt>
          <dd>
            {{ detail.recovered_at ? time(detail.recovered_at) : "活动告警" }}
          </dd>
          <dt>工单关闭</dt>
          <dd>{{ time(detail.closed_at) }}</dd>
        </dl>
        <div
          v-if="review"
          class="formgrid"
        >
          <label>复核意见<textarea v-model.trim="note" /></label>
          <div class="buttons">
            <button
              :disabled="busy"
              @click="act(detail, 'RETURN')"
            >
              退回处理
            </button><button
              class="primary"
              :disabled="busy"
              @click="act(detail, 'APPROVE')"
            >
              通过并关闭
            </button>
          </div>
        </div>
      </section>
    </div>
    <RepairCases
      :key="'cases-'+detail.ticket_id"
      :ticket="detail.ticket_id"
    />
    <RepairAdvice
      :key="detail.ticket_id"
      :ticket="detail.ticket_id"
    />
    <section class="panel block scroll">
      <h2>处理历史</h2>
      <table>
        <thead>
          <tr>
            <th>时间</th>
            <th>操作人</th>
            <th>操作</th>
            <th>记录</th>
          </tr>
        </thead>
        <tbody>
          <tr
            v-for="h in detail.history"
            :key="h.version"
          >
            <td>{{ time(h.recorded_at) }}</td>
            <td>{{ h.actor || "系统" }}</td>
            <td>{{ verbs[h.action] }}</td>
            <td>
              {{
                [h.cause, h.treatment, h.note].filter(Boolean).join(" · ") ||
                  "—"
              }}
            </td>
          </tr>
        </tbody>
      </table>
    </section>
  </template>
</template>
