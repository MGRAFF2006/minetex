#!/usr/bin/env python3
"""Create small binary test inputs on the verification host; no downloads."""
from pathlib import Path
import struct
import sys
import zlib

folder = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).parent
folder.mkdir(parents=True, exist_ok=True)
width, height = 320, 96
colors = [(39, 90, 146), (53, 151, 148), (233, 187, 69), (189, 74, 71)]
raw = bytearray()
for y in range(height):
    raw.append(0)
    for x in range(width):
        color = colors[x // 80]
        raw.extend(tuple(min(255, value + (18 if y < height // 2 else 0)) for value in color))

def chunk(kind, data):
    return struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data))

png = b'\x89PNG\r\n\x1a\n'
png += chunk(b'IHDR', struct.pack('>IIBBBBB', width, height, 8, 2, 0, 0, 0))
png += chunk(b'IDAT', zlib.compress(bytes(raw))) + chunk(b'IEND', b'')
(folder / 'sample-image.png').write_bytes(png)
(folder / 'invalid.pdf').write_bytes(b'This is not a PDF document.\n')

# A syntactically valid PDF with a page far beyond the reader's safe geometry.
objects = [
    b'<< /Type /Catalog /Pages 2 0 R >>',
    b'<< /Type /Pages /Kids [3 0 R] /Count 1 >>',
    b'<< /Type /Page /Parent 2 0 R /MediaBox [0 0 1000000 1000000] >>',
]
pdf = bytearray(b'%PDF-1.4\n')
offsets = [0]
for index, value in enumerate(objects, 1):
    offsets.append(len(pdf))
    pdf.extend(f'{index} 0 obj\n'.encode() + value + b'\nendobj\n')
xref = len(pdf)
pdf.extend(b'xref\n0 4\n0000000000 65535 f \n')
for offset in offsets[1:]:
    pdf.extend(f'{offset:010d} 00000 n \n'.encode())
pdf.extend(f'trailer\n<< /Size 4 /Root 1 0 R >>\nstartxref\n{xref}\n%%EOF\n'.encode())
(folder / 'huge-page.pdf').write_bytes(pdf)
