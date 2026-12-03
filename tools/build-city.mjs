import { readFile, writeFile, mkdir } from 'node:fs/promises';
import { resolve, dirname, sep } from 'node:path';
import { pathToFileURL, fileURLToPath } from 'node:url';
import { registerHooks } from 'node:module';
import * as THREE from 'three';
import { MeshoptSimplifier } from 'three/addons/libs/meshopt_simplifier.module.js';
import { writeCityGLB } from './write-glb.mjs';

if (!process.argv[2]) throw new Error('Usage: npm run city -- /path/to/unzipped-nyc-kit [output.glb]');
const folder = pathToFileURL(resolve(process.argv[2]) + sep);
const output = process.argv[3] ?? fileURLToPath(new URL('../assets/city.glb', import.meta.url));
const kitModule = (name) => import(new URL(name, folder));
const threeRoot = new URL('../', import.meta.resolve('three'));
registerHooks({
  resolve(id, context, next) {
    if (id === 'three') return { url: new URL('build/three.module.js', threeRoot).href, shortCircuit: true };
    if (id.startsWith('three/addons/')) return { url: new URL('examples/jsm/' + id.slice(13), threeRoot).href, shortCircuit: true };
    return next(id, context);
  }
});

// The kit's folder API resolves browser-relative URLs and fetches local manifests.
globalThis.document = { baseURI: folder.href };
globalThis.fetch = async (url) => {
  const local = new URL(url);
  if (local.protocol !== 'file:') throw new Error('The build requires a local kit folder');
  return new Response(await readFile(local));
};
const { buildKit } = await kitModule('kit.mjs');
const { mergeAssets } = await kitModule('merge.mjs');
const place = await buildKit({ folder: folder.href, city: { seed: 7, blocks: [4, 3] },
  merge: false, keep: [], people: 'none', night: false });
if (place.missing.length) throw new Error('Incomplete kit: ' + place.missing.join(', '));
await MeshoptSimplifier.ready;

const entries = [];
const material = new THREE.MeshStandardMaterial({ vertexColors: true });
const geometryCache = new WeakMap();
function levelGeometry(source, fraction) {
  let levels = geometryCache.get(source);
  if (!levels) geometryCache.set(source, levels = new Map());
  if (levels.has(fraction)) return levels.get(fraction);
  const g = source.clone();
  const pos = g.attributes.position;
  const index = g.index?.array ?? Uint32Array.from({ length: pos.count }, (_, i) => i);
  if (fraction < 1 && index.length >= 90) {
    const max = Math.max(12, Math.floor(index.length / 3 * fraction) * 3);
    const [simple] = MeshoptSimplifier.simplify(index, pos.array, pos.itemSize, max, 0.1, ['Permissive', 'Prune']);
    g.setIndex(new THREE.BufferAttribute(simple, 1));
  }
  levels.set(fraction, g);
  return g;
}

function add(object, fraction = 1) {
  object.updateWorldMatrix(true, true);
  object.traverse(node => {
    if (!node.isMesh || node.isSkinnedMesh || !node.visible) return;
    const copy = new THREE.Mesh(levelGeometry(node.geometry, fraction), node.material);
    copy.applyMatrix4(node.matrixWorld);
    entries.push({object: copy});
  });
}

function ground(x0, z0, x1, z1, y, color) {
  const g = new THREE.PlaneGeometry(x1 - x0, z1 - z0).rotateX(-Math.PI / 2);
  g.translate((x0 + x1) / 2, y, (z0 + z1) / 2);
  const c = new THREE.Color(color);
  g.setAttribute('color', new THREE.Float32BufferAttribute(Array.from({length: 4}, () => c.toArray()).flat(), 3));
  entries.push({object: new THREE.Mesh(g, material)});
}

// Cut through the city base and remove one matching 4 m pavement tile so the
// stairwell stays open to the bottom. The other park occupies a generated lot.
ground(-150, -93, -80, 93, -0.12, '#777875');
ground(-76, -93, 151, 93, -0.12, '#777875');
ground(-80, -93, -76, 16, -0.12, '#777875');
ground(-80, 20, -76, 93, -0.12, '#777875');
ground(-80, 16, -76, 20, -1.80, '#474443');
for (const z of [-48, 0]) ground(-120, z-16, -72, z+16, -0.035, '#82936b');
ground(-97.3, -64, -94.7, -32, -0.028, '#c3b398');
ground(-120, -1.6, -98, 1.6, -0.028, '#c3b398');

const near = (p, x, z, distance) => Math.hypot(p.x - x, p.z - z) < distance;
let retained = 0;
for (const {key, row, object} of place.placed) {
  if (key === 'bldg-brownstone') object.getObjectByName('water-tank')?.removeFromParent();
  if (key === 'prop-globe-lamp' && near(row, -101, -1.5, 0.1)) object.position.z -= 3.0;
  if (key === 'tile-sidewalk' && near(row, -78, 18, 0.1)) continue;
  // Clear sight lines to the firehouse door and the shop display windows.
  if (key === 'prop-street-tree' && (near(row, -104, 0, 5.9) || near(row, -107.5, -5.5, 5))) continue;
  const hero = key === 'bldg-firehouse' || near(row, -48, -36, 4) || near(row, -92.5, -53, 6);
  const close = row.x < -37 && row.x > -132 && row.z > -70 && row.z < 31;
  if (key === 'prop-scaffold' || (!close && !hero && /roof-ac|roof-bulkhead|parking-meter|cellar-hatch/.test(key))) continue;
  if (key === 'tile-sidewalk' || key === 'tile-plaza' || key === 'curb-strip') {
    const b = new THREE.Box3().setFromObject(object);
    const inset = key === 'curb-strip' ? 0 : 0.016;
    const colors = { 'tile-sidewalk': '#bab4a9', 'tile-plaza': '#a69a8b', 'curb-strip': '#cfc8bb' };
    ground(b.min.x+inset, b.min.z+inset, b.max.x-inset, b.max.z-inset, b.max.y, colors[key]);
  } else {
    add(object, hero ? 1 : close ? 0.30 : 0.075);
  }
  retained++;
}
add(place.group.getObjectByName('city-road'));
for (const [key, x, z, degrees] of [['bldg-subway', -78, 18, 0], ['bldg-corner-shop', -117, 14, -90]]) {
  const {createAsset} = await kitModule(key + '.mjs');
  const object = createAsset();
  // The entrance module's origin is the stairwell bottom, 1.75 m below its deck.
  object.position.set(x, key === 'bldg-subway' ? -1.75 : 0, z);
  object.rotation.y = THREE.MathUtils.degToRad(degrees);
  add(object);
}
const { merged } = mergeAssets(entries, {keepDynamic:false});
const { bytes, triangles, vertices, colors } = writeCityGLB(merged);
await mkdir(dirname(output), {recursive:true});
await writeFile(output, bytes);
console.log(JSON.stringify({ output, seed:7, blocks:[4,3], placements: place.placed.length,
  retainedKitPlacements:retained, addedLandmarks:2, triangles, vertices, paletteColors:colors, bytes:bytes.length,
  draws:1, materials:1, textures:1 }, null, 2));
