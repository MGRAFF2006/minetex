#!/usr/bin/env python3
"""Upload the release JARs to CurseForge. Without --upload it only prints the plan."""
import argparse
import json
import os
from pathlib import Path
import runpy
import sys
import tomllib
import urllib.error
import urllib.request
import uuid
import zipfile

ROOT = Path(__file__).resolve().parents[2]
API = 'https://minecraft.curseforge.com/api'
release = runpy.run_path(str(ROOT / 'scripts/release-assets.py'))
matrix = runpy.run_path(str(ROOT / 'scripts/ci-matrix.py'))


def minecraft_in(jar, loader):
    """The exact Minecraft version the JAR itself declares."""
    with zipfile.ZipFile(jar) as contents:
        if loader == 'fabric':
            return json.loads(contents.read('fabric.mod.json'))['depends']['minecraft']
        metadata = tomllib.loads(contents.read('META-INF/mods.toml').decode())
        ranges = [entry['versionRange'] for entry in metadata['dependencies']['minetex']
                  if entry['modId'] == 'minecraft']
        return ranges[0].strip('[]')


def plan(directory, release_type):
    version = release['mod_version'](ROOT)
    changelog = (Path(__file__).parent / f'changelog-{version}.md').read_text().strip()
    catalog = matrix['load_catalog'](lambda path: (ROOT / path).read_text())
    newest_first = list(catalog)
    files = []
    # check() requires exactly one JAR per catalog target and loader.
    for jar in release['check'](ROOT, f'v{version}', directory):
        _, loader, minecraft, _ = jar.stem.split('-', 3)
        declared = minecraft_in(jar, loader)
        if declared != minecraft:
            raise SystemExit(f'{jar.name} declares Minecraft {declared}')
        files.append((jar, minecraft, {
            'changelog': changelog,
            'changelogType': 'markdown',
            'displayName': f'MineTeX {version} for {loader.capitalize()} {minecraft}',
            'gameVersionNames': [minecraft, loader.capitalize(), 'Client', f"Java {catalog[minecraft]['java']}"],
            'releaseType': release_type,
        }))
    # Oldest first, so the newest version ends up on top of the file list.
    return sorted(files, key=lambda file: -newest_first.index(file[1]))


class NoRedirect(urllib.request.HTTPRedirectHandler):
    """A redirect must not carry the token to another address."""
    def redirect_request(self, *args):
        return None


def call(path, token, data=None, content_type=None):
    request = urllib.request.Request(API + path, data=data, headers={'X-Api-Token': token})
    if content_type:
        request.add_header('Content-Type', content_type)
    with urllib.request.build_opener(NoRedirect).open(request, timeout=300) as response:
        return json.load(response)


def explain(error, token):
    answer = error.read(2000).decode(errors='replace').replace(token, '[token]')
    return f'CurseForge answered {error.code}: {answer}'


def save(record, done):
    # Replacing the file in one step keeps the old record if this is interrupted.
    unfinished = record.with_suffix('.tmp')
    unfinished.write_text(json.dumps(done, indent=2) + '\n')
    unfinished.replace(record)


def multipart(jar, metadata):
    boundary = uuid.uuid4().hex
    body = (f'--{boundary}\r\nContent-Disposition: form-data; name="metadata"\r\n\r\n{json.dumps(metadata)}\r\n'
            f'--{boundary}\r\nContent-Disposition: form-data; name="file"; filename="{jar.name}"\r\n'
            'Content-Type: application/java-archive\r\n\r\n').encode()
    return body + jar.read_bytes() + f'\r\n--{boundary}--\r\n'.encode(), f'multipart/form-data; boundary={boundary}'


def upload(files, project, token, record):
    try:
        known = {version['name'] for version in call('/game/versions', token)}
    except urllib.error.HTTPError as error:
        raise SystemExit(explain(error, token))
    unknown = sorted({name for _, _, metadata in files for name in metadata['gameVersionNames']} - known)
    if unknown:
        raise SystemExit(f'CurseForge does not know these versions, nothing uploaded: {unknown}')
    done = json.loads(record.read_text()) if record.exists() else {}
    unclear = [name for name, file_id in done.items() if file_id is None]
    if unclear:
        raise SystemExit(f'Unclear whether these reached CurseForge: {unclear}. Look at the project\'s file list, '
                         f'then replace null with the file ID in {record}, or delete the entry to upload again.')
    for jar, _, metadata in files:
        if jar.name in done:
            print(f'{jar.name}: already uploaded')
            continue
        done[jar.name] = None  # stays if the answer never arrives
        save(record, done)
        try:
            done[jar.name] = call(f'/projects/{project}/upload-file', token, *multipart(jar, metadata))['id']
        except urllib.error.HTTPError as error:
            if error.code < 500:  # refused, so nothing was stored
                del done[jar.name]
                save(record, done)
            raise SystemExit(f'{jar.name}: {explain(error, token)}')
        save(record, done)
        print(f'{jar.name}: file {done[jar.name]}')


def main():
    parser = argparse.ArgumentParser(description=__doc__, allow_abbrev=False)
    parser.add_argument('jars', type=Path, help='folder with every JAR of the release')
    parser.add_argument('--upload', action='store_true', help='really upload; reads CURSEFORGE_TOKEN')
    parser.add_argument('--project', type=int, help='numeric CurseForge project ID')
    parser.add_argument('--release-type', choices=['alpha', 'beta', 'release'], default='release')
    args = parser.parse_args()
    files = plan(args.jars, args.release_type)
    if not args.upload:
        for jar, _, metadata in files:
            print(f"{jar.name}: {', '.join(metadata['gameVersionNames'])} ({metadata['releaseType']})")
        print(f'Dry run: {len(files)} files checked, nothing sent.')
        return
    token = os.environ.get('CURSEFORGE_TOKEN', '').strip()
    if not token or not args.project:
        sys.exit('--upload needs --project and CURSEFORGE_TOKEN in the environment.')
    if not all('!' <= character <= '~' for character in token):
        sys.exit('CURSEFORGE_TOKEN contains characters that no token has.')
    upload(files, args.project, token, args.jars / f'curseforge-{args.project}.json')


if __name__ == '__main__':
    main()
