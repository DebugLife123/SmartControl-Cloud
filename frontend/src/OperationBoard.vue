<script setup>
import {ref} from 'vue';
import {command,feedback} from './production.js';
const props=defineProps({order:Object});const emit=defineEmits(['refresh']);
const send=command(),busy=ref(false),error=ref(''),drag=ref(null);
const states={WAITING:'待开工',RUNNING:'执行中',WAITING_INSPECTION:'待检',PAUSED:'已暂停',REWORK:'待返工',COMPLETED:'已完成'};
const moves={WAITING:{RUNNING:'START'},RUNNING:{WAITING_INSPECTION:'COMPLETE',PAUSED:'PAUSE'},PAUSED:{RUNNING:'RESUME'},WAITING_INSPECTION:{COMPLETED:'PASS',REWORK:'FAIL'},REWORK:{RUNNING:'REWORK_START'}};
async function move(op,to){if(!op||busy.value)return;const action=moves[op.state]?.[to];if(!action){error.value='不允许该状态流转';return;}busy.value=true;error.value='';try{await send(`/orders/${props.order.code}/operations/${op.id}/actions`,{action,version:op.version});emit('refresh');}catch(e){error.value=feedback(e);if(e.status===409)emit('refresh',error.value);}finally{busy.value=false;drag.value=null;}}
</script>
<template>
  <section class="panel block">
    <h2>工序执行看板</h2><p>按路线顺序执行。拖动卡片或使用卡片内按钮提交同一操作。</p><p role="alert">
      {{ error }}
    </p><div class="lanes">
      <section
        v-for="(name,state) in states"
        :key="state"
        @dragover.prevent
        @drop.prevent="move(drag,state)"
      >
        <strong>{{ name }}</strong><article
          v-for="o in order.operations.filter(x=>x.state===state)"
          :key="o.id"
          :draggable="order.state==='RUNNING'&&!busy"
          @dragstart="drag=o"
          @dragend="drag=null"
        >
          <b>{{ o.seq }} · {{ o.name }}</b><small>{{ o.role_code }} · v{{ o.version }}</small><button
            v-for="(_,to) in moves[state]"
            :key="to"
            :disabled="busy||order.state!=='RUNNING'"
            @click="move(o,to)"
          >
            转{{ states[to] }}
          </button>
        </article>
      </section>
    </div>
  </section>
</template>
<style scoped>.lanes{display:grid;grid-template-columns:repeat(6,minmax(140px,1fr));gap:10px;overflow-x:auto}.lanes section{background:#f1f5f9;padding:12px;min-height:110px}.lanes article{margin-top:10px;padding:10px;background:white;border-left:3px solid #1958ec}.lanes small{display:block;margin:6px 0}.lanes button{margin:2px}</style>
