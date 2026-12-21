#!/usr/bin/env python3
"""Validate prepared M68 iPhone 2G firmware assets before QEMU launch."""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path


def fail(message: str) -> int:
    print(f"ERROR: {message}", file=sys.stderr)
    return 1


def main() -> int:
    parser = argparse.ArgumentParser(
        description="Check FirmwareKit output for iPhone 2G / iPhone OS 1.0."
    )
    parser.add_argument("dev_dir", type=Path, help="FirmwareKit output directory (DEV)")
    parser.add_argument("--bootrom", type=Path, required=True,
                        help="S5L8900 bootrom file for the original iPhone")
    args = parser.parse_args()

    dev = args.dev_dir
    required_files = ("iBoot.bin", "nor.bin", "device.lock.json")
    for name in required_files:
        path = dev / name
        if not path.is_file() or path.stat().st_size == 0:
            return fail(f"missing or empty required file: {path}")

    nand = dev / "nand"
    if not nand.is_dir() or not any(p.is_file() and p.stat().st_size for p in nand.rglob("*")):
        return fail(f"missing or empty NAND image directory: {nand}")

    if not args.bootrom.is_file() or args.bootrom.stat().st_size == 0:
        return fail(f"missing or empty S5L8900 bootrom: {args.bootrom}")

    try:
        lock = json.loads((dev / "device.lock.json").read_text(encoding="utf-8"))
    except (OSError, UnicodeError, json.JSONDecodeError) as exc:
        return fail(f"cannot read device.lock.json: {exc}")

    machine = lock.get("machine") if isinstance(lock, dict) else None
    if not isinstance(machine, dict):
        return fail("device.lock.json has no machine object")
    for key in ("imei", "wifi-mac"):
        if not isinstance(machine.get(key), str) or not machine[key].strip():
            return fail(f"device.lock.json is missing machine.{key}")

    print("M68 firmware assets look structurally complete.")
    print(f"  DEV: {dev.resolve()}")
    print(f"  bootrom: {args.bootrom.resolve()}")
    print("  target: iPhone1,1 / M68AP / iPhone OS 1.0 (1A543a)")
    print("Note: validation does not prove that firmware will boot.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
