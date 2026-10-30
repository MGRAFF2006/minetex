"""Resolve an exact SRG production target before touching an installation."""
import json
from pathlib import Path
import re


def load_forge_target(version, repository=None):
    if not isinstance(version, str) or not re.fullmatch(r'[0-9]+(?:\.[0-9]+)+', version):
        raise ValueError('Expected an exact stable Minecraft version')
    repository = Path(repository) if repository else Path(__file__).resolve().parents[1]
    targets = json.loads((repository / 'versions.json').read_text())
    legacy_path = repository / 'compat/versions.json'
    if legacy_path.exists():
        legacy = json.loads(legacy_path.read_text())
        if targets.keys() & legacy.keys():
            raise ValueError('Duplicate Minecraft targets in catalogs')
        targets.update(legacy)
    target = targets.get(version)
    if not isinstance(target, dict) or 'forge' not in target.get('loaders', ['fabric', 'forge']):
        raise ValueError(f'Minecraft {version} has no selected Forge target')
    forge = target.get('forge')
    if not isinstance(forge, str) or not re.fullmatch(re.escape(version) + r'-[0-9]+(?:\.[0-9]+)+', forge):
        raise ValueError(f'Minecraft {version} needs its exact Forge dependency pin')
    if target.get('forge_srg') is not True:
        raise ValueError(f'Minecraft {version} is not an SRG production target')
    digest = target.get('forge_installer_sha1')
    if not isinstance(digest, str) or not re.fullmatch(r'[0-9a-f]{40}', digest):
        raise ValueError(f'Minecraft {version} needs a lowercase 40-hex forge_installer_sha1')
    return target


def validate_forge_profile_id(profile_id, version, forge):
    """Forge has shipped both forge-VERSION and forgeVERSION profile names."""
    suffix = forge.split('-', 1)[1]
    expected_ids = {f'{version}-forge-{suffix}', f'{version}-forge{suffix}'}
    if not isinstance(profile_id, str) or profile_id not in expected_ids:
        raise ValueError(f'Expected exact Forge{forge} profile for Minecraft{version}')


def validate_forge_profile(profile, version, forge):
    validate_forge_profile_id(profile.get('id'), version, forge)
    if profile.get('inheritsFrom') != version:
        raise ValueError(f'Expected exact Forge{forge} profile for Minecraft{version}')
    expected_libraries = {f'net.minecraftforge:forge:{forge}:universal',
                          f'net.minecraftforge:fmlloader:{forge}'}
    if not any(library.get('name') in expected_libraries for library in profile.get('libraries', [])):
        raise ValueError(f'Forge profile has no exact {forge} runtime library')
