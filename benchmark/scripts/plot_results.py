#!/usr/bin/env python3
"""Generate comparison graphs for the idle benchmark."""
from pathlib import Path
import csv, statistics as st
import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt

ROOT = Path(__file__).resolve().parents[1]
R = ROOT / 'results' / 'idle'
OUT = ROOT / 'results' / 'graphs'
OUT.mkdir(parents=True, exist_ok=True)

runs = {
    'Leaf stock (worst)': R / 'leaf-stock-r2.csv',
    'Paper stock (worst)': R / 'paper-r2.csv',
    'Leaf + configs (worst)': R / 'leaf-configs-r1.csv',
    'Optimized code (worst)': R / 'leaf-optimized-code-r2.csv',
    'Optimized + anarchy config (worst)': R / 'leaf-optimized-config-r1.csv',
}

def rows(path):
    with path.open(encoding='utf-8') as f:
        return list(csv.DictReader(f))

def vals(rs, key):
    return [float(r[key]) for r in rs]

# Bar chart: median of per-sample p50 and p95 (worst repeat)
labels = list(runs)
p50 = [st.median(vals(rows(p), 'mspt_p50')) for p in runs.values()]
p95 = [st.median(vals(rows(p), 'mspt_p95')) for p in runs.values()]
x = range(len(labels))
fig, ax = plt.subplots(figsize=(11, 5))
ax.bar([i-0.18 for i in x], p50, width=0.36, label='MSPT p50 (median of 5s samples)')
ax.bar([i+0.18 for i in x], p95, width=0.36, label='MSPT p95')
ax.set_xticks(list(x)); ax.set_xticklabels(labels, rotation=20, ha='right')
ax.set_ylabel('ms'); ax.set_title('Empty-server MSPT: worst of two 2-minute runs')
ax.legend(); ax.grid(axis='y', alpha=0.3); fig.tight_layout()
fig.savefig(OUT / 'mspt-comparison.png', dpi=150); plt.close(fig)

# Time series for each scenario
fig, axes = plt.subplots(3, 2, figsize=(12, 9), sharex=True)
for ax, (label, path) in zip(axes.flat, runs.items()):
    rs = rows(path)
    t = [float(r['elapsed_s']) for r in rs]
    ax.plot(t, vals(rs, 'mspt_p50'), label='p50', lw=1.3)
    ax.plot(t, vals(rs, 'mspt_p95'), label='p95', lw=1.0)
    ax.plot(t, vals(rs, 'mspt_p99'), label='p99', lw=0.8, alpha=0.7)
    ax.set_title(label); ax.set_ylabel('ms'); ax.grid(alpha=0.3); ax.legend(fontsize=8)
axes[-1,0].set_xlabel('seconds'); axes[-1,1].set_xlabel('seconds')
fig.suptitle('MSPT over a 2-minute empty-server run'); fig.tight_layout()
fig.savefig(OUT / 'mspt-timeseries.png', dpi=150); plt.close(fig)

# TPS per scenario
fig, ax = plt.subplots(figsize=(11, 4))
for label, path in runs.items():
    rs = rows(path); ax.plot([float(r['elapsed_s']) for r in rs], vals(rs, 'tps_1m'), label=label, lw=1.1)
ax.set_ylim(19.0, 20.15); ax.set_xlabel('seconds'); ax.set_ylabel('TPS (1m)'); ax.set_title('TPS during empty-server runs')
ax.grid(alpha=0.3); ax.legend(fontsize=7, ncol=2); fig.tight_layout()
fig.savefig(OUT / 'tps-comparison.png', dpi=150); plt.close(fig)

# RSS comparison
fig, ax = plt.subplots(figsize=(11, 4))
for label, path in runs.items():
    rs = rows(path); ax.plot([float(r['elapsed_s']) for r in rs], vals(rs, 'rss_mb'), label=label, lw=1.1)
ax.set_xlabel('seconds'); ax.set_ylabel('RSS, MB'); ax.set_title('RSS during empty-server runs')
ax.grid(alpha=0.3); ax.legend(fontsize=7, ncol=2); fig.tight_layout()
fig.savefig(OUT / 'rss-comparison.png', dpi=150); plt.close(fig)
print('graphs written to', OUT)
