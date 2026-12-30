"""Générateur déterministe, sans accès réseau ni base de données."""
import json, random, uuid, argparse
from pathlib import Path
p=argparse.ArgumentParser(); p.add_argument('--output',required=True); p.add_argument('--count',type=int,default=10000); a=p.parse_args()
if not 1 <= a.count <= 100000: p.error('count hors limites')
r=random.Random(1301); banks=[f'DEMO-{c}-{i:02}' for c in ('CM','CF','CG','GA','GQ','TD') for i in (1,2)]
with Path(a.output).open('x',encoding='utf-8') as f:
 for i in range(a.count):
  row=dict(simulation_only=True,id=str(uuid.uuid5(uuid.NAMESPACE_URL,f'urn:sigec:perf:{i}')),reference=f'PERF-{i:06}',institution=banks[i%12],currency='EUR',amount=f'{r.randint(100,1000000)}.00',type='EXPORT' if i%2==0 else 'IMPORT')
  f.write(json.dumps(row)+'\n')
