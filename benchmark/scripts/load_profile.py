#!/usr/bin/env python3
"""Anarchy load profile: 200 TNT, 500 armor stands, redstone rig, 10 bots."""
import argparse, sys, time
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
from rcon import Rcon

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--port', type=int, required=True)
    ap.add_argument('--label', required=True)
    ap.add_argument('--password', default='benchpass')
    args = ap.parse_args()
    rc = Rcon(port=args.port, password=args.password)
    try:
        print(rc.command('list').strip(), flush=True)
        print(rc.command(f'idlebench start {args.label}'), flush=True)
        print(rc.command('idlebench tnt 200'), flush=True)
        time.sleep(10)
        print(rc.command('idlebench spawn 500'), flush=True)
        print(rc.command('idlebench redstone'), flush=True)
        time.sleep(110)
        print(rc.command('idlebench stop'), flush=True)
    finally:
        rc.close()

if __name__ == '__main__':
    main()
