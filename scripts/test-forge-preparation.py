#!/usr/bin/env python3
"""Exercise the preparation guard against interrupted and failed MCP stages."""
from pathlib import Path
import os
import subprocess
import sys
import tempfile
import unittest
import zipfile


GUARD = Path(__file__).with_name('check-forge-preparation.py')


class PreparationGuardTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory(prefix='minetex-preparation-')
        self.addCleanup(self.temp.cleanup)
        self.cache = Path(self.temp.name)
        self.stage = self.cache / ('caches/minecraftforge/forgegradle/mavenizer/'
                                   'caches/forge/.global/mcp/1.18-test/forge/hash')
        self.log = self.stage / 'decompile/log.txt'
        self.log.parent.mkdir(parents=True)
        self.log.write_text('INFO: ... done\n')

    def archive(self, path, name='Example.java'):
        with zipfile.ZipFile(path, 'w') as output:
            output.writestr(name, 'class Example {}')

    def run_guard(self, version='1.18'):
        return subprocess.run([sys.executable, str(GUARD), version],
                              env=os.environ | {'GRADLE_USER_HOME': str(self.cache)},
                              capture_output=True, text=True)

    def test_completed_stage(self):
        # Matches the output path recorded in successful 1.18.1/1.18.2 logs.
        self.archive(self.log.parent / 'decompile.jar')
        self.assertEqual(self.run_guard().returncode, 0)

    def test_kernel_kill_rejected_even_with_valid_partial_output(self):
        self.archive(self.log.parent / 'decompile.jar')
        # Actual failure footer from the 1.18 ForgeFlower exit-137 log.
        self.log.write_text('Process returned non-zero exit value: 137\n')
        self.assertNotEqual(self.run_guard().returncode, 0)

    def test_sibling_archive_does_not_replace_configured_output(self):
        self.archive(self.stage / 'decompile.jar')
        self.assertNotEqual(self.run_guard().returncode, 0)

    def test_missing_output_rejected(self):
        self.assertNotEqual(self.run_guard().returncode, 0)

    def test_failed_method_accepted_only_without_markers_in_patched_sources(self):
        # Minecraft 26.4: Vineflower gives up on two methods that MCPConfig patches in.
        self.archive(self.log.parent / 'decompile.jar')
        self.log.write_text("WARN: Method accept in class Example couldn't be decompiled.\n")
        patched = self.stage / 'patch/output.jar'
        patched.parent.mkdir()
        with zipfile.ZipFile(patched, 'w') as output:
            output.writestr('Example.java', "// $VF: Couldn't be decompiled")
        self.assertNotEqual(self.run_guard().returncode, 0)
        self.archive(patched, name='META-INF/MANIFEST.MF')
        self.assertNotEqual(self.run_guard().returncode, 0)
        self.archive(patched)
        self.assertEqual(self.run_guard().returncode, 0)
        self.log.write_text("java.lang.OutOfMemoryError: Java heap space\ncouldn't be decompiled\n")
        self.assertNotEqual(self.run_guard().returncode, 0)

    def test_java_heap_and_failed_method_rejected(self):
        self.archive(self.log.parent / 'decompile.jar')
        for message in ['java.lang.OutOfMemoryError: Java heap space',
                        "method couldn't be decompiled"]:
            with self.subTest(message=message):
                self.log.write_text(message)
                self.assertNotEqual(self.run_guard().returncode, 0)

    def test_invalid_or_empty_archive_rejected(self):
        output = self.log.parent / 'decompile.jar'
        output.write_bytes(b'truncated ZIP')
        self.assertNotEqual(self.run_guard().returncode, 0)
        self.archive(output, name='META-INF/MANIFEST.MF')
        self.assertNotEqual(self.run_guard().returncode, 0)

    def test_unrelated_failed_target_does_not_block_non_mcp_target(self):
        # No matching MCP stage is expected for newer targets. This guard's
        # successful no-op is not a claim that such a target was prepared.
        self.log.write_text('Process returned non-zero exit value: 137\n')
        self.assertEqual(self.run_guard('26.3').returncode, 0)


if __name__ == '__main__':
    unittest.main()
