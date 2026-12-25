"""Writes bumpy spheres as .glb with a chosen triangle count, for benchmarking Ponya's renderer.
Usage: python3 make_heavy.py   (writes heavy-100k.glb and heavy-1m.glb here)"""
import json, math, struct, array

def glb(path, tris):
    n = int(math.sqrt(tris / 2))                      # n x n quads, two triangles each
    pos = array.array('f'); nor = array.array('f'); idx = array.array('I')
    for i in range(n + 1):
        v = math.pi * i / n
        for j in range(n + 1):
            u = 2 * math.pi * j / n
            r = 1 + 0.06 * math.sin(9 * u) * math.sin(7 * v)     # bumps, so it is not a plain ball
            x, y, z = math.sin(v) * math.cos(u), math.cos(v), math.sin(v) * math.sin(u)
            pos.extend((x * r, y * r, z * r)); nor.extend((x, y, z))
    for i in range(n):
        for j in range(n):
            a = i * (n + 1) + j; b = a + n + 1
            idx.extend((a, b, a + 1, a + 1, b, b + 1))
    count = (n + 1) ** 2
    blob = pos.tobytes() + nor.tobytes() + idx.tobytes()
    doc = {
        "asset": {"version": "2.0"}, "scene": 0, "scenes": [{"nodes": [0]}], "nodes": [{"mesh": 0}],
        "materials": [{"pbrMetallicRoughness": {"baseColorFactor": [0.95, 0.45, 0.3, 1], "metallicFactor": 0.1, "roughnessFactor": 0.5}}],
        "meshes": [{"primitives": [{"attributes": {"POSITION": 0, "NORMAL": 1}, "indices": 2, "material": 0}]}],
        "buffers": [{"byteLength": len(blob)}],
        "bufferViews": [
            {"buffer": 0, "byteOffset": 0, "byteLength": count * 12, "target": 34962},
            {"buffer": 0, "byteOffset": count * 12, "byteLength": count * 12, "target": 34962},
            {"buffer": 0, "byteOffset": count * 24, "byteLength": len(idx) * 4, "target": 34963}],
        "accessors": [
            {"bufferView": 0, "componentType": 5126, "count": count, "type": "VEC3", "min": [-1.06] * 3, "max": [1.06] * 3},
            {"bufferView": 1, "componentType": 5126, "count": count, "type": "VEC3"},
            {"bufferView": 2, "componentType": 5125, "count": len(idx), "type": "SCALAR"}],
    }
    j = json.dumps(doc).encode(); j += b' ' * (-len(j) % 4); blob += b'\0' * (-len(blob) % 4)
    with open(path, 'wb') as f:
        f.write(struct.pack('<III', 0x46546C67, 2, 28 + len(j) + len(blob)))
        f.write(struct.pack('<II', len(j), 0x4E4F534A) + j + struct.pack('<II', len(blob), 0x004E4942) + blob)
    print(path, len(idx) // 3, 'triangles')

glb('heavy-100k.glb', 100_000)
glb('heavy-1m.glb', 1_000_000)
