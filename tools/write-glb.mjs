// The native RealityKit bridge consumes baseColorTexture. Convert the kit's
// face colors to a lossless sRGB lookup texture in the same binary as the mesh.
import { deflateSync, crc32 } from 'node:zlib';
import { Vector3, Color } from 'three';

function pngChunk(type, data) {
  const body = Buffer.concat([Buffer.from(type), data]);
  const header = Buffer.alloc(4), footer = Buffer.alloc(4);
  header.writeUInt32BE(data.length);
  footer.writeUInt32BE(crc32(body));
  return Buffer.concat([header, body, footer]);
}

function makePalette(colors, width, height) {
  const scanlines = Buffer.alloc(height * (width * 3 + 1));
  colors.forEach((rgb, i) => {
    const start = Math.floor(i / width) * (width * 3 + 1) + 1 + i % width * 3;
    scanlines.writeUIntBE(rgb, start, 3);
  });
  const header = Buffer.alloc(13);
  header.writeUInt32BE(width);
  header.writeUInt32BE(height, 4);
  header[8] = 8;
  header[9] = 2; // 8-bit RGB, scanline filter 0
  return Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]),
    pngChunk('IHDR', header), pngChunk('IDAT', deflateSync(scanlines)), pngChunk('IEND', Buffer.alloc(0))]);
}

function aligned(data, fill = 0) {
  return Buffer.concat([data, Buffer.alloc((4 - data.length % 4) % 4, fill)]);
}

export function writeCityGLB(root) {
  const positions = [], normals = [], uvIndices = [], indices = [];
  const palette = new Map(), vertices = new Map();
  const a = new Vector3(), b = new Vector3(), c = new Vector3(), normal = new Vector3(), color = new Color();
  const min = [Infinity,Infinity,Infinity], max = [-Infinity,-Infinity,-Infinity];
  root.updateWorldMatrix(true, true);
  root.traverse(mesh => {
    if (!mesh.isMesh) return;
    const g = mesh.geometry;
    const p = g.attributes.position, colors = g.attributes.color;
    const count = g.index?.count ?? p.count;
    for (let i = 0; i < count; i += 3) {
      const ia = g.index?.getX(i) ?? i, ib = g.index?.getX(i+1) ?? i+1, ic = g.index?.getX(i+2) ?? i+2;
      a.fromBufferAttribute(p,ia).applyMatrix4(mesh.matrixWorld);
      b.fromBufferAttribute(p,ib).applyMatrix4(mesh.matrixWorld);
      c.fromBufferAttribute(p,ic).applyMatrix4(mesh.matrixWorld);
      normal.crossVectors(b.sub(a), c.sub(a));
      if (normal.lengthSq() < 1e-15) continue;
      normal.normalize();
      b.add(a); c.add(a);
      const rgb = color.setRGB((colors.getX(ia)+colors.getX(ib)+colors.getX(ic))/3,
        (colors.getY(ia)+colors.getY(ib)+colors.getY(ic))/3, (colors.getZ(ia)+colors.getZ(ib)+colors.getZ(ic))/3).getHex();
      if (!palette.has(rgb)) palette.set(rgb, palette.size);
      const swatch = palette.get(rgb);
      const n = normal.toArray().map(value => Math.round(value * 10000));
      for (const point of [a,b,c]) {
        const xyz = point.toArray().map(value => Math.round(value * 10000));
        const key = xyz.join(',') + '/' + n.join(',') + '/' + swatch;
        let index = vertices.get(key);
        if (index === undefined) {
          index = vertices.size;
          vertices.set(key,index);
          for (let j=0; j<3; j++) {
            const v = Math.fround(xyz[j] / 10000);
            positions.push(v); normals.push(normal.getComponent(j));
            min[j] = Math.min(min[j],v); max[j] = Math.max(max[j],v);
          }
          uvIndices.push(swatch);
        }
        indices.push(index);
      }
    }
  });
  const width = 2 ** Math.ceil(Math.log2(Math.sqrt(palette.size)));
  const height = 2 ** Math.ceil(Math.log2(Math.ceil(palette.size/width)));
  const uvs = new Float32Array(uvIndices.length * 2);
  uvIndices.forEach((s,i) => {
    uvs[i*2] = (s % width + 0.5) / width;
    uvs[i*2+1] = (Math.floor(s/width) + 0.5) / height;
  });
  const chunks = [], views = [];
  let byteOffset = 0;
  function append(data, target) {
    const view = {buffer:0,byteOffset,byteLength:data.length};
    if (target) view.target = target;
    views.push(view);
    const chunk = aligned(data);
    chunks.push(chunk); byteOffset += chunk.length;
  }
  append(Buffer.from(Float32Array.from(positions).buffer), 34962);
  append(Buffer.from(Float32Array.from(normals).buffer), 34962);
  append(Buffer.from(uvs.buffer), 34962);
  append(Buffer.from(Uint32Array.from(indices).buffer), 34963);
  append(makePalette([...palette.keys()],width,height));
  const document = {
    asset: {version:'2.0',generator:'City Walk · Polyfork New York City Kit',copyright:'New York City Kit by Polyfork'},
    scene:0, scenes:[{nodes:[0]}], nodes:[{name:'New York City',mesh:0}],
    meshes:[{name:'City blocks',primitives:[{attributes:{POSITION:0,NORMAL:1,TEXCOORD_0:2},indices:3,material:0}]}],
    materials:[{name:'City palette',doubleSided:true,pbrMetallicRoughness:{baseColorTexture:{index:0},roughnessFactor:0.92,metallicFactor:0}}],
    textures:[{source:0,sampler:0}],samplers:[{magFilter:9728,minFilter:9728,wrapS:33071,wrapT:33071}],
    images:[{name:'Polyfork daylight palette',mimeType:'image/png',bufferView:4}],
    accessors:[
      {bufferView:0,componentType:5126,count:vertices.size,type:'VEC3',min,max},
      {bufferView:1,componentType:5126,count:vertices.size,type:'VEC3'},
      {bufferView:2,componentType:5126,count:vertices.size,type:'VEC2'},
      {bufferView:3,componentType:5125,count:indices.length,type:'SCALAR'}
    ],
    bufferViews:views,buffers:[{byteLength:byteOffset}]
  };
  const json = aligned(Buffer.from(JSON.stringify(document)),32);
  const header = Buffer.alloc(20), binHeader = Buffer.alloc(8);
  header.write('glTF'); header.writeUInt32LE(2,4); header.writeUInt32LE(28+json.length+byteOffset,8);
  header.writeUInt32LE(json.length,12); header.write('JSON',16);
  binHeader.writeUInt32LE(byteOffset); binHeader.write('BIN\0',4);
  return {bytes:Buffer.concat([header,json,binHeader,...chunks]),triangles:indices.length/3,
    vertices:vertices.size,colors:palette.size};
}
