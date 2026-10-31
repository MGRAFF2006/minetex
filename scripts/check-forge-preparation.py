#!/usr/bin/env python3
"""Reject known partial Forge decompilation output before accepting a build."""
import os
from pathlib import Path
import re
import sys
import zipfile

minecraft_version = sys.argv[1]
gradle_cache = Path(os.environ.get('GRADLE_USER_HOME', Path.home() / '.gradle'))
mcp_cache = gradle_cache / 'caches/minecraftforge/forgegradle/mavenizer/caches/forge/.global/mcp'
failure = re.compile(
    r'java\.lang\.OutOfMemoryError:|couldn.t be decompiled|'
    r'Process returned non-zero exit value:', re.IGNORECASE)
invalid = []
for log in mcp_cache.glob(f'{minecraft_version}-*/forge/*/decompile/log.txt'):
    if failure.search(log.read_text(errors='replace')):
        invalid.append((log, 'decompiler failure'))
        continue
    # MCP publishes this stage output only after the decompiler exits successfully.
    # A partial decompile/decompile.jar in its work directory is not that output.
    output = log.parent.parent / 'decompile.jar'
    try:
        with zipfile.ZipFile(output) as sources:
            if not any(name.endswith('.java') for name in sources.namelist()):
                invalid.append((log, 'published source archive has no Java sources'))
    except (OSError, zipfile.BadZipFile):
        invalid.append((log, 'published source archive is missing or invalid'))
if invalid:
    for log, reason in invalid:
        print(f'Invalid Forge preparation: {log} ({reason})', file=sys.stderr)
    sys.exit('Quarantine the failed decompile output and retry with sufficient memory.')
