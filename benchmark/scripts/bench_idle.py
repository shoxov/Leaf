#!/usr/bin/env python3
"""Run the idle benchmark protocol over RCON and verify the player count is zero."""
import argparse, csv, sys, time
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
from rcon import Rcon

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--port', type=int, default=25575)
    ap.add_argument('--label', required=True)
    ap.add_argument('--runs', type=int, default=2)
    ap.add_argument('--warmup', type=int, default=30)
    ap.add_argument('--measure', type=int, default=125)
    ap.add_argument('--data-dir', required=True)
    ap.add_argument('--password', default='benchpass')
    args = ap.parse_args()
    rc = Rcon(port=args.port, password=args.password)
    try:
        for run in range(1, args.runs + 1):
            label = f'{args.label}-r{run}'
            print(f'[{label}] warmup {args.warmup}s', flush=True)
            time.sleep(args.warmup)
            players = rc.command('list')
            print(players.strip(), flush=True)
            rc.command(f'idlebench start {label}')
            time.sleep(args.measure)
            rc.command('idlebench stop')
            out = Path(args.data_dir) / 'plugins/IdleBench/results' / f'{label}.csv'
            rows = list(csv.DictReader(out.open(encoding='utf-8')))
            bad = [r for r in rows if int(r['players']) != 0]
            print(f'[{label}] samples={len(rows)} non-empty-samples={len(bad)}', flush=True)
            if bad:
                print(f'WARNING: {label} has samples with players; discard it.', flush=True)
            if run < args.runs:
                print(f'[{label}] cooldown {args.warmup}s', flush=True)
                time.sleep(args.warmup)
    finally:
        rc.close()

if __name__ == '__main__':
    sys.exit(main())
