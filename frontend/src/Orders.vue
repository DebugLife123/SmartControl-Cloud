<script setup>
import { ref, reactive, computed, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import OperationBoard from "./OperationBoard.vue";
import { api, session } from "./session.js";
import {
  states,
  actions,
  nextState,
  command,
  feedback,
  localTime,
} from "./production.js";
const route = useRoute(),
  router = useRouter();
const orders = ref([]),
  order = ref(null),
  drawer = ref(false),
  busy = ref(false),
  message = ref(""),
  filter = ref("");
const planner = session.user.roles.includes("计划员");
const form = reactive({
  code: "",
  batch: "",
  workshopId: session.user.workshops[0]?.id,
  quantity: 10, teamId:null,routeId:null,
});
const routes=ref([]);
watch(()=>form.workshopId,async id=>{form.teamId=session.user.teams.find(t=>t.workshopId===id)?.id;form.routeId=null;if(!id)return;try{const r=await api('/orders/options/routes?workshopId='+id);if(id===form.workshopId){routes.value=r;form.routeId=r[0]?.id;}}catch(e){message.value=feedback(e);}}, {immediate:true});
async function reload(reason){await load();if(reason)message.value=reason;}
const visible = computed(() =>
  orders.value.filter((o) =>
    (o.code + " " + o.batch).includes(filter.value.trim()),
  ),
);
const send = command();
let epoch = 0;
async function load() {
  const seq = ++epoch;
  message.value = "";
  order.value = null;
  drawer.value = false;
  try {
    const code = route.params.code;
    const data = await api(
      code ? "/orders/" + encodeURIComponent(code) : "/orders",
    );
    if (seq === epoch) {
      if (code) order.value = data;
      else orders.value = data;
    }
  } catch (e) {
    if (seq === epoch) message.value = feedback(e);
  }
}
watch(() => route.params.code, load, { immediate: true });
async function save() {
  if (busy.value) return;
  busy.value = true;
  message.value = "";
  try {
    const data = await send("/orders", { ...form });
    await router.push("/orders/" + data.code);
  } catch (e) {
    message.value = feedback(e);
  } finally {
    busy.value = false;
  }
}
async function move() {
  if (busy.value) return;
  busy.value = true;
  try {
    await send("/orders/" + order.value.code + "/transitions", {
      state: nextState[order.value.state],
      version: order.value.version,
    });
    await load();
  } catch (e) {
    message.value = feedback(e);
  } finally {
    busy.value = false;
  }
}
</script>
<template>
  <p
    v-if="message"
    role="alert"
    class="notice"
  >
    {{ message }} <button
      class="link"
      @click="load"
    >
      刷新
    </button>
  </p>
  <template v-if="!route.params.code">
    <div class="sectionhead">
      <h1>生产工单</h1>
      <button
        v-if="planner"
        class="primary"
        @click="drawer = true"
      >
        新建工单
      </button>
    </div>
    <div class="filters">
      <label for="order-filter">工单 / 批次</label><input
        id="order-filter"
        v-model="filter"
        placeholder="输入编号筛选"
      >
    </div>
    <div class="panel scroll">
      <table>
        <thead>
          <tr>
            <th>工单编号</th>
            <th>批次编号</th>
            <th>所属车间</th>
            <th>计划数量</th>
            <th>状态</th>
          </tr>
        </thead>
        <tbody>
          <tr
            v-for="o in visible"
            :key="o.code"
          >
            <td>
              <RouterLink :to="'/orders/' + o.code">{{ o.code }}</RouterLink>
            </td>
            <td>{{ o.batch }}</td>
            <td>{{ o.workshop }}</td>
            <td>{{ o.quantity }} 块</td>
            <td>{{ states[o.state] }}</td>
          </tr>
        </tbody>
      </table>
      <p
        v-if="!visible.length"
        class="state"
      >
        暂无匹配工单
      </p>
    </div>
    <div
      v-if="drawer"
      class="shade"
    >
      <form
        class="drawer"
        role="dialog"
        aria-modal="true"
        aria-label="新建工单"
        @submit.prevent="save"
        @keydown.esc="drawer = false"
      >
        <h2>新建工单</h2>
        <label>工单编号<input
          v-model.trim="form.code"
          required
          autofocus
          pattern="[A-Za-z0-9][A-Za-z0-9_\-]{0,63}"
        ></label><label>批次编号<input
          v-model.trim="form.batch"
          required
          pattern="[A-Za-z0-9][A-Za-z0-9_\-]{0,63}"
        ></label><label>所属车间<select v-model="form.workshopId">
          <option
            v-for="w in session.user.workshops"
            :key="w.id"
            :value="w.id"
          >
            {{ w.name }}
          </option>
        </select></label><label>班组<select v-model="form.teamId"><option
          v-for="t in session.user.teams.filter(x=>x.workshopId===form.workshopId)"
          :key="t.id"
          :value="t.id"
        >{{ t.name }}</option></select></label><label>工艺路线<select v-model="form.routeId"><option
          v-for="r in routes"
          :key="r.id"
          :value="r.id"
        >{{ r.name }} v{{ r.version }}</option></select></label><label>计划数量<input
          v-model.number="form.quantity"
          type="number"
          min="1"
          max="1000"
          required
        ></label>
        <p
          v-if="message"
          role="alert"
        >
          {{ message }}
        </p>
        <div class="buttons">
          <button
            type="button"
            @click="drawer = false"
          >
            取消
          </button><button
            class="primary"
            :disabled="busy"
          >
            保存草稿
          </button>
        </div>
      </form>
    </div>
  </template>
  <template v-else-if="order">
    <RouterLink to="/orders">← 返回工单</RouterLink>
    <h1>{{ order.code }}</h1>
    <p class="scope">
      {{ order.workshop }} · 功能测试  | 关联批次
      <RouterLink :to="{ path: '/batches', query: { batch: order.batch } }">{{
        order.batch
      }}</RouterLink>  | 计划数量 {{ order.quantity }} 块
    </p>
    <section class="panel block">
      <div class="steps">
        <span
          v-for="(text, key, index) in states"
          :key="key"
          :class="{ current: key === order.state }"
        >{{ index + 1 }} {{ text }}</span>
      </div>
      <button
        v-if="planner && actions[order.state]"
        class="primary"
        :disabled="busy"
        @click="move"
      >
        {{ actions[order.state] }}
      </button>
    </section>
    <OperationBoard
      v-if="order.operations?.length"
      :order="order"
      @refresh="reload"
    />
    <section class="panel block scroll">
      <h2>流转记录</h2>
      <table>
        <thead>
          <tr>
            <th>时间</th>
            <th>操作</th>
            <th>操作人</th>
          </tr>
        </thead>
        <tbody>
          <tr
            v-for="h in order.history"
            :key="h.version"
          >
            <td>{{ localTime(h.recorded_at) }}</td>
            <td>{{ states[h.state] }}</td>
            <td>{{ h.actor }}</td>
          </tr>
        </tbody>
      </table>
    </section>
  </template>
</template>
