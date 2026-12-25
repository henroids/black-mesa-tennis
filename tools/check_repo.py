#!/usr/bin/env python3
"""Keeps the repository clean. GitHub runs it on every push (.github/workflows/check.yml).

Stops at: files of the game; unused Java members, imports and classes; pictures, fonts and tools
nothing uses; broken links, headings and paths in the documents; engine fixes missing from the
list; a build without an entry in docs/DEVLOG.md or a row in the README; leftover markers.
"""
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OTHERS = "third_party/"  # kept as it came
problems = []
listed = subprocess.run(["git", "ls-files", "--cached", "--others", "--exclude-standard"], cwd=ROOT,
                        check=True, capture_output=True, text=True).stdout.splitlines()
files = [f for f in listed if (ROOT / f).is_file() and not f.startswith(OTHERS)]
TEXT = (".java", ".cpp", ".h", ".py", ".sh", ".ps1", ".cmd", ".md", ".yml", ".gradle", ".xml", ".txt",
        ".json")
text = {f: (ROOT / f).read_text(encoding="utf-8-sig", errors="replace") for f in files if f.endswith(TEXT)}


def used(name, where):
    return len(re.findall(rf"\b{re.escape(name)}\b", where))


# Nothing of the game, and nothing that was built or is secret.
for f in listed:
    if re.search(r"\.(iso|xex|xexp|rpf|apk|so|keystore|jks)$|hotcode|TableTennis-game", f, re.I):
        problems.append(f"{f}: must not be in the repository")

# Java: a member, import or class whose name appears nowhere else.
java = {f: re.sub(r'/\*.*?\*/|//[^\n]*|"(?:\\.|[^"\\\n])*"', '""', t, flags=re.S)
        for f, t in text.items() if f.endswith(".java")}
all_java = "\n".join(java.values())
native = "\n".join(t for f, t in text.items() if f.endswith((".cpp", ".xml")))
MEMBER = re.compile(r"^ {4}(?! |public\b|protected\b|return\b)(?:(?:private|static|final|volatile|native|synchronized)\s+)*"
                    r"[\w.<>\[\], ?]+?\s(\w+)\s*(?:\(|=|;|,)", re.M)
for f, code in java.items():
    for name in re.findall(r"^import (?:static )?[\w.]+\.(\w+);", code, re.M):
        if used(name, code) < 2:
            problems.append(f"{f}: unused import {name}")
    if used(Path(f).stem, all_java + native) < 2:
        problems.append(f"{f}: unused class")
    overrides = set(re.findall(r"@Override\s+(?:\w+\s+)*?[\w.<>\[\]]+\s+(\w+)\(", code))
    for name in sorted(set(MEMBER.findall(code)) - overrides - {Path(f).stem}):
        if used(name, all_java) < 2:
            problems.append(f"{f}: unused {name}")

# Pictures, fonts, tools.
for f in files:
    path = Path(f)
    others = "\n".join(t for g, t in text.items() if g != f)
    if "/res/drawable" in f and not used(path.stem, others):
        problems.append(f"{f}: unused picture")
    if path.suffix in (".ttf", ".png") and "/res/" not in f and path.name not in others:
        problems.append(f"{f}: nothing uses or mentions it")
    if f.startswith("tools/") and path.suffix in (".py", ".sh", ".ps1") and path.name not in others:
        problems.append(f"{f}: nothing uses or mentions it")


# Documents: links, headings, paths.
def anchor(title):
    title = re.sub(r"\[([^\]]*)\]\([^)]*\)", r"\1", title)
    return re.sub(r"[^\w\- ]", "", title.strip().lower()).replace(" ", "-")


documents = {f: t for f, t in text.items() if f.endswith(".md")}
headings = {f: {anchor(h) for h in re.findall(r"^#+ (.+)$", re.sub(r"```.*?```", "", t, flags=re.S), re.M)}
            for f, t in documents.items()}
for f, t in documents.items():
    for target in re.findall(r"\]\((?!https?:)([^)\s]+)\)", t):
        path, _, heading = target.partition("#")
        there = (ROOT / f).parent / path if path else ROOT / f
        if not there.exists():
            problems.append(f"{f}: broken link {target}")
        elif heading and there.suffix == ".md" and \
                heading not in headings[there.resolve().relative_to(ROOT).as_posix()]:
            problems.append(f"{f}: no heading for the link {target}")
    for path in re.findall(r"`((?:\.github|assets|docs|licenses|stage1|stage2|third_party|tools)/[\w./-]+)`", t):
        if not (ROOT / path).exists():
            problems.append(f"{f}: {path} does not exist")

# Every engine fix is in the patch script's list and in HOW_IT_WORKS.
patches = text["stage2/native/patch_sdk_vulkan_fixes.py"]
explained = text.get("docs/HOW_IT_WORKS.md", "")
for fix in sorted(set(re.findall(r'done\.append\("(F\d+)|^#[ -]+(F\d+)\b', patches, re.M))):
    name = "".join(fix)
    if not re.search(rf"^  (F\d+, )*{name}\b", patches, re.M) or not used(name, explained):
        problems.append(f"{name} is missing from the patch script's list or from docs/HOW_IT_WORKS.md")

# Every build since 109 is written up.
build = int(re.search(r"versionName '(\d+)'", text["stage2/app/build.gradle"])[1])
for name, pattern in (("docs/DEVLOG.md", r"\*\*v(\d+)(?:–v?(\d+))?"), ("README.md", r"^\| (\d+)(?: to (\d+))? \|")):
    known = set()
    for first, last in re.findall(pattern, text[name], re.M):
        known |= set(range(int(first), int(last or first) + 1))
    for number in range(109, build + 1):
        if number not in known:
            problems.append(f"{name}: build {number} is missing")

# Leftovers.
for f, t in text.items():
    if f == "tools/check_repo.py" or f.endswith("OFL.txt"):
        continue
    for number, line in enumerate(t.split("\n"), 1):
        if re.match(r"(<{7}|>{7}|={7})( |$)", line) or re.search(r"\b(FIXME|XXX|HACK|TODO)\b", line):
            problems.append(f"{f}:{number}: leftover: {line.strip()[:60]}")
for script in (f for f in files if f.endswith(".sh")):
    result = subprocess.run(["bash", "-n", str(ROOT / script)], capture_output=True, text=True)
    if result.returncode:
        problems.append(f"{script}: {result.stderr.strip()}")

print("\n".join(problems) if problems else f"Clean: {len(files)} files checked")
sys.exit(1 if problems else 0)
