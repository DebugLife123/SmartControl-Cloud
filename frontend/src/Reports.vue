<script setup>
import { computed, onMounted, ref } from 'vue';
import ReportBars from './ReportBars.vue';
import { api } from './session.js';
import { feedback, localTime } from './production.js';
const report = ref(null), loading = ref(false), error = ref('');
const batches = computed(() => report.value.batches.filter(r => r.firstPassRate != null).map(r => ({ name:r.batch, value:Number(r.firstPassRate.toFixed(1)) })));
const workshops = computed(() => report.value.workshops.map(r => ({ name:r.name, value:r.openTickets })));
async function refresh() {
  loading.value = true; error.value = '';
  try { report.value = await api('/reports/quality'); } catch(e) { error.value = feedback(e); }
  finally { loading.value = false; }
}
onMounted(refresh);
</script>
<template>
  <div class="sectionhead">
    <div>
      <h1>质量看板</h1><p v-if="report">
        查询时间 {{ localTime(report.asOf) }}
      </p>
    </div>
    <button
      class="primary"
      :disabled="loading"
      @click="refresh"
    >
      {{ loading ? '读取中…' : '刷新数据' }}
    </button>
  </div>
  <p
    v-if="error"
    role="alert"
  >
    {{ error }}
  </p>
  <template v-if="report">
    <section class="panel block">
      <h2>批次首次合格率</h2><p>初检合格板数 / 已初检板数，复检保留在单板履历中。</p>
      <ReportBars
        v-if="batches.length"
        :rows="batches"
        percent
      />
      <div
        v-if="report.batches.length"
        class="scroll"
      >
        <table>
          <thead><tr><th>批次</th><th>车间</th><th>初检合格 / 已检</th><th>首次合格率</th></tr></thead>
          <tbody>
            <tr
              v-for="r in report.batches"
              :key="r.batch"
            >
              <td><RouterLink :to="{path:'/batches',query:{batch:r.batch}}">{{ r.batch }}</RouterLink></td><td>{{ r.workshop }}</td><td>{{ r.firstPassed }} / {{ r.inspected }}</td><td>{{ r.firstPassRate == null ? '待初检' : Number(r.firstPassRate.toFixed(1))+'%' }}</td>
            </tr>
          </tbody>
        </table>
      </div>
      <p v-else>
        当前车间暂无生产批次。
      </p>
    </section>
    <section class="panel block">
      <div class="sectionhead">
        <h2>各车间未关闭维修单</h2><RouterLink to="/repairs">查看维修工单</RouterLink>
      </div>
      <p>计入待接单、处理中及待复核工单。</p><ReportBars
        v-if="workshops.length"
        :rows="workshops"
      />
      <p>{{ workshops.map(r => `${r.name} ${r.value} 单`).join(' ') || '当前账号尚未分配车间。' }}</p>
    </section>
  </template>
</template>
