#!/usr/bin/env python3
"""The table of sessions in docs/TESTS.md, from the log zips the app exports or sends.

    python3 tools/log_summary.py <log zip or folder> [...]

A session that is in several zips counts once. Sessions under a minute are left out, and so is
the first minute of the others: that is loading and menus. Reads only the zips' text files.
"""
import re
import statistics
import sys
import zipfile
from datetime import datetime, timedelta
from pathlib import Path

FPS = re.compile(r"\[(\d{4}-\d\d-\d\d \d\d:\d\d:\d\d)\.\d+\].*GAME FPS: ([\d.]+) \(avg [\d.]+ ms, "
                 r"worst ([\d.]+) ms\) \[session (\d+):(\d+)\]")
SESSION = re.compile(r"(\d{4}-\d\d-\d\d \d\d:\d\d:\d\d)  (.*)")
SKIP = 60  # seconds


def value(settings, name):
    match = re.search(rf"(?:^|\| ){name}: ([^|]+)", settings)
    return match[1].strip() if match else "?"


def read(paths):
    """Per device: its FPS lines by time, and the settings of its sessions by start time."""
    devices = {}
    zips = [z for p in map(Path, paths) for z in (sorted(p.rglob("*.zip")) if p.is_dir() else [p])]
    for path in zips:
        with zipfile.ZipFile(path) as logs:
            texts = {n: logs.read(n).decode(errors="replace") for n in logs.namelist()
                     if n.endswith((".log", "report.txt", "sessions.txt"))}
        report = next((t for n, t in texts.items() if n.endswith("report.txt")), "")
        device = re.search(r"^Device: (.+)$", report, re.M)
        lines, starts = devices.setdefault(device[1] if device else "?", ({}, {}))
        for name, text in texts.items():
            if name.endswith("sessions.txt"):
                starts.update(m.groups() for m in map(SESSION.match, text.splitlines()) if m)
            elif name.endswith(".log"):
                for m in filter(None, map(FPS.match, text.splitlines())):
                    lines[m[1]] = float(m[2]), float(m[3]), int(m[4]) * 60 + int(m[5])
    return devices


def sessions(lines):
    session = []
    for when in sorted(lines):
        if session and lines[when][2] < session[-1][3]:
            yield session
            session = []
        session.append((when, *lines[when]))
    if session:
        yield session


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    for device, (lines, starts) in read(sys.argv[1:]).items():
        print(f"\n**{device}**\n")
        print("| Started | Minutes | Build | Driver | AA | Performance log | Average | Middle | Slowest 5% | At 58 or more |")
        print("|---|---|---|---|---|---|---|---|---|---|")
        for session in sessions(lines):
            play = [fps for _, fps, _, at in session if at >= SKIP]
            if len(play) < 5:
                continue
            first, at = datetime.fromisoformat(session[0][0]), session[0][3]
            begin = first - timedelta(seconds=at)
            near = [s for s in starts if abs(datetime.fromisoformat(s) - begin) < timedelta(seconds=20)]
            settings = starts[near[-1]] if near else ""
            build = re.search(r"App: build (\d+)", settings)
            play.sort()
            print(f"| {begin:%Y-%m-%d %H:%M} | {session[-1][3] / 60:.1f} | {build[1] if build else ''} | "
                  f"{value(settings, 'GPU driver')} | {value(settings, 'Anti-aliasing')} | "
                  f"{value(settings, 'Performance log')} | {statistics.mean(play):.1f} | "
                  f"{statistics.median(play):.1f} | {play[len(play) // 20]:.1f} | "
                  f"{100 * sum(f >= 58 for f in play) // len(play)}% |")


main()
