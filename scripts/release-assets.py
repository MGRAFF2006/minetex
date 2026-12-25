#!/usr/bin/env python3
"""Check a release tag and the jars a release publishes.

Usage:
  release-assets.py <tag>          # tag must be v<mod_version> from gradle.properties
  release-assets.py <tag> <dir>    # also require exactly one jar per catalog target
                                   # and loader under <dir>; print their paths
"""
from pathlib import Path
import json
import sys

ROOT = Path(__file__).resolve().parent.parent


def mod_version(root):
    for line in (root / 'gradle.properties').read_text().splitlines():
        key, _, value = line.partition('=')
        if key.strip() == 'mod_version':
            return value.strip()
    raise SystemExit('gradle.properties has no mod_version')


def expected_jars(root, version):
    catalog = {}
    for path in ['versions.json', 'compat/versions.json']:
        if (root / path).exists():
            catalog.update(json.loads((root / path).read_text()))
    # Forge SRG targets ship the reobfuscated `-srg` jar (gradle/forge-srg.gradle);
    # their named jar is the `-dev` jar, which CI does not upload.
    return {f'minetex-{loader}-{minecraft}-{version}'
            + ('-srg' if loader == 'forge' and target.get('forge_srg') else '') + '.jar'
            for minecraft, target in catalog.items()
            for loader in target.get('loaders', ['fabric', 'forge'])}


def check(root, tag, directory=None):
    """Return the jar paths to publish; raise SystemExit with a reason otherwise."""
    version = mod_version(root)
    if tag != f'v{version}':
        raise SystemExit(f'Tag {tag} does not match mod_version {version}; tag v{version} instead.')
    if directory is None:
        return []
    jars = sorted(Path(directory).rglob('*.jar'))
    names = [jar.name for jar in jars]
    expected = expected_jars(root, version)
    duplicates = sorted({name for name in names if names.count(name) > 1})
    missing, unexpected = sorted(expected - set(names)), sorted(set(names) - expected)
    if duplicates or missing or unexpected:
        raise SystemExit(f'Release jars differ from the catalog: missing {missing}, '
                         f'unexpected {unexpected}, duplicated {duplicates}')
    return jars


def main(argv):
    if len(argv) not in (1, 2):
        sys.exit(__doc__)
    for jar in check(ROOT, *argv):
        print(jar)


if __name__ == '__main__':
    main(sys.argv[1:])
