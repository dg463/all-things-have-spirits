"""Generate an empty 32x8x32 GameTest NBT; standard library only."""
import gzip
import struct
from pathlib import Path

def text(s):
    b = s.encode('utf-8')
    return struct.pack('>H', len(b)) + b

def tag(t, name, payload):
    return bytes([t]) + text(name) + payload

root = bytearray(b'\x0a\x00\x00')
root += tag(3, 'DataVersion', struct.pack('>i', 3465))
root += tag(9, 'size', b'\x03' + struct.pack('>iiii', 3, 32, 8, 32))
root += tag(9, 'palette', b'\x0a' + struct.pack('>i', 1) + tag(8, 'Name', text('minecraft:air')) + b'\x00')
root += tag(9, 'blocks', b'\x0a' + struct.pack('>i', 0))
root += tag(9, 'entities', b'\x0a' + struct.pack('>i', 0))
root += b'\x00'
out = Path(__file__).resolve().parent / 'game/resources/data/all_things_have_spirits/structures/empty.nbt'
out.parent.mkdir(parents=True, exist_ok=True)
out.write_bytes(gzip.compress(root, mtime=0))
print(out)
