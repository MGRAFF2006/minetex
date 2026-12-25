#!/usr/bin/env python3
"""Check release tag and jar validation; no network or builds."""
from pathlib import Path
import importlib.util
import json
import sys
import tempfile
import unittest

SCRIPT = Path(__file__).with_name('release-assets.py').resolve()
sys.dont_write_bytecode = True  # keep scripts/ free of __pycache__
spec = importlib.util.spec_from_file_location('release_assets', SCRIPT)
release = importlib.util.module_from_spec(spec)
spec.loader.exec_module(release)


class ReleaseAssetTests(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        (self.root / 'compat').mkdir()
        (self.root / 'gradle.properties').write_text('org.gradle.parallel=false\nmod_version=1.2.0\n')
        (self.root / 'versions.json').write_text(json.dumps({'26.3': {}}))
        (self.root / 'compat/versions.json').write_text(json.dumps(
            {'1.20.4': {'forge_srg': True, 'remap': True}, '1.17': {'loaders': ['fabric']}}))
        self.dist = self.root / 'dist'

    def jar(self, path):
        (self.dist / path).parent.mkdir(parents=True, exist_ok=True)
        (self.dist / path).write_bytes(b'PK')

    def complete(self):
        self.jar('fabric/build/26.3/libs/minetex-fabric-26.3-1.2.0.jar')
        self.jar('forge/build/26.3/libs/minetex-forge-26.3-1.2.0.jar')
        self.jar('fabric/build/1.20.4/libs/minetex-fabric-1.20.4-1.2.0.jar')
        self.jar('forge/build/1.20.4/libs/minetex-forge-1.20.4-1.2.0-srg.jar')
        self.jar('fabric/build/1.17/libs/minetex-fabric-1.17-1.2.0.jar')

    def test_tag_must_match_mod_version(self):
        self.assertEqual(release.check(self.root, 'v1.2.0'), [])
        for tag in ['1.2.0', 'v1.2.1', 'v1.2.0-rc1']:
            with self.subTest(tag=tag), self.assertRaises(SystemExit):
                release.check(self.root, tag)

    def test_publishes_one_jar_per_target_and_loader(self):
        self.complete()
        self.assertEqual(sorted(jar.name for jar in release.check(self.root, 'v1.2.0', self.dist)), [
            'minetex-fabric-1.17-1.2.0.jar', 'minetex-fabric-1.20.4-1.2.0.jar', 'minetex-fabric-26.3-1.2.0.jar',
            'minetex-forge-1.20.4-1.2.0-srg.jar', 'minetex-forge-26.3-1.2.0.jar'])

    def test_rejects_missing_unexpected_or_duplicate_jars(self):
        cases = {
            'missing': lambda: (self.dist / 'forge/build/26.3/libs/minetex-forge-26.3-1.2.0.jar').unlink(),
            'unexpected': lambda: self.jar('forge/build/1.17/libs/minetex-forge-1.17-1.2.0.jar'),
            'duplicate': lambda: self.jar('other/minetex-fabric-26.3-1.2.0.jar'),
            'dev jar': lambda: self.jar('fabric/build/26.3/libs/minetex-fabric-26.3-1.2.0-dev.jar'),
            'named jar of an SRG target': lambda: self.jar('forge/build/1.20.4/libs/minetex-forge-1.20.4-1.2.0.jar'),
        }
        for name, change in cases.items():
            with self.subTest(name):
                if self.dist.exists():
                    for path in sorted(self.dist.rglob('*'), reverse=True):
                        path.unlink() if path.is_file() else path.rmdir()
                self.complete()
                change()
                with self.assertRaises(SystemExit):
                    release.check(self.root, 'v1.2.0', self.dist)

    def test_repository_catalog_and_version_are_readable(self):
        version = release.mod_version(release.ROOT)
        jars = release.expected_jars(release.ROOT, version)
        self.assertIn(f'minetex-forge-26.3-{version}.jar', jars)
        self.assertNotIn(f'minetex-forge-1.17-{version}.jar', jars)  # Fabric-only target
        self.assertIn(f'minetex-forge-1.20.4-{version}-srg.jar', jars)  # forge_srg target


if __name__ == '__main__':
    unittest.main()
