#!/usr/bin/env python3
"""Exercise retry policy with an isolated Gradle stub; no network or builds."""
from pathlib import Path
import os
import subprocess
import tempfile
import unittest

SCRIPT = Path(__file__).with_name('ci-build.sh').resolve()
FORGE = 'net.minecraftforge.mcmaven.impl.util.Task$DependencyException: Failed to execute task `listLibraries`'
NETWORK = 'Caused by: java.net.http.HttpTimeoutException: request timed out'
# Seen in CI run 43202821833 on PR #36 (Minecraft 1.20.5).
LOOM = ('> Failed to setup Minecraft, net.fabricmc.loom.util.download.DownloadException: Failed to download '
        'https://piston-data.mojang.com/v1/objects/c6b9/client.jar after 3 attempts: '
        'java.lang.IllegalStateException: This operation (Download Minecraft jars - Download Minecraft jars) '
        'has not been started.')


class BuildRetryTests(unittest.TestCase):
    def run_build(self, failures, message):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            gradle = root / 'gradlew'
            gradle.write_text('''#!/usr/bin/env bash
set -euo pipefail
count=0
if [ -f count ]; then read -r count < count; fi
count=$((count + 1))
echo "$count" > count
printf '%s\\n' "$*" > args
if [ "$count" -le "$FAILURES" ]; then
  printf '%s\\n' "$MESSAGE"
  exit 17
fi
''')
            gradle.chmod(0o755)
            sleep = root / 'sleep'
            sleep.write_text('#!/bin/sh\nexit 0\n')
            sleep.chmod(0o755)
            result = subprocess.run(
                ['bash', str(SCRIPT), 'build', '-Pminecraft_version=26.1.2', '--no-daemon'],
                cwd=root, env={**os.environ, 'PATH': f'{root}:{os.environ["PATH"]}',
                               'FAILURES': str(failures), 'MESSAGE': message},
                capture_output=True, text=True, timeout=10)
            self.assertEqual((root / 'args').read_text().strip(),
                             'build -Pminecraft_version=26.1.2 --no-daemon')
            return result, int((root / 'count').read_text())

    def test_success_runs_once(self):
        result, count = self.run_build(0, '')
        self.assertEqual((result.returncode, count), (0, 1))

    def test_download_errors_can_recover(self):
        for task in ['listLibraries', 'extractServer', 'download[26.1.2][server]', 'merge']:
            for cause in [NETWORK, 'Caused by: java.net.SocketException: Connection reset',
                          'Caused by: java.io.IOException: Received RST_STREAM: Protocol error',
                          # Mojang server.jar in CI run 45394047396 (1.21).
                          'Caused by: java.net.http.HttpConnectTimeoutException: HTTP connect timed out']:
                with self.subTest(task=task, cause=cause):
                    result, count = self.run_build(2, FORGE.replace('listLibraries', task) + '\n' + cause)
                    self.assertEqual((result.returncode, count), (0, 3))

    def test_loom_download_errors_can_recover(self):
        prefix = LOOM.split(' after 3 attempts: ')[0] + ' after 3 attempts: '
        for message in [LOOM,
                        prefix + 'java.net.SocketException: Connection reset',
                        prefix + 'java.net.http.HttpConnectTimeoutException: HTTP connect timed out',
                        prefix + 'net.fabricmc.loom.util.download.DownloadException: '
                                 'HTTP request returned unsuccessful status (503)']:
            with self.subTest(message=message):
                result, count = self.run_build(1, message)
                self.assertEqual((result.returncode, count), (0, 2))

    def test_permanent_loom_failures_do_not_retry(self):
        # Messages as built by Loom 1.19.3 DownloadBuilder/Download.
        prefix = '> Failed to setup Minecraft, net.fabricmc.loom.util.download.DownloadException: '
        url = 'https://piston-data.mojang.com/v1/objects/c6b9/client.jar'
        for message in [
                prefix + f'HTTP request to ({url}) returned unsuccessful status(404)',
                prefix + f'Failed to download {url} after 3 attempts: javax.net.ssl.SSLHandshakeException: '
                         'PKIX path building failed Check the trust certificates in the JDK running Gradle',
                prefix + f'Failed to download {url} after 3 attempts: net.fabricmc.loom.util.download.'
                         'DownloadException: HTTP request returned unsuccessful status (403)',
                # A file where Loom's cache directory belongs fails before any request.
                prefix + f'Failed to download {url} after 3 attempts: java.nio.file.FileAlreadyExistsException: '
                         '/home/runner/.gradle/caches/fabric-loom/26.2']:
            with self.subTest(message=message):
                result, count = self.run_build(5, message)
                self.assertEqual((result.returncode, count), (17, 1))

    def test_unrelated_network_error_does_not_make_forge_failure_retryable(self):
        message = '\n'.join([
            'Exception in thread "main" ' + FORGE.replace('listLibraries', 'modifyAccess'),
            '\tat net.minecraftforge.mcmaven.impl.util.Task$Simple.execute(Task.java:136)',
            'Caused by: java.lang.IllegalArgumentException: Invalid access transformer line 3',
            '\t... 14 more',
            '> Task :fabric:compileJava',
            'java.net.SocketException: Connection reset',
            'Caused by: java.net.SocketException: Connection reset'])
        result, count = self.run_build(5, message)
        self.assertEqual((result.returncode, count), (17, 1))

    def test_exhausted_download_failure_preserves_status(self):
        result, count = self.run_build(5, FORGE + '\n' + NETWORK)
        self.assertEqual((result.returncode, count), (17, 3))

    def test_other_failures_do_not_retry(self):
        # A rejected JDK archive stays in Disco's cache, so reruns fail the same way
        # (CI run 45391238692, 26.1.1).
        jdk = (FORGE.replace('listLibraries', 'modifyAccess') + '\nCaused by: net.minecraftforge.java_provisioner.api.'
               'JavaProvisionerException: Failed to provision Disco download: OpenJDK8U-jdk_x64_linux_hotspot_8u514b01.tar.gz')
        for message in ['Compilation failed', NETWORK, FORGE, jdk,
                        FORGE + '\nCaused by: java.lang.OutOfMemoryError: Java heap space']:
            with self.subTest(message=message):
                result, count = self.run_build(5, message)
                self.assertEqual((result.returncode, count), (17, 1))


if __name__ == '__main__':
    unittest.main()
