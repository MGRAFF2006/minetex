#!/usr/bin/env python3
"""Choose the Minecraft targets a CI run builds.

Manual runs build every catalog target, and so does a push unless it changes
only documentation, evidence or development-only fixtures. A pull request builds:
- nothing when it changes only documentation, evidence or development-only
  client fixtures, which the CI build never compiles;
- one representative per source-overlay chain, plus every catalog entry it
  adds or changes, when it changes compiled sources or the catalog;
- every target when it changes anything else (build logic, workflow, ...),
  because Gradle files contain version-specific branches.

Usage:
  ci-matrix.py --all
  ci-matrix.py --pull-request <rev>   # PR merge commit: <rev> is HEAD^1
  ci-matrix.py --push <rev>           # <rev> is the previous branch tip
Prints `minecraft=<JSON list>` for $GITHUB_OUTPUT and the reason on stderr.
"""
from fnmatch import fnmatchcase
from pathlib import Path
import json
import subprocess
import sys

CATALOGS = ['versions.json', 'compat/versions.json']

# Not compiled by `gradlew build` in CI, so a build gives no signal for them.
NO_BUILD = [
    '*.md', 'assets/*', 'compat/evidence/*', 'compat/audits/*',
    'smoke/*', '*-smoke/*',  # dev-only client fixtures (-Psmoke, -PsignSmoke, ...)
    'scripts/test-*', 'scripts/verify-*', 'scripts/install-*',  # local tooling
]

# Compiled sources outside the catalog's overlay directories. Their build
# logic files (fabric/build.gradle, forge/build.gradle) are not listed here.
SOURCES = ['core/', 'document/', 'fabric/src/', 'forge/src/']


def load_catalog(read):
    """Merge the catalogs; read(path) returns file text or None if missing."""
    catalog = {}
    for path in CATALOGS:
        text = read(path)
        if text is not None:
            catalog.update(json.loads(text))
    return catalog


def overlays(target):
    sets = target.get('source_set', [])
    return sets if isinstance(sets, list) else [sets]


def representatives(catalog):
    """One target per distinct overlay chain: the first with the most loaders."""
    chosen = {}
    for version, target in catalog.items():
        chain = tuple(overlays(target))
        loaders = len(target.get('loaders', ['fabric', 'forge']))
        if chain not in chosen or loaders > chosen[chain][1]:
            chosen[chain] = (version, loaders)
    return {version for version, _ in chosen.values()}


def select(old_catalog, new_catalog, changed):
    """Return (targets in catalog order, reason) for a pull request."""
    source_dirs = SOURCES + ['document-client/'] + sorted(
        {directory + '/' for target in new_catalog.values() for directory in overlays(target)})
    build_logic, sources, catalog_changed = [], False, False
    for path in changed:
        if any(fnmatchcase(path, pattern) for pattern in NO_BUILD):
            continue
        if path in CATALOGS:
            catalog_changed = True
        elif any(path.startswith(directory) for directory in source_dirs):
            sources = True
        else:
            build_logic.append(path)

    if build_logic:
        return list(new_catalog), 'build logic changed: ' + ', '.join(build_logic[:5])
    selected, reasons = set(), []
    if sources:
        selected |= representatives(new_catalog)
        reasons.append('sources changed: one target per overlay chain')
    if catalog_changed:
        edited = {v for v, t in new_catalog.items() if old_catalog.get(v) != t}
        selected |= edited
        reasons.append('catalog entries changed: ' + (', '.join(sorted(edited)) or 'none'))
    if not reasons:
        reasons.append('only documentation, evidence or dev-only fixtures changed')
    return [v for v in new_catalog if v in selected], '; '.join(reasons)


def needs_build(changed):
    return not all(any(fnmatchcase(path, pattern) for pattern in NO_BUILD) for path in changed)


def git(*args):
    return subprocess.run(['git', *args], check=True, capture_output=True, text=True).stdout


def main(argv):
    root = Path(__file__).resolve().parent.parent
    new_catalog = load_catalog(lambda p: (root / p).read_text() if (root / p).exists() else None)
    if argv == ['--all']:
        targets, reason = list(new_catalog), 'full matrix'
    elif len(argv) == 2 and argv[0] in ('--pull-request', '--push'):
        base = argv[1]

        def read_base(path):
            try:
                return git('-C', str(root), 'show', f'{base}:{path}')
            except subprocess.CalledProcessError:
                return None
        changed = git('-C', str(root), 'diff', '--name-only', '--no-renames', base, 'HEAD').split()
        if argv[0] == '--pull-request':
            targets, reason = select(load_catalog(read_base), new_catalog, changed)
        elif needs_build(changed):
            targets, reason = list(new_catalog), 'full matrix for a push'
        else:
            targets, reason = [], 'push changes only documentation, evidence or dev-only fixtures'
    else:
        sys.exit(__doc__)
    print(f'{len(targets)} target(s): {reason}', file=sys.stderr)
    print('minecraft=' + json.dumps(targets))


if __name__ == '__main__':
    main(sys.argv[1:])
