#!/usr/bin/env python3
"""Summarise IdleBench CSV runs and validate zero-player samples."""
import argparse, csv, json, math, statistics as st
from pathlib import Path

def percentile(values, q):
    values = sorted(values)
    if not values:
        return float('nan')
    return values[max(0, min(len(values)-1, math.ceil(q*len(values))-1))]

def summarise(path):
    rows = list(csv.DictReader(path.open(encoding='utf-8')))
    if not rows:
        raise ValueError(f'no samples: {path}')
    if any(int(r['players']) != 0 for r in rows):
        raise ValueError(f'non-empty samples: {path}')
    def col(name): return [float(r[name]) for r in rows]
    p50s, p95s, p99s = col('mspt_p50'), col('mspt_p95'), col('mspt_p99')
    tps1 = col('tps_1m')
    rss = col('rss_mb')
    return {
        'file': path.name,
        'samples': len(rows),
        'mspt_p50_median': st.median(p50s),
        'mspt_p50_max': max(p50s),
        'mspt_p95_median': st.median(p95s),
        'mspt_p95_max': max(p95s),
        'mspt_p99_median': st.median(p99s),
        'mspt_p99_max': max(p99s),
        'mspt_avg_median': st.median(col('mspt_avg')),
        'tps1_min': min(tps1),
        'tps1_median': st.median(tps1),
        'rss_max_mb': max(rss),
        'rss_start_mb': rss[0],
        'rss_growth_pct': (rss[-1] - rss[0]) / rss[0] * 100.0,
        'loaded_chunks_max': max(int(r['loaded_chunks']) for r in rows),
        'game_time_start': rows[0]['world_game_time'],
        'game_time_end': rows[-1]['world_game_time'],
    }

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('paths', nargs='+')
    ap.add_argument('--out', type=Path)
    ap.add_argument('--json', type=Path)
    args = ap.parse_args()
    results = []
    for p in map(Path, args.paths):
        for f in sorted(p.glob('*.csv')) if p.is_dir() else [p]:
            try:
                results.append(summarise(f))
            except Exception as e:
                print(f'SKIP {f}: {e}')
    if not results:
        raise SystemExit('no valid runs')
    if args.out:
        with args.out.open('w', newline='', encoding='utf-8') as f:
            w = csv.DictWriter(f, fieldnames=list(results[0].keys()))
            w.writeheader(); w.writerows(results)
    if args.json:
        args.json.write_text(json.dumps(results, indent=2))
    for r in results:
        print(f"{r['file']}: p50med={r['mspt_p50_median']:.4f} p95med={r['mspt_p95_median']:.4f} p95max={r['mspt_p95_max']:.4f} p99med={r['mspt_p99_median']:.4f} tps1min={r['tps1_min']:.2f} rss={r['rss_max_mb']:.0f}MB growth={r['rss_growth_pct']:.1f}% chunks={r['loaded_chunks_max']}")

if __name__ == '__main__':
    main()
