#!/usr/bin/env python3
"""Summarize ORT kernel events; summed operator time is not end-to-end wall time."""
import argparse
from collections import defaultdict
import json
from pathlib import Path

parser = argparse.ArgumentParser()
parser.add_argument('profile', type=Path)
args = parser.parse_args()
events = json.loads(args.profile.read_text())
groups = defaultdict(list)
for event in events:
    details = event.get('args', {})
    if event.get('cat') != 'Node' or not event.get('name', '').endswith('_kernel_time'):
        continue
    groups[(details.get('provider', 'unknown'), details.get('op_name', 'unknown'))].append(event.get('dur', 0))
total = sum(sum(times) for times in groups.values())
rows = []
for (provider, operator), times in groups.items():
    rows.append(dict(provider=provider, operator=operator, calls=len(times),
                     total_ms=round(sum(times) / 1000, 3),
                     mean_ms=round(sum(times) / len(times) / 1000, 3),
                     kernel_time_percent=round(100 * sum(times) / total, 2) if total else 0))
runs = [e['dur'] / 1000 for e in events if e.get('name') == 'model_run' and 'dur' in e]
print(json.dumps(dict(profile=str(args.profile), profiled_runs=len(runs),
                     mean_profiled_run_ms=sum(runs) / len(runs) if runs else None,
                     note='Profiling overhead included; operator sum is not wall time.',
                     operators=sorted(rows, key=lambda row: row['total_ms'], reverse=True)), indent=2))
