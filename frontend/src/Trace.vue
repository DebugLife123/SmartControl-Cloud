<script setup>
import RelatedAlarms from "./RelatedAlarms.vue";
import { computed, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { api } from "./session.js";
import { feedback, resultLabel, localTime } from "./production.js";
const route = useRoute(),
  router = useRouter(),
  query = ref(""),
  batch = ref(null),
  board = ref(null),
  error = ref("");
const page = computed(() =>
  Math.min(
    Math.max(Number.parseInt(route.query.page) || 1, 1),
    Math.max(1, Math.ceil((batch.value?.boards.length || 0) / 5)),
  ),
);
const rows = computed(
  () => batch.value?.boards.slice((page.value - 1) * 5, page.value * 5) || [],
);
let generation = 0;
async function load() {
  const seq = ++generation;
  error.value = "";
  batch.value = null;
  board.value = null;
  query.value = String(route.query.batch ?? "BATCH-A-001");
  const sn = route.params.sn;
  try {
    const data = await api(
      sn
        ? "/boards/" + encodeURIComponent(sn)
        : "/batches/" + encodeURIComponent(query.value),
    );
    if (seq === generation) {
      if (sn) board.value = data;
      else batch.value = data;
    }
  } catch (e) {
    if (seq === generation) error.value = feedback(e);
  }
}
watch(() => [route.params.sn, route.query.batch], load, { immediate: true });
function search() {
  const name = query.value.trim();
  if (!name) return;
  if (name === route.query.batch) load();
  router.push({ path: "/batches", query: { batch: name, page: 1 } });
}
function goPage(p) {
  router.push({
    path: "/batches",
    query: {
      batch:
        query.value === batch.value.batch ? query.value : batch.value.batch,
      page: p,
    },
  });
}
</script>
<template>
  <template v-if="!route.params.sn">
    <h1>批次追溯</h1>
    <form
      class="filters"
      @submit.prevent="search"
    >
      <label for="batch">批次号</label><input
        id="batch"
        v-model="query"
        required
      ><button class="primary">
        查询
      </button>
    </form>
    <template v-if="batch">
      <div class="metrics">
        <article>
          <span>计划数量</span><strong>{{ batch.quantity }} 块</strong>
        </article>
        <article>
          <span>已初检</span><strong>{{ batch.inspected }} 块</strong>
        </article>
        <article>
          <span>首次合格率</span><strong>{{
            batch.firstPassRate == null
              ? "暂无数据"
              : Number(batch.firstPassRate.toFixed(2)) + "%"
          }}</strong><small>初检合格 {{ batch.firstPassed }} / 已初检
            {{ batch.inspected }}</small>
        </article>
      </div>
      <section class="panel block scroll">
        <h2>批次单板</h2>
        <table>
          <thead>
            <tr>
              <th>单板 SN</th>
              <th>初检结果</th>
              <th>最终结果</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="b in rows"
              :key="b.sn"
            >
              <td>{{ b.sn }}</td>
              <td>{{ resultLabel(b.initial) }}</td>
              <td>{{ resultLabel(b.final_result) }}</td>
              <td>
                <RouterLink
                  :to="{
                    path: '/boards/' + b.sn,
                    query: { batch: batch.batch, page },
                  }"
                >查看履历</RouterLink>
              </td>
            </tr>
          </tbody>
        </table>
        <div class="pager">
          <span>共 {{ batch.boards.length }} 块</span><button
            :disabled="page <= 1"
            @click="goPage(page - 1)"
          >
            上一页
          </button>{{ page }} / {{ Math.ceil(batch.boards.length / 5)
          }}<button
            :disabled="page * 5 >= batch.boards.length"
            @click="goPage(page + 1)"
          >
            下一页
          </button>
        </div>
      </section>
    </template>
  </template>
  <template v-else>
    <RouterLink
      :to="{
        path: '/batches',
        query: {
          batch: board?.batch ?? route.query.batch,
          page: route.query.page,
        },
      }"
    >← 返回批次</RouterLink><template v-if="board">
      <h1>{{ board.sn }}</h1>
      <p class="scope">
        {{ board.batch }} · {{ board.code }}
      </p>
      <section class="panel block">
        <div class="summary">
          <strong>初检{{ resultLabel(board.history[0]?.passed) }}</strong><strong>最终{{ resultLabel(board.history.at(-1)?.passed) }}</strong>
        </div>
        <h2>单板检测履历</h2>
        <p v-if="!board.history.length">
          暂无检测记录
        </p>
        <ol class="timeline">
          <li
            v-for="h in board.history"
            :key="h.id"
          >
            <strong>第 {{ h.seq }} 次 · {{ h.seq === 1 ? "初检" : "复检" }} ·
              {{ resultLabel(h.passed) }}</strong>
            <p>
              {{ localTime(h.recorded_at) }} 设备 {{ h.device }} 工位
              {{ h.station }} 质检员 {{ h.inspector }}
            </p>
            <p v-if="h.defect">
              缺陷码 {{ h.defect }}
            </p>
            <p v-if="h.prior_seq">
              关联第 {{ h.prior_seq }} 次检测
            </p>
          </li>
        </ol>
      </section>
      <RelatedAlarms :history="board.history" />
    </template>
  </template>
  <p
    v-if="error"
    role="alert"
    class="notice"
  >
    {{ error }}
  </p>
</template>
