#!/usr/bin/env python3
"""Check the actual named/SRG artifacts against Renamer's generated mappings."""
import json
from pathlib import Path
import re
import struct
import sys
from zipfile import ZipFile


def method_refs(bytecode):
    """Read JVM constant-pool member references without depending on a JDK install."""
    assert bytecode[:4] == b'\xca\xfe\xba\xbe', 'Invalid class file'
    count = struct.unpack_from('>H', bytecode, 8)[0]
    pool = [None] * count
    offset, index = 10, 1
    while index < count:
        tag = bytecode[offset]
        offset += 1
        if tag == 1:
            size = struct.unpack_from('>H', bytecode, offset)[0]
            offset += 2
            pool[index] = bytecode[offset:offset + size].decode('utf-8', errors='replace')
            offset += size
        elif tag in (7, 8, 16, 19, 20):
            pool[index] = (tag, struct.unpack_from('>H', bytecode, offset)[0])
            offset += 2
        elif tag in (9, 10, 11, 12, 17, 18):
            pool[index] = (tag, *struct.unpack_from('>HH', bytecode, offset))
            offset += 4
        elif tag in (3, 4):
            offset += 4
        elif tag in (5, 6):
            offset += 8
            index += 1
        elif tag == 15:
            offset += 3
        else:
            raise AssertionError(f'Unsupported constant pool tag {tag}')
        index += 1
    refs = set()
    for item in pool:
        if isinstance(item, tuple) and item[0] in (10, 11):
            owner = pool[pool[item[1]][1]]
            _, name, descriptor = pool[item[2]]
            refs.add((owner, pool[name], pool[descriptor]))
    return refs


def mappings(path):
    classes, methods = {}, {}
    owner = None
    for line in path.read_text().splitlines():
        words = line.split()
        if not words or words[0] == 'tsrg2':
            continue
        if not line[0].isspace():
            owner = words[0]
            classes[owner] = words[1]
        elif not line.startswith('\t\t') and len(words) >= 3 and words[1].startswith('('):
            methods[(owner, words[0], words[1])] = words[2]
    def descriptor(value):
        return re.sub(r'L([^;]+);', lambda match: 'L' + classes.get(match[1], match[1]) + ';', value)
    return {key: (classes.get(key[0], key[0]), name, descriptor(key[2]))
            for key, name in methods.items()}


def main():
    version = sys.argv[1]
    folder = Path(f'forge/build/{version}')
    mod_version = next(line.split('=', 1)[1] for line in Path('gradle.properties').read_text().splitlines()
                       if line.startswith('mod_version='))
    stem = f'minetex-forge-{version}-{mod_version}'
    named = folder / 'libs' / (stem + '-dev.jar')
    production = folder / 'libs' / (stem + '-srg.jar')
    mapped = mappings(folder / 'mappings/mergeMixinMappings.tsrg')
    checked = 0
    with ZipFile(named) as before, ZipFile(production) as after:
        names = after.namelist()
        assert len(names) == len(set(names)), 'Duplicate SRG JAR entries'
        assert set(names) == set(before.namelist()), 'Remapper changed packaged entry set'
        assert not any('smoke' in name.lower() for name in names), 'Leaked fixture entry'
        assert 'fabric.mod.json' not in names, 'Fabric metadata leaked into Forge'
        refmap = json.loads(after.read('minetex.refmap.json'))
        assert refmap['mappings'] and refmap['data']['searge'], 'Empty production refmap'
        assert 'smoke' not in json.dumps(refmap).lower(), 'Leaked fixture refmap entries'
        assert 'dev/minetex/core/FormulaRenderer.class' in names, 'Missing renderer'
        assert after.read('LICENSE-MineTeX') == Path('LICENSE').read_bytes(), 'MineTeX license changed'
        for notice in Path('forge/src/main/resources/META-INF/licenses').rglob('*'):
            if notice.is_file():
                entry = notice.relative_to('forge/src/main/resources').as_posix()
                assert after.read(entry) == notice.read_bytes(), f'Bundled notice changed: {entry}'
        core_classes = list(Path('core/build/classes/java/main').rglob('*.class'))
        assert core_classes, 'Missing compiled core bytecode for comparison'
        for compiled in core_classes:
            entry = compiled.relative_to('core/build/classes/java/main').as_posix()
            assert after.read(entry) == compiled.read_bytes(), f'Core bytecode changed: {entry}'
        for name in names:
            old, new = before.read(name), after.read(name)
            if (name.endswith('.class') and name.startswith('dev/minetex/')
                    and not name.startswith('dev/minetex/core/')):
                refs = method_refs(new)
                for source in method_refs(old):
                    target = mapped.get(source)
                    if target is not None and target != source:
                        assert target in refs, f'{name}: unmapped method reference {source} -> {target}'
                        checked += 1
            elif name != 'META-INF/MANIFEST.MF':
                assert old == new, f'Remapper modified preserved entry: {name}'
        assert checked, 'No real mapped game method references checked'
    print(f'PASS {production}: {checked} mapped method references; core, resources and notices preserved')


if __name__ == '__main__':
    main()
