<script setup>
import {ref,onMounted,reactive} from 'vue';
import {api} from './session.js';
import {feedback} from './production.js';
const users=ref([]),teams=ref([]),events=ref([]),err=ref(''),target=ref('');
const form=reactive({username:'',displayName:'',password:'',role:'OPERATOR',teamId:null});
async function load(){[users.value,teams.value,events.value]=await Promise.all(['/admin/users','/admin/teams','/admin/outbox'].map(p=>api(p)));form.teamId??=teams.value[0]?.id;}
async function run(fn){try{err.value='';await fn();await load();}catch(e){err.value=feedback(e);}}
function post(path,body){return api(path,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(body)});}
async function save(){await post(target.value?`/admin/users/${target.value}/grants`:'/admin/users',target.value?{role:form.role,teamId:form.teamId}:form);form.password='';target.value='';}
onMounted(()=>run(async()=>{}));
</script>
<template>
  <h1>组织与授权</h1><p role="alert">
    {{ err }}
  </p><section class="panel block">
    <h2>成员与数据范围</h2><table>
      <thead><tr><th>成员</th><th>角色</th><th>授权班组</th><th>状态</th></tr></thead><tbody>
        <tr
          v-for="u in users"
          :key="u.username"
        >
          <td>{{ u.display_name }} · {{ u.username }}</td><td>{{ u.roles }}</td><td>{{ u.teams }}</td><td>
            <button @click="run(()=>post(`/admin/users/${u.username}/enabled?value=${!u.enabled}`))">
              {{ u.enabled?'停用':'启用' }}
            </button>
          </td>
        </tr>
      </tbody>
    </table>
  </section>
  <form
    class="panel block formgrid"
    @submit.prevent="run(save)"
  >
    <h2>成员配置</h2><label>操作对象<select v-model="target"><option value="">新建账号</option><option
      v-for="u in users"
      :key="u.username"
    >{{ u.username }}</option></select></label><template v-if="!target">
      <label>账号<input
        v-model="form.username"
        required
      ></label><label>姓名<input
        v-model="form.displayName"
        required
      ></label><label>初始密码<input
        v-model="form.password"
        type="password"
        minlength="8"
        required
      ></label>
    </template><label>授权角色<select v-model="form.role"><option
      v-for="r in ['OPERATOR','TEAM_LEAD','QUALITY','PLANNER','REPAIR','SUPERVISOR']"
      :key="r"
    >{{ r }}</option></select></label><label>班组<select v-model="form.teamId"><option
      v-for="t in teams"
      :key="t.id"
      :value="t.id"
    >{{ t.factory }} / {{ t.workshop }} / {{ t.name }}</option></select></label><button class="primary">
      {{ target?'追加授权':'创建成员' }}
    </button>
  </form>
  <section class="panel block">
    <h2>派单事件</h2><p v-if="!events.length">
      暂无事件
    </p><p
      v-for="e in events"
      :key="e.event_id"
    >
      告警 {{ e.aggregate_id }} · {{ e.status }} · {{ e.attempts }} 次发布 <button
        v-if="e.status==='DEAD'"
        @click="run(()=>post(`/admin/outbox/${e.event_id}/replay`))"
      >
        重新投递
      </button>
    </p>
  </section>
</template>
