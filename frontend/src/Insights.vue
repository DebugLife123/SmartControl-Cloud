<script setup>
import {ref, reactive,onMounted} from 'vue';
import {api,session} from './session.js';
import {feedback} from './production.js';
const filters=reactive({day:'2026-12-15',workshop:'',operation:'ALL',batch:''});
const data=ref(null), daily=ref([]),answer=ref(null),question=ref('批次首次合格率'),team=ref(session.user.teams[0]?.id),error=ref(''),busy=ref(false);
const params=()=>new URLSearchParams(Object.entries(filters).filter(([,v])=>v!==''));
async function run(fn){busy.value=true;error.value='';try{await fn();}catch(e){error.value=feedback(e);}finally{busy.value=false;}}
async function refresh(){data.value=await api('/insights?'+params());daily.value=filters.day?await api('/insights/daily?day='+filters.day):[];answer.value=null;}
async function download(){const r=await fetch('/api/insights/export?'+params(),{headers:{Authorization:'Bearer '+session.token}});if(!r.ok)throw {status:r.status};const url=URL.createObjectURL(await r.blob()),a=document.createElement('a');a.href=url;a.download=`运营报表-${filters.day||'全部'}.xlsx`;a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);}
async function generate(){daily.value=await api(`/insights/daily?day=${filters.day}&team=${team.value}`,{method:'POST'});}
async function ask(){answer.value=null;answer.value=await api('/insights/ask',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({question:question.value,day:filters.day||null,workshop:filters.workshop||null})});}
onMounted(()=>run(refresh));
</script>
<template>
  <h1>运营分析</h1><p>按上海业务日查询。首次合格和最终合格分别计算；空集不折算为 0%。</p>
  <form
    class="filters"
    @submit.prevent="run(refresh)"
  >
    <label>业务日<input
      v-model="filters.day"
      type="date"
    ></label><label>车间<select v-model="filters.workshop"><option value="">全部授权</option><option
      v-for="w in session.user.workshops"
      :key="w.id"
      :value="w.id"
    >{{ w.name }}</option></select></label><label>工序<input
      v-model.trim="filters.operation"
      list="operation-codes"
      placeholder="工序代码或 ALL"
    ><datalist id="operation-codes"><option
      v-for="o in ['ALL','FUNCTION_TEST','QUALITY_CHECK','UNASSIGNED']"
      :key="o"
      :value="o"
    /></datalist></label><label>批次<input v-model.trim="filters.batch"></label><button
      class="primary"
      :disabled="busy"
    >
      查询
    </button><button
      type="button"
      :disabled="busy"
      @click="run(download)"
    >
      导出 Excel
    </button>
  </form>
  <p role="alert">
    {{ error }}
  </p><template v-if="data">
    <section class="panel block scroll">
      <h2>批次质量趋势</h2><table>
        <thead><tr><th>业务日 / 批次</th><th>已检</th><th>初检合格率</th><th>最终合格率</th><th>最终不良</th><th>不良率</th><th>复检板数</th></tr></thead><tbody>
          <tr
            v-for="r in data.quality"
            :key="r.day+r.batch"
          >
            <td>{{ r.day }} / {{ r.batch }}</td><td>{{ r.inspected }}</td><td>{{ r.first_rate }}%</td><td>{{ r.final_rate }}%</td><td>{{ r.defective }}</td><td>{{ r.defect_rate }}%</td><td>{{ r.reworked }}</td>
          </tr>
        </tbody>
      </table><p v-if="!data.quality.length">
        无符合条件的质检记录
      </p>
    </section>
    <section class="panel block">
      <h2>缺陷分布 · 按发生次数</h2><p
        v-for="d in data.defects"
        :key="d.code"
      >
        {{ d.code }}：{{ d.occurrences }} 次
      </p><p v-if="!data.defects.length">
        无缺陷记录
      </p>
    </section><section class="panel block">
      <h2>设备与维修</h2><p>按告警发生日统计，不因批次或工序筛选而改变。</p><p v-for="(r, index) in data.maintenance" :key="index">
        告警 {{ r.alarms }} · 待关闭 {{ r.open_tickets }} · 已关闭 {{ r.closed }} · 平均关闭时长 {{ r.mean_close_seconds??'—' }} 秒
      </p>
    </section>
  </template>
  <section class="panel block">
    <h2>日报归档</h2><p>每日 00:10 归档前一天数据。主管可在补录后重新生成。</p><template v-if="session.user.roles.includes('车间主管')">
      <select v-model="team">
        <option
          v-for="t in session.user.teams" :key="t.id"
          :value="t.id"
        >
          {{ t.name }}
        </option>
      </select><button
        :disabled="busy||!filters.day"
        @click="run(generate)"
      >
        生成所选班组日报
      </button>
    </template><details
      v-for="r in daily"
      :key="r.team"
    >
      <summary>{{ r.business_day }} · {{ r.team }} · v{{ r.version }} · {{ r.status }}</summary><pre>{{ JSON.stringify(JSON.parse(r.snapshot),null,2) }}</pre>
    </details>
  </section>
  <section class="panel block">
    <h2>自然语言查报表</h2><p>支持“批次首次合格率”“最终合格率”“不良数”；只使用日期和授权车间，查询结果不修改业务数据。</p><input
      v-model="question"
      maxlength="80"
    ><button
      :disabled="busy"
      @click="run(ask)"
    >
      提问
    </button><p v-if="answer">
      {{ answer.day }} · {{ answer.template }} · 数据源 {{ answer.source }} · {{ answer.rows.length }} 条
    </p><p v-for="r in answer?.rows" :key="r.batch">
      {{ r.batch }}：{{ r.value }}
    </p>
  </section>
</template>

