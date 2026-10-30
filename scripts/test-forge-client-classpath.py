#!/usr/bin/env python3
"""Honor the installed bootstrap ignore-list contract without changing client bytes."""
from pathlib import Path
import runpy
import tempfile


def main():
    stage = runpy.run_path(str(Path(__file__).with_name('verify-forge-1204-client.py')))['profile_client_jar']
    with tempfile.TemporaryDirectory(prefix='minetex-forge-classpath-') as temporary:
        root = Path(temporary)
        client = root / '1.20.2.jar'
        client.write_bytes(b'checksum-verified vanilla input')
        game = root / 'game'
        game.mkdir()
        profile = '1.20.2-forge-48.1.0'
        legacy = [{'arguments': {'jvm': [
            '-DignoreList=bootstrap-,client-extra-,${version_name}.jar']}}]
        staged = stage(client, game, profile, legacy)
        assert staged.name == profile + '.jar' and staged.parent == game
        assert staged.read_bytes() == client.read_bytes()
        # The recorded bootstrap filters by filename prefix; the original path failed it.
        ignored = profile + '.jar'
        assert staged.name.startswith(ignored) and not client.name.startswith(ignored)
        modern = [{'arguments': {'jvm': ['-Djava.net.preferIPv6Addresses=system']}}]
        assert stage(client, game, '1.20.4-forge-49.2.13', modern) == client
        already_ignored = [{'arguments': {'jvm': [
            '-DignoreList=1.20.2.jar,${version_name}.jar']}}]
        assert stage(client, game, profile, already_ignored) == client
        assert stage(client, game, profile, [*legacy, *modern,
                     {'arguments': {'jvm': ['-DignoreList=asm-']}}]) == client
        assert sorted(p.name for p in game.iterdir()) == [profile + '.jar']
        assert sorted(p.name for p in root.iterdir()) == ['1.20.2.jar', 'game']
    print('PASS: legacy profile excludes the staged vanilla JAR; modern client path unchanged')


if __name__ == '__main__':
    main()
