"""Replay A01's simulated readings through the local Compose MQTT broker."""
import argparse
import json
import subprocess
from datetime import datetime, timedelta
from pathlib import Path
from uuid import NAMESPACE_URL, uuid5

ROOT = Path(__file__).resolve().parents[1]
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--stage', choices=['burst', 'replay', 'recover', 'again', 'all'], default='all')
parser.add_argument('--base', type=int, default=1000, help='sequence offset for this run')
parser.add_argument('--start', default='2026-12-15T09:08:00+08:00')
args = parser.parse_args()
start = datetime.fromisoformat(args.start)
if start.tzinfo is None or args.base < 1:
    parser.error('Use an offset-aware start time and a positive sequence offset')

def reading(label, seq, seconds, value):
    return dict(eventId=str(uuid5(NAMESPACE_URL, f'scc/A01/{args.base}/{label}')),
                deviceCode='A01', seq=args.base + seq,
                timestamp=(start + timedelta(seconds=seconds)).isoformat(), temperature=value)

burst = [reading(str(i), i, i-1, 75) for i in range(1, 11)]
stages = {'burst': burst, 'replay': [burst[-1], reading('late', 0, -1, 68)],
          'recover': [reading('recover', 11, 600, 70)], 'again': [reading('again', 12, 2220, 76)]}
rows = sum(stages.values(), []) if args.stage == 'all' else stages[args.stage]
wire = ''.join(json.dumps(row) + '\n' for row in rows)
subprocess.run(['docker','compose','exec','-T','mqtt','mosquitto_pub','-h','localhost','-q','1',
                '-t','factory/1/devices/A01/telemetry','-l'],cwd=ROOT,input=wire.encode(),check=True)
print(f'Published {len(rows)} messages, stage={args.stage}, base={args.base}')
