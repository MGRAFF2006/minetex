#!/usr/bin/env python3
"""Exact installer pins must be validated before any installation or download."""
import json
from pathlib import Path
import tempfile
from forge_target import load_forge_target, validate_forge_profile


def main():
    with tempfile.TemporaryDirectory(prefix='minetex-forge-target-') as temporary:
        root = Path(temporary)
        (root / 'compat').mkdir()
        (root / 'versions.json').write_text('{}')
        catalog = root / 'compat/versions.json'
        target = {'forge': '1.20.3-49.0.2', 'forge_srg': True,
                  'forge_installer_sha1': '652287f19aed44ad920631c6a62a9a3ffe62fb87'}

        def write(value):
            catalog.write_text(json.dumps({'1.20.3': value}))

        write(target)
        assert load_forge_target('1.20.3', root) == target
        for digest in (None, '', target['forge_installer_sha1'].upper(),
                       target['forge_installer_sha1'][:-1], 'g' * 40, 'a' * 41):
            write({**target, 'forge_installer_sha1': digest})
            try:
                load_forge_target('1.20.3', root)
            except ValueError as error:
                assert 'lowercase 40-hex' in str(error)
            else:
                raise AssertionError(f'Accepted invalid installer checksum: {digest!r}')
        for change in ({'forge': '1.20.4-49.2.13'}, {'forge': None},
                       {'loaders': ['fabric']}, {'forge_srg': False}):
            write({**target, **change})
            try:
                load_forge_target('1.20.3', root)
            except ValueError:
                pass
            else:
                raise AssertionError(f'Accepted incompatible target: {change!r}')
        write(target)
        for version in ('1.20', '../1.20.3', '1.20.3-SNAPSHOT'):
            try:
                load_forge_target(version, root)
            except ValueError:
                pass
            else:
                raise AssertionError(f'Accepted unsupported version: {version!r}')
    profile = {'id': '1.20.3-forge49.0.2', 'inheritsFrom': '1.20.3',
               'libraries': [{'name': 'net.minecraftforge:forge:1.20.3-49.0.2:universal'}]}
    validate_forge_profile(profile, '1.20.3', '1.20.3-49.0.2')
    validate_forge_profile({**profile, 'id': '1.20.3-forge-49.0.2'}, '1.20.3', '1.20.3-49.0.2')
    for change in ({'id': '1.20.3-forge49.0.20'}, {'inheritsFrom': '1.20.4'},
                   {'id': 'wrong-forge49.0.2'}, {'libraries': []},
                   {'libraries': [{'name': 'net.minecraftforge:forge:1.20.4-49.2.13:universal'}]}):
        try:
            validate_forge_profile({**profile, **change}, '1.20.3', '1.20.3-49.0.2')
        except ValueError:
            pass
        else:
            raise AssertionError(f'Accepted wrong installed profile: {change!r}')
    print('PASS: exact SRG target, checksum and both official profile-name forms')


if __name__ == '__main__':
    main()
