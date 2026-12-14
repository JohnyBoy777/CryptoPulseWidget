#!/usr/bin/env python3
"""Turns the interesting part of a failed Gradle log into GitHub annotations,
so the compiler errors can be read without opening the full log."""
import re
import sys

with open(sys.argv[1], encoding="utf-8", errors="replace") as f:
    lines = f.read().splitlines()

PREFIX = re.compile(r"/home/runner/work/[^/]+/[^/]+/")
START = re.compile(r"error:|\* What went wrong:|Execution failed for task|AAPT:|Manifest merger failed", re.I)


def esc(s):
    return s.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")


blocks = []
i = 0
while i < len(lines):
    if START.search(lines[i]):
        block = [PREFIX.sub("", lines[i])]
        j = i + 1
        while j < len(lines) and len(block) < 6 and lines[j].strip() and not START.search(lines[j]):
            block.append(PREFIX.sub("", lines[j]))
            j += 1
        blocks.append("\n".join(block))
        i = j
    else:
        i += 1

# Remove exact repeats (Gradle prints the same error twice).
seen = set()
unique = []
for b in blocks:
    if b not in seen:
        seen.add(b)
        unique.append(b)

messages = []
current = ""
for b in unique:
    if current and len(current) + len(b) > 1700:
        messages.append(current)
        current = ""
    current += ("\n\n" if current else "") + b
if current:
    messages.append(current)

messages = messages[:8]
tail = "\n".join(PREFIX.sub("", l) for l in lines[-25:])
messages.append("Конец лога:\n" + tail)

print("Found %d error blocks" % len(unique))
for n, m in enumerate(messages, 1):
    print("::error title=Gradle %d/%d::%s" % (n, len(messages), esc(m)))
