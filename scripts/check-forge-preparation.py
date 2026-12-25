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
    r'java\.lang\.OutOfMemoryError:|Process returned non-zero exit value:', re.IGNORECASE)
undecompiled = re.compile(r'couldn.t be decompiled', re.IGNORECASE)


def unpatched_method(stage):
    """Vineflower cannot express some methods; MCP's patch step must supply those."""
    try:
        with zipfile.ZipFile(stage / 'patch/output.jar') as patched:
            sources = [name for name in patched.namelist() if name.endswith('.java')]
            if not sources:
                return 'the patched source archive has no Java sources'
            return next((name for name in sources
                         if undecompiled.search(patched.read(name).decode(errors='replace'))), None)
    except (OSError, zipfile.BadZipFile):
        return 'the patched source archive is missing or invalid'


invalid = []
for log in mcp_cache.glob(f'{minecraft_version}-*/forge/*/decompile/log.txt'):
    text = log.read_text(errors='replace')
    if failure.search(text):
        invalid.append((log, 'decompiler failure'))
        continue
    if undecompiled.search(text):
        method = unpatched_method(log.parent.parent)
        if method:
            invalid.append((log, f'method not decompiled or patched: {method}'))
            continue
    # This is the configured ForgeFlower output in MCP's working directory.
    # A clean log and valid ZIP supplement a successful build, not replace it.
    output = log.parent / 'decompile.jar'
    try:
        with zipfile.ZipFile(output) as sources:
            if not any(name.endswith('.java') for name in sources.namelist()):
                invalid.append((log, 'source archive has no Java sources'))
    except (OSError, zipfile.BadZipFile):
        invalid.append((log, 'source archive is missing or invalid'))
if invalid:
    for log, reason in invalid:
        print(f'Invalid Forge preparation: {log} ({reason})', file=sys.stderr)
    sys.exit('Quarantine the failed decompile output and retry with sufficient memory.')
