import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createBridge} from '../src/webMain/resources/ait-cmp-bridge/core.mjs';
import {base} from './helpers.mjs';
import {checkCoverage, loadManifest, officialNames} from './coverage.mjs';

const bridge = createBridge(base());
const bridgeMethods = [...bridge.methods.calls, ...bridge.methods.streams];

test('공식 3.12.1 export를 모두 분류한다', async () => {
  const manifest = await loadManifest();
  const names = officialNames(await import('@apps-in-toss/web-framework'));
  assert.deepEqual(checkCoverage(manifest, names, bridgeMethods), []);
  const planned = Object.entries(manifest).filter(([, e]) => e.planned).map(([n, e]) => `${e.planned} ${n}`);
  if (planned.length) console.info(`[coverage] ${planned.length} planned entries remain`);
});

test('coverage 검사가 제거된 항목을 보고한다', async () => {
  const manifest = await loadManifest();
  const names = officialNames(await import('@apps-in-toss/web-framework'));
  const [first] = Object.keys(manifest).filter(n => manifest[n].bridge);
  const copy = {...manifest};
  delete copy[first];
  assert.ok(checkCoverage(copy, names, bridgeMethods).includes(`unclassified: ${first}`));
  assert.ok(checkCoverage({...manifest, [first]: {bridge: 'nope', capability: 'X'}}, names, bridgeMethods).some(p => p.startsWith('missing bridge method')));
});

test('manifest가 모든 bridge 메서드를 참조한다', async () => {
  const manifest = await loadManifest();
  const used = new Set(Object.values(manifest).map(e => e.bridge).filter(Boolean));
  assert.deepEqual(bridgeMethods.filter(m => m !== 'reply' && !used.has(m)), []);
});
