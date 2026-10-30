#!/usr/bin/env python3
"""Reject known partial Forge decompilation output before accepting a build."""
import os
from pathlib import Path
import re
import sys

minecraft_version = sys.argv[1]
gradle_cache = Path(os.environ.get('GRADLE_USER_HOME', Path.home() / '.gradle'))
mcp_cache = gradle_cache / 'caches/minecraftforge/forgegradle/mavenizer/caches/forge/.global/mcp'
failure = re.compile(r'java\.lang\.OutOfMemoryError:|couldn.t be decompiled', re.IGNORECASE)
invalid = []
for log in mcp_cache.glob(f'{minecraft_version}-*/forge/*/decompile/log.txt'):
    if failure.search(log.read_text(errors='replace')):
        invalid.append(log)
if invalid:
    for log in invalid:
        print(f'Invalid Forge preparation: {log}', file=sys.stderr)
    sys.exit('Quarantine the failed decompile output and retry with sufficient memory.')
