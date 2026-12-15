"""Exercise the release demo on a fresh local Compose project (mutates demo data)."""
import argparse
import json
import os
from pathlib import Path
import subprocess
import sys
import time
from urllib.request import Request, urlopen
from uuid import uuid4

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--project', required=True, help='fresh Compose project with no repairs')
parser.add_argument('--port', type=int, default=15178)
args = parser.parse_args()
root = Path(__file__).resolve().parents[1]
password = os.environ.get('DEMO_PASSWORD') or next(line.split('=', 1)[1] for line in (root/'.env').read_text(encoding='utf-8-sig').splitlines() if line.startswith('DEMO_PASSWORD='))
base = f'http://127.0.0.1:{args.port}/api'
started = time.monotonic()

def call(path, token='', body=None, command=False):
    headers = {'Content-Type':'application/json'}
    if token:
        headers['Authorization'] = 'Bearer ' + token
    if command:
        headers['Idempotency-Key'] = str(uuid4())
    request = Request(base+path, headers=headers, data=None if body is None else json.dumps(body).encode())
    with urlopen(request, timeout=60) as response:
        return json.load(response)

def login(name):
    return call('/auth/login', body={'username':name, 'password':password})['token']

planner, supervisor, repair, other = map(login, ['planner.a','supervisor.a','repair.a','quality.b'])
assert not call('/repairs', supervisor), 'Use a fresh rehearsal database'
code = 'DEMO-' + uuid4().hex[:8].upper()
call('/orders', planner, dict(code=code,batch=code,workshopId=1,quantity=1), True)
for version,state in enumerate(['RELEASED','RUNNING']):
    call('/orders/'+code+'/transitions', planner, dict(state=state, version=version), True)
assert call('/batches/BATCH-A-001',supervisor)['firstPassRate'] == 90
assert [e['passed'] for e in call('/boards/SN-A-010',supervisor)['history']] == [False,True]
assert call('/reports/quality',other)['batches'] == []
subprocess.run([sys.executable,str(root/'simulator/replay.py'),'--stage','all'], check=True,
               env={**os.environ,'COMPOSE_PROJECT_NAME':args.project})
for _ in range(40):
    tickets = call('/repairs',repair)
    if len(tickets)==2:
        break
    time.sleep(.25)
assert len(tickets)==2
ticket = min(t['ticket_id'] for t in tickets)
path = f'/repairs/{ticket}'
call(path+'/actions', repair, dict(action='CLAIM',version=0))
answer = call(path+'/advice', repair, dict(question='风扇滤网积尘和进风口堵塞应该怎么排查？'))
call(path+'/actions', repair, dict(action='SUBMIT',version=1,cause='滤网积尘',treatment='清理后复测'))
before = call('/reports/quality',supervisor)['workshops'][0]['openTickets']
call(path+'/actions', supervisor, dict(action='APPROVE',version=2))
after = call('/reports/quality',supervisor)['workshops'][0]['openTickets']
assert (before,after)==(2,1)
print(json.dumps(dict(firstPassRate=90,openBefore=before,openAfter=after,advice=answer['status'],
                      citedSections=[c['manualId']+' §'+c['section'] for c in answer['citations']], elapsedSeconds=round(time.monotonic()-started,1)), ensure_ascii=False))
assert answer['status']=='SUPPORTED' and any(c['manualId']=='A-COOL' for c in answer['citations'])
