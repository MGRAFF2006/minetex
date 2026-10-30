#!/usr/bin/env python3
"""Launch an installed official Forge client profile; no downloading or userdev inputs."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import platform
import re
import shutil
import subprocess
import tempfile
from zipfile import ZipFile
from forge_target import load_forge_target, validate_forge_profile, validate_forge_profile_id


def allowed(rules):
    if rules is None:
        return True
    result = False
    for rule in rules:
        host = rule.get('os', {})
        if host.get('name', 'linux') != 'linux':
            continue
        if 'arch' in host and re.search(host['arch'], platform.machine()) is None:
            continue
        if 'version' in host and re.search(host['version'], platform.release()) is None:
            continue
        if any(value is not False for value in rule.get('features', {}).values()):
            continue
        result = rule['action'] == 'allow'
    return result


def profile_chain(root, name, seen=()):
    assert name not in seen, f'Profile inheritance cycle: {name}'
    path = root / 'versions' / name / (name + '.json')
    data = json.loads(path.read_text())
    parent = data.get('inheritsFrom')
    return (profile_chain(root, parent, (*seen, name)) if parent else []) + [data]


def expand(value, properties):
    return re.sub(r'\$\{([^}]+)\}', lambda match: str(properties[match[1]]), value)


def arguments(chain, kind, properties):
    result = []
    for profile in chain:
        for argument in profile.get('arguments', {}).get(kind, []):
            if isinstance(argument, str):
                result.append(expand(argument, properties))
            elif allowed(argument.get('rules')):
                values = argument['value']
                if isinstance(values, str):
                    values = [values]
                result.extend(expand(value, properties) for value in values)
    return result


def verified_file(root, artifact):
    path = root / artifact['path']
    assert path.is_file(), f'Missing installed client library: {path}'
    if artifact.get('sha1'):
        assert hashlib.sha1(path.read_bytes()).hexdigest() == artifact['sha1'], f'Checksum mismatch: {path}'
    return path


def profile_client_jar(client, game, profile_id, chain):
    if (not profile_id or profile_id in ('.', '..')
            or Path(profile_id).name != profile_id or '\\' in profile_id):
        raise ValueError('Expected a profile basename for the private client alias')
    # Older installed profiles exclude this basename from the bootstrap module layer.
    declarations = [argument for profile in chain
                    for argument in profile.get('arguments', {}).get('jvm', [])
                    if isinstance(argument, str) and argument.startswith('-DignoreList=')]
    if not declarations:
        return client
    ignored = declarations[-1].split('=', 1)[1].replace('${version_name}', profile_id).split(',')
    if profile_id + '.jar' not in ignored or any(client.name.startswith(prefix) for prefix in ignored):
        return client
    staged = game / (profile_id + '.jar')
    with client.open('rb') as source, staged.open('xb') as output:
        shutil.copyfileobj(source, output)
    return staged


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--client-root', required=True, type=Path)
    parser.add_argument('--profile', required=True)
    parser.add_argument('--java', required=True, type=Path)
    parser.add_argument('--artifact', required=True, type=Path)
    parser.add_argument('--fixture', required=True, type=Path)
    parser.add_argument('--evidence', required=True, type=Path)
    parser.add_argument('--minecraft-version', default='1.20.4')
    args = parser.parse_args()
    root, evidence = args.client_root.resolve(), args.evidence.resolve()
    evidence.mkdir(parents=True, exist_ok=True)
    for name in ['forge-srg-runtime.json', 'forge-production.png', 'forge-production.png.passed']:
        (evidence / name).unlink(missing_ok=True)
    target = load_forge_target(args.minecraft_version)
    version, forge = args.minecraft_version, target['forge']
    validate_forge_profile_id(args.profile, version, forge)
    chain = profile_chain(root, args.profile)
    assert chain[0]['id'] == version, f'Expected exact Minecraft{version} base profile'
    validate_forge_profile(chain[-1], version, forge)
    assert chain[-1]['id'] == args.profile, 'Installed profile id differs from requested name'
    # A child Maven coordinate overrides its parent at group/artifact/classifier.
    libraries = {}
    for profile in chain:
        for library in profile.get('libraries', []):
            coordinate = library['name'].split(':')
            libraries[tuple(coordinate[:2] + coordinate[3:])] = library
    with tempfile.TemporaryDirectory(prefix='minetex-srg-client-') as temporary:
        game = Path(temporary)
        natives = game / 'natives'
        natives.mkdir()
        mods = game / 'mods'
        mods.mkdir()
        for artifact in [args.artifact, args.fixture]:
            shutil.copyfile(artifact, mods / artifact.name)
        classpath = []
        for library in libraries.values():
            if not allowed(library.get('rules')):
                continue
            downloads = library.get('downloads', {})
            artifact = downloads.get('artifact')
            if artifact:
                classpath.append(verified_file(root / 'libraries', artifact))
            else:
                coordinate = library['name'].split(':')
                group, name, library_version = coordinate[:3]
                classifier = '-' + coordinate[3] if len(coordinate) > 3 else ''
                path = root / 'libraries' / group.replace('.', '/') / name / library_version / f'{name}-{library_version}{classifier}.jar'
                assert path.is_file(), f'Missing installed Forge library: {path}'
                classpath.append(path)
            classifier = library.get('natives', {}).get('linux')
            if classifier:
                classifier = classifier.replace('${arch}', '64')
                archive = verified_file(root / 'libraries', downloads['classifiers'][classifier])
                excludes = library.get('extract', {}).get('exclude', ['META-INF/'])
                with ZipFile(archive) as source:
                    for name in source.namelist():
                        if name.endswith('/') or any(name.startswith(prefix) for prefix in excludes):
                            continue
                        assert not Path(name).is_absolute() and '..' not in Path(name).parts
                        target = natives / name
                        target.parent.mkdir(parents=True, exist_ok=True)
                        target.write_bytes(source.read(name))
        jar_version = next((p['jar'] for p in reversed(chain) if 'jar' in p), chain[0]['id'])
        client = root / 'versions' / jar_version / (jar_version + '.jar')
        assert client.is_file(), f'Missing installed vanilla client: {client}'
        expected = chain[0].get('downloads', {}).get('client', {}).get('sha1')
        if expected:
            assert hashlib.sha1(client.read_bytes()).hexdigest() == expected, 'Vanilla client checksum mismatch'
        classpath.append(profile_client_jar(client, game, args.profile, chain))
        index = next(p['assetIndex']['id'] for p in reversed(chain) if 'assetIndex' in p)
        properties = {
            'natives_directory': str(natives), 'launcher_name': 'MineTeXProductionProof',
            'launcher_version': '1', 'classpath': os.pathsep.join(map(str, classpath)),
            'classpath_separator': os.pathsep, 'library_directory': str(root / 'libraries'),
            'auth_player_name': 'MineTeXProof', 'auth_uuid': 'cf4a01bcdafa37ab93f4f738d637a9f2',
            'auth_access_token': '0', 'auth_session': '0', 'user_type': 'legacy',
            'user_properties': '{}', 'clientid': '', 'auth_xuid': '',
            'version_name': args.profile, 'version_type': 'release', 'game_directory': str(game),
            'assets_root': str(root / 'assets'), 'assets_index_name': index,
        }
        jvm = arguments(chain, 'jvm', properties)
        game_args = arguments(chain, 'game', properties)
        main_class = next(p['mainClass'] for p in reversed(chain) if 'mainClass' in p)
        assert main_class != 'net.minecraft.client.main.Main', 'Expected Forge production bootstrap'
        assert not any('userdev' in value.lower() for value in [*jvm, *game_args]), 'Userdev launch rejected'
        assert not any('mixin.config' in value or 'refMapRemapping' in value for value in [*jvm, *game_args])
        # Forge 49.0.2 omits this property and otherwise searches the isolated game directory.
        command = [str(args.java.resolve()), '-Xms32m', '-Xmx2G',
                   '-Dminetex.smoke.screenshot=' + str(evidence / 'forge-production.png'),
                   '-DlibraryDirectory=' + str(root / 'libraries'),
                   *jvm, main_class, *game_args, '--width', '1280', '--height', '720']
        (game / 'options.txt').write_text('soundCategory_master:0.0\nnarrator:0\npauseOnLostFocus:false\nmaxFps:30\n')
        (evidence / 'forge-production-command.json').write_text(json.dumps(command, indent=2) + '\n')
        with (evidence / 'forge-production.log').open('w') as log:
            result = subprocess.run(['timeout', '300s', 'xvfb-run', '-a', '-s',
                                     '-screen 0 1280x720x24 -nolisten tcp', *command],
                                    cwd=game, stdout=log, stderr=subprocess.STDOUT,
                                    env={**os.environ, 'LIBGL_ALWAYS_SOFTWARE': '1', 'ALSOFT_DRIVERS': 'null'})
        assert result.returncode == 0, f'Production client failed: {result.returncode}; see forge-production.log'
        report = json.loads((evidence / 'forge-srg-runtime.json').read_text())
        assert report['minecraft'] == version and report['forge'] == forge
        assert report['production'] is True and report['naming'] == 'srg'
        loaded = Path(report['artifact_path']).resolve()
        assert loaded == (mods / args.artifact.name).resolve(), 'Unexpected loaded MineTeX ModFile'
        digest = hashlib.sha256(args.artifact.read_bytes()).hexdigest()
        assert report['artifact_sha256'] == digest == hashlib.sha256(loaded.read_bytes()).hexdigest()
        log = (evidence / 'forge-production.log').read_text()
        assert 'MINETEX_SMOKE reached natural TitleScreen' in log and 'MINETEX_SMOKE PASS' in log
        assert 'MINETEX_PRODUCTION_SMOKE runtime=production naming=srg' in log
        assert 'LoadingErrorScreen' not in log and 'Missing metadata in pack mod:' not in log
        assert (evidence / 'forge-production.png').is_file()
        assert (evidence / 'forge-production.png.passed').is_file()
        print('PASS exact packaged Forge SRG client:', args.artifact, digest)


if __name__ == '__main__':
    main()
