// Generates the built-in dice model: node tools/make-dice.mjs
// Rounded red cube with white pips, written as a binary glTF (.glb).
import { writeFileSync } from 'node:fs';

const R = 0.22, N = 32;
const pos = [], nor = [], idx = [];          // body
const ppos = [], pnor = [], pidx = [];       // pips

// face frames: normal axis n, and the two in-plane axes u, v (right-handed: u x v = n)
const faces = [
  { n: [0, 0, 1], u: [1, 0, 0], v: [0, 1, 0], pips: 1 },
  { n: [0, 0, -1], u: [-1, 0, 0], v: [0, 1, 0], pips: 6 },
  { n: [1, 0, 0], u: [0, 0, -1], v: [0, 1, 0], pips: 2 },
  { n: [-1, 0, 0], u: [0, 0, 1], v: [0, 1, 0], pips: 5 },
  { n: [0, 1, 0], u: [1, 0, 0], v: [0, 0, -1], pips: 3 },
  { n: [0, -1, 0], u: [1, 0, 0], v: [0, 0, 1], pips: 4 },
];
const at = (f, a, b, c) => [0, 1, 2].map(i => f.u[i] * a + f.v[i] * b + f.n[i] * c);
const clamp = x => Math.max(-(1 - R), Math.min(1 - R, x));

for (const f of faces) {
  const base = pos.length / 3;
  for (let j = 0; j <= N; j++) for (let i = 0; i <= N; i++) {
    const p = at(f, -1 + 2 * i / N, -1 + 2 * j / N, 1);
    const c = p.map(clamp);
    const d = p.map((x, k) => x - c[k]);
    const len = Math.hypot(...d);
    const dn = d.map(x => x / len);
    pos.push(...c.map((x, k) => x + dn[k] * R));
    nor.push(...dn);
  }
  for (let j = 0; j < N; j++) for (let i = 0; i < N; i++) {
    const a = base + j * (N + 1) + i, b = a + 1, c = a + N + 1, d = c + 1;
    idx.push(a, b, d, a, d, c);
  }
}

const S = 0.46, layouts = {
  1: [[0, 0]],
  2: [[-S, S], [S, -S]],
  3: [[-S, S], [0, 0], [S, -S]],
  4: [[-S, S], [S, S], [-S, -S], [S, -S]],
  5: [[-S, S], [S, S], [0, 0], [-S, -S], [S, -S]],
  6: [[-S, S], [S, S], [-S, 0], [S, 0], [-S, -S], [S, -S]],
};
for (const f of faces) for (const [cx, cy] of layouts[f.pips]) {
  const base = ppos.length / 3, K = 28, r = 0.17;
  ppos.push(...at(f, cx, cy, 1.004)); pnor.push(...f.n);
  for (let k = 0; k < K; k++) {
    const t = 2 * Math.PI * k / K;
    ppos.push(...at(f, cx + r * Math.cos(t), cy + r * Math.sin(t), 1.004)); pnor.push(...f.n);
  }
  for (let k = 0; k < K; k++) pidx.push(base, base + 1 + k, base + 1 + (k + 1) % K);
}

const chunks = [], views = [], accessors = [];
let offset = 0;
function add(typed, type, componentType, target, minmax) {
  const buf = Buffer.from(typed.buffer);
  const pad = (4 - buf.length % 4) % 4;
  views.push({ buffer: 0, byteOffset: offset, byteLength: buf.length, target });
  const acc = { bufferView: views.length - 1, componentType, count: typed.length / (type === 'VEC3' ? 3 : 1), type };
  if (minmax) {
    acc.min = [0, 1, 2].map(k => Math.min(...typed.filter((_, i) => i % 3 === k)));
    acc.max = [0, 1, 2].map(k => Math.max(...typed.filter((_, i) => i % 3 === k)));
  }
  accessors.push(acc);
  chunks.push(buf, Buffer.alloc(pad));
  offset += buf.length + pad;
  return accessors.length - 1;
}
const prim = (p, n, i, material) => ({
  attributes: { POSITION: add(new Float32Array(p), 'VEC3', 5126, 34962, true), NORMAL: add(new Float32Array(n), 'VEC3', 5126, 34962) },
  indices: add(new Uint16Array(i), 'SCALAR', 5123, 34963), material,
});
const gltf = {
  asset: { version: '2.0', generator: 'orb make-dice' },
  scene: 0, scenes: [{ nodes: [0] }], nodes: [{ mesh: 0, name: 'dice' }],
  meshes: [{ primitives: [prim(pos, nor, idx, 0), prim(ppos, pnor, pidx, 1)] }],
  materials: [
    { name: 'body', pbrMetallicRoughness: { baseColorFactor: [0.74, 0.06, 0.08, 1], metallicFactor: 0, roughnessFactor: 0.28 } },
    { name: 'pips', pbrMetallicRoughness: { baseColorFactor: [0.96, 0.95, 0.92, 1], metallicFactor: 0, roughnessFactor: 0.5 } },
  ],
  accessors, bufferViews: views, buffers: [{ byteLength: offset }],
};
let json = Buffer.from(JSON.stringify(gltf));
json = Buffer.concat([json, Buffer.alloc((4 - json.length % 4) % 4, 0x20)]);
const bin = Buffer.concat(chunks);
const head = Buffer.alloc(12);
head.writeUInt32LE(0x46546c67, 0); head.writeUInt32LE(2, 4); head.writeUInt32LE(12 + 8 + json.length + 8 + bin.length, 8);
const ch = (len, type) => { const b = Buffer.alloc(8); b.writeUInt32LE(len, 0); b.writeUInt32LE(type, 4); return b; };
const out = new URL('../app/src/main/assets/dice.glb', import.meta.url);
writeFileSync(out, Buffer.concat([head, ch(json.length, 0x4e4f534a), json, ch(bin.length, 0x004e4942), bin]));
console.log('dice.glb', pos.length / 3 + ppos.length / 3, 'verts');
