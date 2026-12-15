import http from 'k6/http';
import { check } from 'k6';
export const options = {vus:4, duration:'20s',summaryTrendStats:['min','med','p(95)','p(99)','max','count'],thresholds:{http_req_failed:['rate==0']}};
export function setup(){const url=__ENV.BASE+'/api';const r=http.post(url+'/auth/login',JSON.stringify({username:'supervisor.a',password:__ENV.DEMO_PASSWORD}),{headers:{'Content-Type':'application/json'}});if(r.status!==200)throw Error('login failed');const token=r.json('token');for(let i=0;i<20;i++)query(token);return token;}
function query(token){return http.get(__ENV.BASE+'/api/insights?day=2026-12-15',{headers:{Authorization:'Bearer '+token},tags:{endpoint:'summary'}});}
export default function(token){const r=query(token);check(r,{'correct seed yield':res=>res.status===200&&Number(res.json('quality.0.first_rate'))===90});}
