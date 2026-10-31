#!/usr/bin/env python3
"""Capture the real verifier's command arguments; no Gradle, X server or game."""
import json
import os
from pathlib import Path
import shutil
import subprocess
import tempfile

REPO = Path(__file__).resolve().parents[1]

GRADLE = '''#!/usr/bin/env python3
import json,os,pathlib,sys
args=sys.argv[1:]
with open(os.environ['CAPTURE_FILE'],'a') as out:out.write(json.dumps(args)+'\\n')
version=next(a.split('=',1)[1] for a in args if a.startswith('-Pminecraft_version='))
evidence=pathlib.Path('build/smoke')/version
if args[0]=='build':
 assert not (evidence/'fabric.png.passed').exists()
 assert not (evidence/'forge.png.passed').exists()
 sys.exit(0)
if args[0]==':fabric:runClient' and version!='1.19.3':
 (evidence/'fabric.png').write_bytes(b'command-capture fixture, not a game capture')
 (evidence/'fabric.png.passed').write_text('command-capture fixture')
 print('MINETEX_SMOKE reached natural TitleScreen')
 print('MINETEX_SMOKE PASS')
 sys.exit(0)
# Stop at the external boundary, before any final artifact validator or game.
sys.exit(77)
'''

XVFB = '''#!/usr/bin/env python3
import subprocess,sys
args=sys.argv[1:]
assert args[0]=='-a' and args[1]=='-s'
sys.exit(subprocess.call(args[3:]))
'''


def main():
    count = 0
    for version, prepared in [('1.19', '/tmp/verified official client with spaces'),
                              ('1.19', ''), ('1.19', None),
                              ('1.19.1', '/tmp/verified official client with spaces'),
                              ('1.19.3', '/tmp/verified official client with spaces')]:
        with tempfile.TemporaryDirectory(prefix='minetex-verifier-routing-') as temporary:
            root = Path(temporary)
            (root / 'scripts').mkdir()
            (root / 'bin').mkdir()
            shutil.copy2(REPO / 'scripts/verify-version.sh', root / 'scripts/verify-version.sh')
            (root / 'scripts/check-forge-preparation.py').write_text('# External preparation boundary is not exercised.\n')
            (root / 'versions.json').write_text(json.dumps({version: {
                'loaders': ['fabric'] if version == '1.19.3' else ['fabric', 'forge']}}))
            (root / 'gradlew').write_text(GRADLE)
            (root / 'gradlew').chmod(0o755)
            (root / 'bin/xvfb-run').write_text(XVFB)
            (root / 'bin/xvfb-run').chmod(0o755)
            evidence = root / 'build/smoke' / version
            evidence.mkdir(parents=True)
            for loader in ('fabric', 'forge'):
                (evidence / f'{loader}.png.passed').write_text('stale marker must be cleared')
            capture = root / 'capture.jsonl'
            environment = {**os.environ, 'PATH': str(root / 'bin') + ':' + os.environ['PATH'],
                           'CAPTURE_FILE': str(capture)}
            environment.pop('MINETEX_FORGE_NATIVE_CLIENT_ROOT', None)
            if prepared is not None:
                environment['MINETEX_FORGE_NATIVE_CLIENT_ROOT'] = prepared
            result = subprocess.run(['bash', str(root / 'scripts/verify-version.sh'), version],
                                    env=environment, capture_output=True, text=True)
            assert result.returncode == 77, result.stdout + result.stderr
            commands = [json.loads(line) for line in capture.read_text().splitlines()]
            expected_tasks = ['build', ':fabric:runClient']
            if version != '1.19.3':
                expected_tasks.append(':forge:runClient')
            assert [command[0] for command in commands] == expected_tasks
            for command in commands:
                actual = [a for a in command if a.startswith('-PforgeNativeClientRoot=')]
                expected = ([f'-PforgeNativeClientRoot={prepared}']
                            if version == '1.19' and command[0] == ':forge:runClient' and prepared else [])
                assert actual == expected, (version, command, expected)
            count += 1
    print(f'PASS {count} command-capture routes: spaced/empty/missing input; build, Fabric and other targets unaffected; markers cleared')


if __name__ == '__main__':
    main()
