#!/usr/bin/env python3
"""Choose the Minecraft targets a CI run builds.

Manual runs build every catalog target, and so does a push unless it changes
only documentation, evidence or development-only fixtures. A pull request builds:
- nothing when it changes only documentation, evidence or development-only
  client fixtures, which the CI build never compiles;
- representatives covering every source-overlay chain and loader build mode
  (normally one target per chain), plus every catalog entry it adds or
  changes, when it changes compiled sources/resources or the catalog;
- every target when it changes anything else (Gradle files, workflow, CI
  scripts, unknown paths), because Gradle files contain version-specific branches.

Usage:
  ci-matrix.py --all
  ci-matrix.py --pull-request <rev>   # PR merge commit: <rev> is HEAD^1
  ci-matrix.py --push <rev>           # <rev> is the previous branch tip
Prints `minecraft=<JSON list>` for $GITHUB_OUTPUT and the reason on stderr.
Exits with an error for a catalog that gradle/targets.gradle would reject.
"""
from fnmatch import fnmatchcase
from pathlib import Path
import json
import posixpath
import subprocess
import sys

PRIMARY, LEGACY = 'versions.json', 'compat/versions.json'
CATALOGS = [PRIMARY, LEGACY]

# Compiled and packaged by every target that uses them (gradle/game-sources.gradle
# adds <overlay>/src/main/{java,resources}); catalog overlays are added per target.
SOURCE_ROOTS = ['core/src/', 'document/src/', 'document-client/src/', 'fabric/src/', 'forge/src/']

# Not compiled by `gradlew build` in CI, so a build gives no signal for them.
# Checked only after SOURCE_ROOTS, so packaged resources never match here.
NO_BUILD = ['*.md', 'assets/*', 'compat/evidence/*', 'compat/audits/*',
            'scripts/test-*', 'scripts/verify-*', 'scripts/install-*']
# Dev-only client fixtures (-Psmoke, -PsignSmoke, ...), never in CI's build.
FIXTURE_DIRS = {'smoke', 'document-smoke', 'inline-smoke', 'sign-smoke'}


def parse_catalog(path, text):
    # Stricter than Gradle's JsonSlurper, which silently keeps the last of
    # duplicate keys: a duplicate is almost certainly an editing mistake.
    def unique(pairs):
        keys = [key for key, _ in pairs]
        duplicates = sorted({key for key in keys if keys.count(key) > 1})
        if duplicates:
            raise ValueError(f'{path}: duplicate keys {duplicates}')
        return dict(pairs)
    catalog = json.loads(text, object_pairs_hook=unique)
    if not isinstance(catalog, dict):
        raise ValueError(f'{path}: expected a JSON object')
    return catalog


def load_catalog(read, strict=True):
    """Merge the catalogs; read(path) returns file text or None if missing.

    strict applies the checks gradle/targets.gradle makes for the head commit.
    A base catalog is only compared against, so it is read leniently."""
    texts = {path: read(path) for path in CATALOGS}
    if texts[PRIMARY] is None:
        if strict:
            raise ValueError(f'{PRIMARY} is missing')
        texts[PRIMARY] = '{}'
    catalog = parse_catalog(PRIMARY, texts[PRIMARY])
    if texts[LEGACY] is not None:
        legacy = parse_catalog(LEGACY, texts[LEGACY])
        duplicates = sorted(catalog.keys() & legacy.keys())
        if duplicates and strict:
            raise ValueError(f'Duplicate Minecraft targets: {duplicates}')
        catalog.update(legacy)
    if strict:
        if not catalog:
            raise ValueError('the catalog has no Minecraft targets')
        for version, target in catalog.items():
            validate(version, target)
    return catalog


def validate(version, target):
    """Mirror gradle/targets.gradle so an invalid catalog cannot skip CI."""
    if not isinstance(target, dict):
        raise ValueError(f'Minecraft {version}: entry must be an object')
    loaders = target.get('loaders', ['fabric', 'forge'])
    if (not isinstance(loaders, list) or not loaders or len(set(map(str, loaders))) != len(loaders)
            or not all(loader in ('fabric', 'forge') for loader in loaders)):
        raise ValueError(f'Invalid loader list for Minecraft {version}')
    if 'forge' in loaders and not target.get('forge'):
        raise ValueError(f'Minecraft {version} selects Forge but has no pinned Forge dependency')
    if 'forge_srg' in target and not isinstance(target['forge_srg'], bool):
        raise ValueError(f'forge_srg must be a boolean for Minecraft {version}')
    if target.get('forge_srg') and ('forge' not in loaders or not target.get('remap')):
        raise ValueError(f'forge_srg requires a mapped Forge target for Minecraft {version}')


def overlays(target):
    # Normalized like Gradle's file resolution: 'compat/mc1182/' is 'compat/mc1182'.
    sets = target.get('source_set', [])
    return [posixpath.normpath(str(d)) for d in (sets if isinstance(sets, list) else [sets])]


def loaders(target):
    return target.get('loaders', ['fabric', 'forge'])


def build_modes(target):
    """What one target's build exercises beyond its sources, per loader."""
    return {(loader, target.get('java'), target.get('remap', False),
             target.get('forge_srg', False) if loader == 'forge' else None,
             target.get('document_mode', False))
            for loader in loaders(target)}


def representatives(catalog):
    """Targets covering every (overlay chain, loader build mode) in the catalog.

    Each chain normally needs one target: the first with the most loaders.
    Further targets are added only for a loader or mode it does not build,
    e.g. a chain split between a Fabric-only and a Forge-only target."""
    by_loader_count = sorted(catalog.items(), key=lambda item: -len(loaders(item[1])))  # stable
    chosen, covered = set(), set()
    for version, target in by_loader_count:
        chain = tuple(overlays(target))
        needed = {(chain, mode) for mode in build_modes(target)} - covered
        if needed:
            chosen.add(version)
            covered |= needed
    return chosen


def same_entry(a, b):
    # Type-sensitive: Gradle accepts `true` but rejects `1` for forge_srg.
    return json.dumps(a, sort_keys=True) == json.dumps(b, sort_keys=True)


def is_no_build(path):
    parts = path.split('/')
    fixture = parts[0] in FIXTURE_DIRS or (
        parts[0] == 'compat' and len(parts) > 2 and parts[1].endswith('-smoke'))
    return fixture or any(fnmatchcase(path, pattern) for pattern in NO_BUILD)


def classify(path, catalog):
    roots = SOURCE_ROOTS + sorted({f'{d}/src/' for t in catalog.values() for d in overlays(t)})
    if any(path.startswith(root) for root in roots):
        return 'source'
    if path in CATALOGS:
        return 'catalog'
    return 'none' if is_no_build(path) else 'build'


def select(old_catalog, new_catalog, changed):
    """Return (targets in catalog order, reason) for a pull request."""
    kinds = {path: classify(path, new_catalog) for path in changed}
    build_logic = [path for path, kind in kinds.items() if kind == 'build']
    if build_logic:
        return list(new_catalog), 'build logic changed: ' + ', '.join(build_logic[:5])
    selected, reasons = set(), []
    if 'source' in kinds.values():
        selected |= representatives(new_catalog)
        reasons.append('sources changed: one target per overlay chain')
    if 'catalog' in kinds.values():
        edited = {v for v, t in new_catalog.items()
                  if v not in old_catalog or not same_entry(old_catalog[v], t)}
        selected |= edited
        reasons.append('catalog entries changed: ' + (', '.join(sorted(edited)) or 'none'))
    if not reasons:
        reasons.append('only documentation, evidence or dev-only fixtures changed')
    return [v for v in new_catalog if v in selected], '; '.join(reasons)


def git(*args):
    return subprocess.run(['git', *args], check=True, capture_output=True, text=True).stdout


def main(argv):
    root = Path(__file__).resolve().parent.parent
    try:
        new_catalog = load_catalog(lambda p: (root / p).read_text() if (root / p).exists() else None)
    except ValueError as error:
        sys.exit(f'Invalid Minecraft catalog: {error}')
    if argv == ['--all']:
        targets, reason = list(new_catalog), 'full matrix'
    elif len(argv) == 2 and argv[0] in ('--pull-request', '--push'):
        base = argv[1]

        def read_base(path):
            try:
                return git('-C', str(root), 'show', f'{base}:{path}')
            except subprocess.CalledProcessError:
                return None
        changed = [path for path in git('-C', str(root), 'diff', '--name-only', '--no-renames', '-z',
                                        base, 'HEAD').split('\0') if path]
        if argv[0] == '--pull-request':
            try:
                old_catalog = load_catalog(read_base, strict=False)
            except ValueError:
                old_catalog = {}  # an unreadable base catalog makes every entry new
            targets, reason = select(old_catalog, new_catalog, changed)
        elif all(classify(path, new_catalog) == 'none' for path in changed):
            targets, reason = [], 'push changes only documentation, evidence or dev-only fixtures'
        else:
            targets, reason = list(new_catalog), 'full matrix for a push'
    else:
        sys.exit(__doc__)
    print(f'{len(targets)} target(s): {reason}', file=sys.stderr)
    print('minecraft=' + json.dumps(targets))


if __name__ == '__main__':
    main(sys.argv[1:])
