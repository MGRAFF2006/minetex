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
            'scripts/test-ci-build.py', 'scripts/verify-version.sh', 'Release notes.md']), [])

    def test_packaged_resources_are_sources_even_if_they_look_like_docs(self):
        for path in ['common/src/main/resources/META-INF/NOTICE.md',
                     'common/src/main/resources/assets/minetex/textures/ui-smoke/icon.png',
                     'inline/mc263/src/main/resources/assets/minetex/lang/README.md']:
            with self.subTest(path=path):
                self.assertEqual(select([path]), REPRESENTATIVES)

    def test_sources_build_one_target_per_overlay_chain(self):
        for path in ['common/src/main/java/dev/minetex/FormulaText.java',
                     'core/src/main/java/dev/minetex/core/FormulaRenderer.java',
                     'compat/classic/src/main/java/X.java',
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
        self.assertTrue(all(matrix.loaders(CATALOG[v]) == ['fabric', 'forge'] for v in REPRESENTATIVES))

    def test_every_loader_build_mode_is_represented(self):
        def modes(versions):
            result = set()
            for version in versions:
                t = CATALOG[version]
                for loader in matrix.loaders(t):
                    srg = t.get('forge_srg', False) if loader == 'forge' else None
                    result.add((loader, t['java'], t.get('remap'), srg, t.get('document_mode', False)))
            return result
        self.assertEqual(modes(REPRESENTATIVES), modes(CATALOG))

    def test_chain_prefers_target_with_both_loaders(self):
        catalog = {'2': {'source_set': ['a'], 'loaders': ['fabric']},
                   '1': {'source_set': ['a']}, '0': {'source_set': ['a']}}
        self.assertEqual(matrix.representatives(catalog), {'1'})

    def test_build_logic_builds_everything(self):
        for path in ['forge/build.gradle', 'fabric/build.gradle', 'gradle/forge-srg.gradle',
                     'build.gradle', 'settings.gradle', 'gradle.properties', 'LICENSE',
                     'gradle/wrapper/gradle-wrapper.properties', '.github/workflows/build.yml',
                     'scripts/ci-build.sh', 'scripts/ci-matrix.py', 'scripts/check-forge-preparation.py',
                     'scripts/java/ForgeNativeChatParity.java', 'core/build.gradle',
                     'document/build.gradle', 'common/README', 'unknown-new-file']:
            with self.subTest(path=path):
                self.assertEqual(select([path, 'common/src/X.java']), list(CATALOG))

    def test_catalog_change_builds_edited_and_added_targets(self):
        old = {v: dict(t) for v, t in CATALOG.items() if v != '1.20.3'}
        old['1.19.2'] = dict(old['1.19.2'], forge='1.19.2-43.0.0')
        self.assertEqual(select(['compat/versions.json'], old=old), ['1.20.3', '1.19.2'])
        self.assertEqual(select(['compat/versions.json', 'compat/mc1204/src/X.java'], old=old),
                         [v for v in CATALOG if v in REPRESENTATIVES + ['1.20.3']])

    def test_catalog_comparison_is_type_sensitive(self):
        old = {v: dict(t) for v, t in CATALOG.items()}
        new = {v: dict(t) for v, t in CATALOG.items()}
        old['1.19']['forge_srg'], new['1.19']['forge_srg'] = 1, True
        self.assertEqual(select(['compat/versions.json'], old=old, new=new), ['1.19'])

    def test_invalid_head_catalogs_are_rejected(self):
        primary = (ROOT / 'versions.json').read_text()
        legacy = json.loads((ROOT / 'compat/versions.json').read_text())
        cases = {
            'missing primary': {'compat/versions.json': json.dumps(legacy)},
            'duplicate across catalogs': {'versions.json': primary, 'compat/versions.json': json.dumps(
                dict(legacy, **{'26.3': json.loads(primary)['26.3']}))},
            'duplicate within a file': {'versions.json': primary[:-2] + ', "26.3": {"forge": "x"}}'},
            'non-boolean forge_srg': {'versions.json': primary, 'compat/versions.json': json.dumps(
                dict(legacy, **{'1.19': dict(legacy['1.19'], forge_srg=1)}))},
            'forge without pin': {'versions.json': primary, 'compat/versions.json': json.dumps(
                dict(legacy, **{'1.19': dict(legacy['1.19'], forge=None)}))},
            'unknown loader': {'versions.json': primary, 'compat/versions.json': json.dumps(
                dict(legacy, **{'1.19': dict(legacy['1.19'], loaders=['quilt'])}))},
            'not json': {'versions.json': '{'},
        }
        for name, files in cases.items():
            with self.subTest(name), self.assertRaises(ValueError):
                matrix.load_catalog(files.get)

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
            {'2': {'source_set': ['common', 'inline'], 'forge': 'f2'},
             '1': {'source_set': ['common'], 'forge': 'f1'}}))
        (self.root / 'compat/versions.json').write_text(json.dumps(
            {'0.2': {'source_set': ['old'], 'forge': 'f02'}, '0.1': {'source_set': ['old'], 'loaders': ['fabric']}}))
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
        self.commit('Release notes.md', 'docs')
        self.assertEqual(self.run_script('--pull-request', 'HEAD^1'), [])
        self.commit('README.md', 'docs')
        self.assertEqual(self.run_script('--pull-request', 'HEAD^1'), [])
        self.commit('old/src/X.java', 'class X {}')
        self.assertEqual(self.run_script('--pull-request', 'HEAD^1'), ['2', '1', '0.2'])
        self.assertEqual(self.run_script('--pull-request', 'HEAD~3'), ['2', '1', '0.2'])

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


    def test_invalid_catalog_fails_instead_of_skipping(self):
        catalog = json.loads((self.root / 'compat/versions.json').read_text())
        catalog['0.2']['forge_srg'] = 1
        self.commit('compat/versions.json', json.dumps(catalog))
        for args in [['--all'], ['--push', 'HEAD^1'], ['--pull-request', 'HEAD^1']]:
            with self.subTest(args=args):
                result = subprocess.run(['python3', str(self.root / 'scripts/ci-matrix.py'), *args],
                                        cwd=self.root, capture_output=True, text=True, timeout=10)
                self.assertNotEqual(result.returncode, 0)
                self.assertIn('forge_srg must be a boolean', result.stderr)
                self.assertEqual(result.stdout, '')


if __name__ == '__main__':
    unittest.main()
