#!/usr/bin/env python3
"""Check which Minecraft targets CI builds for a change; no network or builds."""
from pathlib import Path
import importlib.util
import json
import os
import shutil
import subprocess
import sys
import tempfile
import unittest

SCRIPT = Path(__file__).with_name('ci-matrix.py').resolve()
ROOT = SCRIPT.parent.parent
sys.dont_write_bytecode = True  # keep scripts/ free of __pycache__
spec = importlib.util.spec_from_file_location('ci_matrix', SCRIPT)
matrix = importlib.util.module_from_spec(spec)
spec.loader.exec_module(matrix)

CATALOG = matrix.load_catalog(lambda p: (ROOT / p).read_text() if (ROOT / p).exists() else None)
REPRESENTATIVES = ['26.3', '26.2', '1.21.11', '1.21.10', '1.21.8', '1.21.5', '1.21.4', '1.21.1',
                   '1.20.6', '1.20.4', '1.19.4', '1.19.2', '1.19', '1.18.2', '1.17.1']


def select(changed, old=CATALOG, new=CATALOG):
    return matrix.select(old, new, changed)[0]


class MatrixSelectionTests(unittest.TestCase):
    def test_documentation_evidence_and_fixtures_build_nothing(self):
        self.assertEqual(select([
            'README.md', 'compat/README.md', 'gradle/forge-native-chat-parity.md',
            'assets/signs/26.3/README.md', 'assets/chat-preview.png',
            'compat/evidence/1.17-chat.png', 'compat/audits/1.18/report.json',
            'smoke/src/main/java/dev/minetex/smoke/Smoke.java', 'sign-smoke/README.md',
            'document-smoke/src/main/java/X.java', 'compat/mc1214-smoke/src/main/java/X.java',
            'compat/mc1204-production-smoke/src/main/java/X.java',
            'scripts/test-ci-build.py', 'scripts/verify-version.sh']), [])

    def test_sources_build_one_target_per_overlay_chain(self):
        for path in ['common/src/main/java/dev/minetex/FormulaText.java',
                     'core/src/main/java/dev/minetex/core/FormulaRenderer.java',
                     'core/build.gradle', 'compat/classic/src/main/java/X.java',
                     'compat/mc1171-config/src/main/resources/x.json',
                     'inline/mc263/src/main/java/X.java', 'document/src/main/java/X.java',
                     'document-client/src/main/java/X.java', 'fabric/src/main/resources/fabric.mod.json',
                     'forge/src/main/resources/META-INF/mods.toml']:
            with self.subTest(path=path):
                self.assertEqual(select([path, 'README.md']), REPRESENTATIVES)

    def test_every_overlay_chain_is_represented(self):
        chains = {tuple(matrix.overlays(target)) for target in CATALOG.values()}
        built = {tuple(matrix.overlays(CATALOG[version])) for version in REPRESENTATIVES}
        self.assertEqual(built, chains)
        loaders = lambda v: CATALOG[v].get('loaders', ['fabric', 'forge'])
        self.assertTrue(all(loaders(v) == ['fabric', 'forge'] for v in REPRESENTATIVES))

    def test_chain_prefers_target_with_both_loaders(self):
        catalog = {'2': {'source_set': ['a'], 'loaders': ['fabric']},
                   '1': {'source_set': ['a']}, '0': {'source_set': ['a']}}
        self.assertEqual(matrix.representatives(catalog), {'1'})

    def test_build_logic_builds_everything(self):
        for path in ['forge/build.gradle', 'fabric/build.gradle', 'gradle/forge-srg.gradle',
                     'build.gradle', 'settings.gradle', 'gradle.properties', 'LICENSE',
                     'gradle/wrapper/gradle-wrapper.properties', '.github/workflows/build.yml',
                     'scripts/ci-build.sh', 'scripts/ci-matrix.py', 'scripts/check-forge-preparation.py',
                     'scripts/java/ForgeNativeChatParity.java', 'unknown-new-file']:
            with self.subTest(path=path):
                self.assertEqual(select([path, 'common/src/X.java']), list(CATALOG))

    def test_catalog_change_builds_edited_and_added_targets(self):
        old = {v: dict(t) for v, t in CATALOG.items() if v != '1.20.3'}
        old['1.19.2'] = dict(old['1.19.2'], forge='1.19.2-43.0.0')
        self.assertEqual(select(['compat/versions.json'], old=old), ['1.20.3', '1.19.2'])
        self.assertEqual(select(['compat/versions.json', 'compat/mc1204/src/X.java'], old=old),
                         [v for v in CATALOG if v in REPRESENTATIVES + ['1.20.3']])

    def test_unchanged_or_removed_catalog_entries_build_nothing(self):
        old = dict(CATALOG, **{'1.16.5': {'source_set': ['compat/classic']}})
        self.assertEqual(select(['compat/versions.json'], old=old), [])


class CommandLineTests(unittest.TestCase):
    def run_script(self, *args):
        result = subprocess.run(['python3', str(self.root / 'scripts/ci-matrix.py'), *args],
                                cwd=self.root, capture_output=True, text=True, timeout=10, check=True)
        self.assertTrue(result.stdout.startswith('minecraft='))
        return json.loads(result.stdout.removeprefix('minecraft='))

    def git(self, *args):
        env = {**os.environ, 'GIT_AUTHOR_NAME': 't', 'GIT_AUTHOR_EMAIL': 't@example.invalid',
               'GIT_COMMITTER_NAME': 't', 'GIT_COMMITTER_EMAIL': 't@example.invalid'}
        subprocess.run(['git', '-c', 'commit.gpgsign=false', *args], cwd=self.root, env=env,
                       check=True, capture_output=True)

    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        (self.root / 'scripts').mkdir()
        (self.root / 'compat').mkdir()
        shutil.copy(SCRIPT, self.root / 'scripts/ci-matrix.py')
        (self.root / 'versions.json').write_text(json.dumps(
            {'2': {'source_set': ['common', 'inline']}, '1': {'source_set': ['common']}}))
        (self.root / 'compat/versions.json').write_text(json.dumps(
            {'0.2': {'source_set': ['old']}, '0.1': {'source_set': ['old']}}))
        self.git('init', '-q')
        self.git('add', '.')
        self.git('commit', '-qm', 'base')

    def commit(self, path, text):
        (self.root / path).parent.mkdir(parents=True, exist_ok=True)
        (self.root / path).write_text(text)
        self.git('add', '.')
        self.git('commit', '-qm', 'change')

    def test_all(self):
        self.assertEqual(self.run_script('--all'), ['2', '1', '0.2', '0.1'])

    def test_pull_request_diff(self):
        self.commit('README.md', 'docs')
        self.assertEqual(self.run_script('--pull-request', 'HEAD^1'), [])
        self.commit('old/src/X.java', 'class X {}')
        self.assertEqual(self.run_script('--pull-request', 'HEAD^1'), ['2', '1', '0.2'])
        self.assertEqual(self.run_script('--pull-request', 'HEAD~2'), ['2', '1', '0.2'])

    def test_push_builds_everything_unless_documentation_only(self):
        self.commit('README.md', 'docs')
        self.assertEqual(self.run_script('--push', 'HEAD^1'), [])
        self.commit('old/src/X.java', 'class X {}')
        self.assertEqual(self.run_script('--push', 'HEAD^1'), ['2', '1', '0.2', '0.1'])
        self.assertEqual(self.run_script('--push', 'HEAD~2'), ['2', '1', '0.2', '0.1'])

    def test_catalog_read_from_base(self):
        catalog = json.loads((self.root / 'compat/versions.json').read_text())
        catalog['0.1']['java'] = 8
        self.commit('compat/versions.json', json.dumps(catalog))
        self.assertEqual(self.run_script('--pull-request', 'HEAD^1'), ['0.1'])


if __name__ == '__main__':
    unittest.main()
