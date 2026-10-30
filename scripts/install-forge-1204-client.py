#!/usr/bin/env python3
"""Stage checksum-verified official inputs, then run Forge's genuine installer."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import runpy
import subprocess
from urllib.request import Request, urlopen
from zipfile import ZipFile
from forge_target import load_forge_target

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('client_root', type=Path, help='isolated client installation directory')
parser.add_argument('java', type=Path, help='Java 17 executable')
parser.add_argument('--minecraft-version', default='1.20.4')
args = parser.parse_args()
target = load_forge_target(args.minecraft_version)
MC = args.minecraft_version
FORGE = target['forge']
ROOT = args.client_root.resolve()
JAVA = str(args.java.resolve())
HOME = Path.home()
allowed = runpy.run_path(str(Path(__file__).with_name('verify-forge-1204-client.py')))['allowed']
CACHE = HOME / '.gradle/caches'
ROOT.mkdir(parents=True, exist_ok=True)
# Index names only. Verify actual content against each official SHA before reuse.
CACHED = {}
for jar in CACHE.rglob('*.jar'):
    CACHED.setdefault(jar.name, []).append(jar)


def obtain(url, path, sha1=None, aliases=()):
    path.parent.mkdir(parents=True, exist_ok=True)
    if path.is_file() and (not sha1 or hashlib.sha1(path.read_bytes()).hexdigest() == sha1):
        return path
    path.unlink(missing_ok=True)
    if sha1:
        for name in [path.name, *aliases]:
            for candidate in CACHED.get(name, []):
                if hashlib.sha1(candidate.read_bytes()).hexdigest() == sha1:
                    os.link(candidate, path)
                    print('CACHE', path, flush=True)
                    return path
    temporary = path.with_suffix(path.suffix + '.download')
    subprocess.run(['curl', '--fail', '--location', '--retry', '1', '--max-time', '120',
                    '--silent', '--show-error', '--output', str(temporary), url], check=True)
    if sha1:
        assert hashlib.sha1(temporary.read_bytes()).hexdigest() == sha1, f'Bad download checksum: {url}'
    temporary.replace(path)
    return path


def json_url(url):
    with urlopen(Request(url, headers={'User-Agent': 'MineTeXVerification/1'})) as source:
        return json.load(source)


def library(record):
    artifact = record.get('downloads', {}).get('artifact')
    if artifact and artifact.get('url'):
        obtain(artifact['url'], ROOT / 'libraries' / artifact['path'], artifact.get('sha1'))
    native = record.get('natives', {}).get('linux')
    if native:
        native = native.replace('${arch}', '64')
        artifact = record['downloads']['classifiers'][native]
        obtain(artifact['url'], ROOT / 'libraries' / artifact['path'], artifact.get('sha1'))


existing_profile = ROOT / 'forge-profile.json'
if existing_profile.exists():
    existing = json.loads(existing_profile.read_text())
    assert existing.get('inheritsFrom') == MC and existing['id'].endswith('-' + FORGE.split('-', 1)[1]), \
        'Client installation belongs to a different exact target; use an isolated root'
installer = obtain(f'https://maven.minecraftforge.net/net/minecraftforge/forge/{FORGE}/forge-{FORGE}-installer.jar',
                   ROOT / f'forge-{FORGE}-installer.jar', target['forge_installer_sha1'])
with ZipFile(installer) as archive:
    install = json.loads(archive.read('install_profile.json'))
    forge = json.loads(archive.read('version.json'))
assert install['minecraft'] == MC and forge['inheritsFrom'] == MC, 'Installer has a different Minecraft target'
assert forge['id'].endswith('-' + FORGE.split('-', 1)[1]), 'Installer has a different Forge pin'
(ROOT / 'installer-profile.json').write_text(json.dumps(install, indent=2) + '\n')
(ROOT / 'forge-profile.json').write_text(json.dumps(forge, indent=2) + '\n')
manifest = json_url('https://piston-meta.mojang.com/mc/game/version_manifest_v2.json')
version = next(item for item in manifest['versions'] if item['id'] == MC)
profile_path = ROOT / 'versions' / MC / (MC + '.json')
obtain(version['url'], profile_path, version['sha1'])
vanilla = json.loads(profile_path.read_text())
client = vanilla['downloads']['client']
obtain(client['url'], ROOT / 'versions' / MC / (MC + '.jar'), client['sha1'], aliases=['client.jar'])
for profile in [vanilla, forge, install]:
    for record in profile.get('libraries', []):
        if allowed(record.get('rules')):
            library(record)
profiles = ROOT / 'launcher_profiles.json'
if not profiles.exists():
    profiles.write_text('{"profiles":{}}\n')
with (ROOT / 'installer.log').open('w') as output:
    subprocess.run([JAVA, '-Xmx900m', '-jar', str(installer), '--installClient', str(ROOT), '--offline'],
                   cwd=ROOT, stdout=output, stderr=subprocess.STDOUT, check=True)
asset = vanilla['assetIndex']
index_path = obtain(asset['url'], ROOT / 'assets/indexes' / (asset['id'] + '.json'), asset['sha1'])
index = json.loads(index_path.read_text())
shared = HOME / '.gradle/caches/fabric-loom/assets/objects'
for record in index['objects'].values():
    digest = record['hash']
    target = ROOT / 'assets/objects' / digest[:2] / digest
    candidate = shared / digest[:2] / digest
    if not target.exists() and candidate.is_file() and hashlib.sha1(candidate.read_bytes()).hexdigest() == digest:
        target.parent.mkdir(parents=True, exist_ok=True)
        os.link(candidate, target)
    elif not target.exists():
        obtain('https://resources.download.minecraft.net/' + digest[:2] + '/' + digest, target, digest)
print('INSTALLED PROFILE', forge['id'], flush=True)
