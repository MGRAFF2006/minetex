#!/usr/bin/env python3
"""A failed production-profile preflight must invalidate previous success evidence."""
from pathlib import Path
import subprocess
import sys
import tempfile
from forge_target import load_forge_target


REPO = Path(__file__).resolve().parents[1]
PROOF_FILES = ('forge-srg-runtime.json', 'forge-production.png', 'forge-production.png.passed')


def main():
    subprocess.run([sys.executable, str(REPO / 'scripts/test-forge-target.py')], check=True)
    subprocess.run([sys.executable, str(REPO / 'scripts/test-forge-client-classpath.py')], check=True)
    with tempfile.TemporaryDirectory(prefix='minetex-production-preflight-') as temporary:
        root = Path(temporary)
        evidence = root / 'evidence'
        evidence.mkdir()
        for name, contents, expected_error, version in (
            ('missing', None, 'FileNotFoundError', None),
            ('malformed', '{', 'JSONDecodeError', None),
            ('wrong game', '{"id":"1.20.3"}', 'Expected exact Minecraft1.20.4', None),
            ('wrong selected target', '{"id":"1.20.4"}', 'Expected exact Minecraft1.20.3', '1.20.3'),
        ):
            selected = version or '1.20.4'
            forge = load_forge_target(selected)['forge'].split('-', 1)[1]
            profile_id = f'{selected}-forge-{forge}'
            profile = root / 'client/versions' / profile_id / (profile_id + '.json')
            profile.parent.mkdir(parents=True, exist_ok=True)
            if contents is not None:
                profile.write_text(contents)
            for filename in PROOF_FILES:
                (evidence / filename).write_text('old successful proof')
            command = [
                sys.executable, str(REPO / 'scripts/verify-forge-1204-client.py'),
                '--client-root', str(root / 'client'), '--profile', profile_id,
                '--java', str(root / 'no-java'), '--artifact', str(root / 'no-main.jar'),
                '--fixture', str(root / 'no-fixture.jar'), '--evidence', str(evidence),
            ]
            if version:
                command.extend(['--minecraft-version', version])
            result = subprocess.run(command, capture_output=True, text=True, timeout=10)
            assert result.returncode != 0 and expected_error in result.stderr, (name, result)
            assert not any((evidence / filename).exists() for filename in PROOF_FILES), name
        for unsafe in (str(root / 'outside'), '../outside'):
            for filename in PROOF_FILES:
                (evidence / filename).write_text('old successful proof')
            command[command.index('--profile') + 1] = unsafe
            result = subprocess.run(command, capture_output=True, text=True, timeout=10)
            assert result.returncode != 0 and 'Expected exact Forge' in result.stderr, result
            assert not any((evidence / filename).exists() for filename in PROOF_FILES), unsafe
        print('PASS: missing, malformed and wrong-game profiles invalidate previous production proof')


if __name__ == '__main__':
    main()
