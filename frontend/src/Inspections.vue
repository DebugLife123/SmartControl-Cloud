<script setup>
import { ref, watch, onMounted, computed } from "vue";
import { api, session } from "./session.js";
import { command, feedback, resultLabel, localTime } from "./production.js";
const boards = ref([]),
  orders = ref([]),
  devices = ref([]),
  order = ref(""),
  sn = ref(""),
  device = ref(""),
  info = ref(null),
  mode = ref("initial"),
  prior = ref(""),
  passed = ref(true),
  defect = ref("F01"),
  message = ref(""),
  busy = ref(false);
const defects=ref([]),operations=ref([]),operation=ref(null);
const allowed = session.user.roles.includes("质检员"),
  send = command();
const available = computed(() =>
  devices.value.filter((d) => d.teamId === info.value?.team_id),
);
const previous = computed(() =>
  info.value?.history.find((h) => h.id === prior.value),
);
async function init() {
  try {
    [orders.value, devices.value, defects.value] = await Promise.all([
      api("/orders"),
      api("/devices"), api("/defects"),
    ]);
    orders.value = orders.value.filter((o) => o.state === "RUNNING");
    order.value = orders.value[0]?.code || "";
  } catch (e) {
    message.value = feedback(e);
  }
}
watch(order, async (code) => {
  sn.value = "";
  boards.value = [];
  if (!code) return;
  try {
    const o = orders.value.find((x) => x.code === code);
    const [batch,ops] = await Promise.all([api("/batches/" + o.batch),api("/orders/"+code+"/operations")]);
    if (order.value === code) {
      operations.value=ops; operation.value=ops.find(x=>x.state==="WAITING_INSPECTION")?.id ?? null;
      boards.value = batch.boards;
      sn.value = boards.value[0]?.sn || "";
    }
  } catch (e) {
    message.value = feedback(e);
  }
});
async function loadBoard(value) {
  info.value = null;
  prior.value = "";
  if (!value) return;
  try {
    const data = await api("/boards/" + encodeURIComponent(value));
    if (sn.value !== value) return;
    info.value = data;
    const last = data.history.at(-1);
    mode.value = last ? "repeat" : "initial";
    prior.value = last?.id || "";
    device.value = available.value[0]?.id || "";
    passed.value = true;
  } catch (e) {
    message.value = feedback(e);
  }
}
watch(sn, async (value) => {
  message.value = "";
  await loadBoard(value);
});
onMounted(() => {
  if (allowed) init();
});
async function submit() {
  if (busy.value || !info.value) return;
  busy.value = true;
  message.value = "";
  try {
    const row = await send("/inspections", {
      sn: sn.value,
      deviceId: device.value, operationId:operation.value,
      passed: passed.value,
      defect: passed.value ? null : defect.value,
      priorId: mode.value === "repeat" ? prior.value : null,
    });
    await loadBoard(sn.value);
    message.value = `已保存第 ${row.seq} 次检测`;
  } catch (e) {
    message.value = feedback(e);
  } finally {
    busy.value = false;
  }
}
</script>
<template>
  <h1>质检录入</h1>
  <p
    v-if="!allowed"
    class="notice"
  >
    当前角色没有录入权限。
  </p>
  <template v-else>
    <p class="scope">
      功能测试
    </p>
    <p
      v-if="message"
      role="status"
      class="notice"
    >
      {{ message }}
    </p>
    <div class="split">
      <form
        class="panel block formgrid"
        @submit.prevent="submit"
      >
        <label>生产中工单<select
          v-model="order"
          required
        >
          <option
            v-for="o in orders" :key="o.code"
            :value="o.code"
          >{{ o.code }}</option>
        </select></label><label>单板 SN<select
          v-model="sn"
          required
        >
          <option
            v-for="b in boards" :key="b.sn"
            :value="b.sn"
          >{{ b.sn }}</option>
        </select></label>
        <label>归属工序<select v-model="operation"><option :value="null">未分配</option><option
          v-for="o in operations.filter(x=>x.state==='WAITING_INSPECTION')"
          :key="o.id"
          :value="o.id"
        >{{ o.name }}</option></select></label>
        <fieldset>
          <legend>检测类型</legend>
          <label><input
            v-model="mode"
            type="radio"
            value="initial"
            :disabled="!!info?.history.length"
          >
            初检</label><label><input
            v-model="mode"
            type="radio"
            value="repeat"
            :disabled="!info?.history.length"
          >
            复检</label>
        </fieldset>
        <label>测试台<select
          v-model="device"
          required
        >
          <option
            v-for="d in available" :key="d.id"
            :value="d.id"
          >
            {{ d.code }} {{ d.name }}
          </option>
        </select></label><label v-if="mode === 'repeat'">关联检测<select
          v-model="prior"
          required
        >
          <option
            v-for="h in info?.history" :key="h.id"
            :value="h.id"
          >
            第 {{ h.seq }} 次 · {{ resultLabel(h.passed) }}
          </option>
        </select></label>
        <fieldset>
          <legend>本次结果</legend>
          <label><input
            v-model="passed"
            type="radio"
            :value="true"
          > 合格</label><label><input
            v-model="passed"
            type="radio"
            :value="false"
          >
            不合格</label>
        </fieldset>
        <label v-if="!passed">缺陷码<select
          v-model="defect"
          required
        ><option
          v-for="d in defects"
          :key="d.code"
          :value="d.code"
        >{{ d.code }} · {{ d.name }} / {{ d.severity }} / {{ d.disposition }}</option></select></label><button
          class="primary"
          :disabled="busy || !info"
        >
          {{ mode === "initial" ? "提交初检" : "提交复检" }}
        </button>
      </form>
      <aside class="panel block">
        <h2>关联检测记录</h2>
        <dl
          v-if="previous"
          class="fields"
        >
          <dt>检测结果</dt>
          <dd>{{ resultLabel(previous.passed) }}</dd>
          <dt>缺陷码</dt>
          <dd>{{ previous.defect || "—" }}</dd>
          <dt>时间</dt>
          <dd>{{ localTime(previous.recorded_at) }}</dd>
          <dt>质检员</dt>
          <dd>{{ previous.inspector }}</dd>
        </dl>
        <p
          v-else
          class="scope"
        >
          暂无关联检测
        </p>
      </aside>
    </div>
  </template>
</template>
