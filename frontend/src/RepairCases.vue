<script setup>
import {ref,onMounted} from 'vue';import {api} from './session.js';import {feedback} from './production.js';
const props=defineProps({ticket:Number}),cases=ref([]),error=ref('');
async function load(){try{cases.value=await api(`/repairs/${props.ticket}/cases`);}catch(e){error.value=feedback(e);}}
async function vote(id,adopted){try{await api(`/repairs/${props.ticket}/cases/${id}?adopted=${adopted}`,{method:'POST'});await load();}catch(e){error.value=feedback(e);}}onMounted(load);
</script><template>
  <section class="panel block">
    <h2>相似案例参考</h2><p>同型号、同告警类型、主管已确认；不是当前故障的诊断结论。</p><p role="alert">
      {{ error }}
    </p><p v-if="!cases.length">
      当前授权范围内暂无匹配案例。
    </p><article
      v-for="c in cases"
      :key="c.id"
    >
      <b>维修单 #{{ c.id }} · {{ c.model_code }} / {{ c.kind }}</b><p>{{ c.closed_at }} · 确认原因：{{ c.cause }} · 处置：{{ c.treatment }}</p><button @click="vote(c.id,true)">
        采纳参考
      </button><button @click="vote(c.id,false)">
        忽略
      </button> {{ c.adopted==null?'未反馈':c.adopted?'已采纳':'已忽略' }}
    </article>
  </section>
</template>
