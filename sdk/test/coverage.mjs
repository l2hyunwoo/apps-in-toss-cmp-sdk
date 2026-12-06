import {readdir, readFile} from 'node:fs/promises';

/** 공식 export와 커버리지 매니페스트를 비교한다. 테스트와 공식 SDK 감시 스크립트가 함께 쓴다. */
const dir = new URL('./coverage/', import.meta.url);
const TOP_LEVEL = new Set(['host', 'supports', 'call', 'stream']);

/** getter를 호출하지 않고 공식 export를 나열한다(getter는 `window`를 읽는다). */
export function officialNames(sdk) {
  const names = [];
  for (const [key, descriptor] of Object.entries(Object.getOwnPropertyDescriptors(sdk))) {
    const value = descriptor.value;
    const members = value && typeof value === 'object'
      ? Object.entries(Object.getOwnPropertyDescriptors(value)).filter(([, d]) => d.get || typeof d.value === 'function')
      : [];
    if (members.length) names.push(...members.map(([member]) => `${key}.${member}`));
    else names.push(key);
  }
  return names;
}

export function checkCoverage(manifest, names, bridgeMethods) {
  const problems = [];
  for (const name of names) if (!manifest[name]) problems.push(`unclassified: ${name}`);
  for (const [name, entry] of Object.entries(manifest)) {
    if (!names.includes(name)) problems.push(`not exported: ${name}`);
    const kinds = ['bridge', 'replaced', 'excluded', 'planned'].filter(k => k in entry);
    if (kinds.length !== 1) problems.push(`needs exactly one classification: ${name}`);
    if (entry.bridge && !bridgeMethods.includes(entry.bridge) && !TOP_LEVEL.has(entry.bridge)) problems.push(`missing bridge method ${entry.bridge}: ${name}`);
    if (entry.bridge && !entry.capability) problems.push(`missing capability: ${name}`);
    if (entry.replaced && !manifest[entry.replaced]) problems.push(`replacement not classified: ${name} -> ${entry.replaced}`);
  }
  return problems;
}

export async function loadManifest() {
  const manifest = {};
  for (const file of (await readdir(dir)).filter(f => f.endsWith('.json')).sort()) {
    for (const [name, entry] of Object.entries(JSON.parse(await readFile(new URL(file, dir), 'utf8')))) {
      if (manifest[name]) throw new Error(`${name} classified twice (${file})`);
      manifest[name] = entry;
    }
  }
  return manifest;
}
