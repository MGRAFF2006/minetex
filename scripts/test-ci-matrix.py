#!/usr/bin/env python3
"""Check which Minecraft targets CI builds for a change; no network or builds."""
from pathlib import Path
import importlib.util
import json
import os
import runpy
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

# The repository catalog: tests on it check properties, never exact versions,
# so adding or removing targets keeps them valid.
CATALOG = matrix.load_catalog(lambda p: (ROOT / p).read_text() if (ROOT / p).exists() else None)
REPRESENTATIVES = [v for v in CATALOG if v in matrix.representatives(CATALOG)]

# A small synthetic catalog for exact expectations.
SYNTHETIC = {
    '3': {'source_set': ['common', 'latest'], 'forge': 'f3', 'java': 25},
    '2': {'source_set': ['common'], 'forge': 'f2', 'java': 25},
    '1.1': {'source_set': ['classic', 'mid/'], 'loaders': ['fabric'], 'java': 21, 'remap': True},
    '1.0': {'source_set': ['classic', 'mid'], 'forge': 'f10', 'java': 21, 'remap': True,
            'forge_srg': True},
}


def select(changed, old=CATALOG, new=CATALOG):
    return matrix.select(old, new, changed)[0]


def covered(catalog, versions):
    return {(tuple(matrix.overlays(catalog[v])), mode) for v in versions
            for mode in matrix.build_modes(catalog[v])}


class LoaderTableTests(unittest.TestCase):
    def test_checked_in_table_matches_build_inputs(self):
        subprocess.run([sys.executable, str(SCRIPT.with_name('verify-loader-matrix.py'))], check=True)

    def test_loader_selection_and_production_filenames(self):
        row = runpy.run_path(str(SCRIPT.with_name('verify-loader-matrix.py')))['row']
        target = {'java': 17, 'forge': '1.20.1-47.4.28', 'remap': True, 'forge_srg': True}
        self.assertEqual(row('1.20.1', target, '1.2'),
                         '| 1.20.1 | 17 | `minetex-fabric-1.20.1-1.2.jar` | '
                         '47.4.28 · `minetex-forge-1.20.1-1.2-srg.jar` |')
        self.assertEqual(row('1.21.2', {'java': 21, 'loaders': ['fabric'], 'forge': None}, '1.2'),
                         '| 1.21.2 | 21 | `minetex-fabric-1.21.2-1.2.jar` | Unavailable |')
        forge_only = {'java': 25, 'loaders': ['forge'], 'forge': '26.3-66.1.2'}
        self.assertEqual(row('26.3', forge_only, '1.2'),
                         '| 26.3 | 25 | Unavailable | 66.1.2 · `minetex-forge-26.3-1.2.jar` |')


class RepositoryCatalogTests(unittest.TestCase):
    def test_documentation_evidence_and_fixtures_build_nothing(self):
        self.assertEqual(select([
            'README.md', 'compat/README.md', 'gradle/forge-native-chat-parity.md',
            'assets/signs/26.3/README.md', 'assets/chat-preview.png',
            'compat/evidence/1.17-chat.png', 'compat/audits/1.18/report.json',
            'smoke/src/main/java/dev/minetex/smoke/Smoke.java', 'sign-smoke/README.md',
            'document-smoke/src/main/java/X.java', 'compat/mc1214-smoke/src/main/java/X.java',
            'compat/mc1204-production-smoke/src/main/java/X.java',
            'scripts/test-ci-build.py', 'scripts/verify-version.sh', 'Release notes.md']), [])

    def test_sources_and_packaged_resources_build_representatives(self):
        overlay_files = [f'{d}/src/main/resources/META-INF/NOTICE.md'
                         for t in CATALOG.values() for d in matrix.overlays(t)]
        for path in sorted(set(overlay_files)) + [
                'core/src/main/java/dev/minetex/core/FormulaRenderer.java',
                'document/src/main/java/X.java', 'document-client/src/main/java/X.java',
                'fabric/src/main/resources/fabric.mod.json', 'forge/src/main/resources/META-INF/mods.toml']:
            with self.subTest(path=path):
                self.assertEqual(select([path, 'README.md']), REPRESENTATIVES)

    def test_representatives_cover_every_chain_and_loader_build_mode(self):
        self.assertEqual(covered(CATALOG, REPRESENTATIVES), covered(CATALOG, CATALOG))
        # Today every chain has a target with both loaders, so one per chain suffices.
        chains = {tuple(matrix.overlays(t)) for t in CATALOG.values()}
        self.assertLessEqual(len(REPRESENTATIVES), 2 * len(chains))

    def test_build_logic_builds_everything(self):
        for path in ['forge/build.gradle', 'fabric/build.gradle', 'gradle/forge-srg.gradle',
                     'build.gradle', 'settings.gradle', 'gradle.properties', 'LICENSE',
                     'gradle/wrapper/gradle-wrapper.properties', '.github/workflows/build.yml',
                     'scripts/ci-build.sh', 'scripts/ci-matrix.py', 'scripts/check-forge-preparation.py',
                     'scripts/java/ForgeNativeChatParity.java', 'core/build.gradle',
                     'document/build.gradle', 'common/README', 'unknown-new-file']:
            with self.subTest(path=path):
                self.assertEqual(select([path, 'common/src/X.java']), list(CATALOG))


class SyntheticCatalogTests(unittest.TestCase):
    def select(self, changed, old=SYNTHETIC, new=SYNTHETIC):
        return matrix.select(old, new, changed)[0]

    def test_chain_representative_prefers_more_loaders(self):
        catalog = {'2': {'source_set': ['a'], 'loaders': ['fabric']},
                   '1': {'source_set': ['a']}, '0': {'source_set': ['a']}}
        self.assertEqual(matrix.representatives(catalog), {'1'})

    def test_each_build_mode_flag_needs_its_own_representative(self):
        # Fixed fixtures, independent of the helper's definition of a mode.
        base = {'source_set': ['a'], 'forge': 'f', 'java': 21, 'remap': True}
        for flag, value in [('java', 17), ('remap', False), ('document_mode', True)]:
            with self.subTest(flag=flag):
                catalog = {'2': dict(base), '1': dict(base, **{flag: value}), '0': dict(base)}
                self.assertEqual(matrix.representatives(catalog), {'2', '1'})
        # forge_srg changes only the Forge build: beside a dual-loader SRG target, a
        # Fabric-only target adds nothing, while a non-SRG Forge-only target does.
        catalog = {'2': dict(base, forge_srg=True), '1': dict(base, loaders=['fabric']),
                   '0': dict(base, loaders=['forge'])}
        for version, target in catalog.items():
            matrix.validate(version, target)
        self.assertEqual(matrix.representatives(catalog), {'2', '0'})

    def test_chain_split_across_loaders_and_modes_builds_each(self):
        catalog = {'1.17.1': {'source_set': ['a'], 'loaders': ['forge'], 'java': 16},
                   '1.17': {'source_set': ['a'], 'loaders': ['fabric'], 'java': 16},
                   '1.16': {'source_set': ['a'], 'loaders': ['fabric'], 'java': 16},
                   '1.15': {'source_set': ['a'], 'java': 8, 'forge_srg': True},
                   '1.14': {'source_set': ['a'], 'java': 8}}
        self.assertEqual(matrix.representatives(catalog), {'1.17.1', '1.17', '1.15', '1.14'})
        self.assertEqual(covered(catalog, matrix.representatives(catalog)), covered(catalog, catalog))

    def test_sources_in_catalog_overlays_build_representatives(self):
        self.assertEqual(self.select(['latest/src/main/resources/assets/minetex/textures/ui-smoke/icon.png']),
                         ['3', '2', '1.0'])

    def test_overlay_paths_are_normalized(self):
        # 'mid/' and 'mid' are the same Gradle directory and the same chain.
        self.assertEqual(self.select(['mid/src/main/resources/META-INF/NOTICE.md']), ['3', '2', '1.0'])
        self.assertEqual(matrix.overlays({'source_set': './compat/mc1182/'}), ['compat/mc1182'])

    def test_catalog_change_builds_edited_and_added_targets(self):
        old = {v: dict(t) for v, t in SYNTHETIC.items() if v != '3'}
        old['1.1'] = dict(old['1.1'], java=17)
        self.assertEqual(self.select(['versions.json'], old=old), ['3', '1.1'])
        self.assertEqual(self.select(['versions.json', 'classic/src/X.java'], old=old), ['3', '2', '1.1', '1.0'])

    def test_catalog_comparison_is_type_sensitive(self):
        old = {v: dict(t) for v, t in SYNTHETIC.items()}
        old['1.0']['forge_srg'] = 1
        self.assertEqual(self.select(['compat/versions.json'], old=old), ['1.0'])

    def test_unchanged_or_removed_catalog_entries_build_nothing(self):
        old = dict(SYNTHETIC, **{'0.9': {'source_set': ['classic']}})
        self.assertEqual(self.select(['compat/versions.json'], old=old), [])

    def test_invalid_head_catalogs_are_rejected(self):
        primary = json.dumps({v: SYNTHETIC[v] for v in ['3', '2']})
        legacy = {v: SYNTHETIC[v] for v in ['1.1', '1.0']}
        cases = {
            'missing primary': {'compat/versions.json': json.dumps(legacy)},
            'duplicate across catalogs': {'versions.json': primary,
                                          'compat/versions.json': json.dumps(dict(legacy, **{'3': {}}))},
            'duplicate within a file': {'versions.json': primary[:-1] + ', "3": {"forge": "x"}}'},
            'non-boolean forge_srg': {'versions.json': primary, 'compat/versions.json': json.dumps(
                dict(legacy, **{'1.0': dict(legacy['1.0'], forge_srg=1)}))},
            'forge_srg without remap': {'versions.json': primary, 'compat/versions.json': json.dumps(
                dict(legacy, **{'1.0': dict(legacy['1.0'], remap=False)}))},
            'forge without pin': {'versions.json': primary, 'compat/versions.json': json.dumps(
                dict(legacy, **{'1.0': dict(legacy['1.0'], forge=None)}))},
            'unknown loader': {'versions.json': primary, 'compat/versions.json': json.dumps(
                dict(legacy, **{'1.1': dict(legacy['1.1'], loaders=['quilt'])}))},
            'not json': {'versions.json': '{'},
            'no targets': {'versions.json': '{}', 'compat/versions.json': '{}'},
        }
        self.assertEqual(list(matrix.load_catalog({'versions.json': primary,
                                                   'compat/versions.json': json.dumps(legacy)}.get)),
                         list(SYNTHETIC))
        for name, files in cases.items():
            with self.subTest(name), self.assertRaises(ValueError):
                matrix.load_catalog(files.get)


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
        self.commit('Release\tnotes.md', 'docs')  # git quotes this name without -z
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
