import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createBridge} from '../src/webMain/resources/ait-cmp-bridge/core.mjs';
import {callBridge} from './helpers.mjs';

test('일반 브라우저에서는 사용할 수 없고 몰래 mock으로 바뀌지 않는다', async () => {
  const b = createBridge({Environment: {get environment() { throw Error('no host'); }}});
  assert.equal(b.host(), 'browser');
  await assert.rejects(callBridge(b, 'login', {}), {code: 'HOST_UNAVAILABLE'});
});

test('중복 feature 항목을 거부한다', async () => {
  const {FEATURES} = await import('../src/webMain/resources/ait-cmp-bridge/features/index.mjs');
  FEATURES.push(() => ({calls: {login: () => () => null}}));
  try {
    assert.throws(() => createBridge({}), /Duplicate bridge entry: login/);
  } finally {
    FEATURES.pop();
  }
});

/**
 * 실제 공식 모듈에서 함수의 `isSupported`만 true로 바꾸고 `getPermission` 같은 나머지 속성은 유지한다. Node에는 토스앱이 없어 공식 `isSupported()`가 false를 돌려주므로
 * export 모양만 비교한다. getter는 읽지 않고 그대로 옮긴다.
 */
function asHost(sdk) {
  const host = fn => typeof fn === 'function' ? Object.assign((...args) => fn(...args), fn, {isSupported: () => true}) : fn;
  const copy = {};
  for (const [key, d] of Object.entries(Object.getOwnPropertyDescriptors(sdk))) {
    const value = d.value;
    if (value && typeof value === 'object') {
      const members = Object.getOwnPropertyDescriptors(value);
      for (const m of Object.values(members)) if ('value' in m) m.value = host(m.value);
      copy[key] = Object.defineProperties({}, members);
    } else copy[key] = host(value);
  }
  copy.Environment = Object.defineProperty(copy.Environment ?? {}, 'environment', {value: 'sandbox'});
  return copy;
}

test('지원 범위 양 끝(3.0.1과 고정 버전)에서 capability와 메서드가 공식 export와 맞다', async () => {
  const {FIXTURES} = await import('./fixtures/index.mjs');
  // fixture는 3.0.1에 공식 API가 없는 capability를 `absentInMin`에 나열한다.
  const absent = new Set(FIXTURES.flatMap(f => f.absentInMin ?? []));
  const calls = Object.assign({}, ...FIXTURES.map(f => f.calls ?? {}));
  for (const [name, missing] of [['toss-sdk-min', absent], ['@apps-in-toss/web-framework', new Set()]]) {
    const b = createBridge(asHost(await import(name)));
    for (const capability of b.methods.capabilities) assert.equal(b.supports(capability), !missing.has(capability), `${name} ${capability}`);
    for (const [method, f] of Object.entries(calls)) {
      if (missing.has(f.capability)) await assert.rejects(callBridge(b, method, f.payload), {code: 'UNSUPPORTED'}, `${name} ${method}`);
    }
  }
  assert.ok([...absent].every(c => createBridge({}).methods.capabilities.includes(c)), 'absentInMin에 없는 capability가 있다');
});

for (const name of ['toss-sdk-min', '@apps-in-toss/web-framework']) {
  test(`공식 SDK 공개 API 형태: ${name}`, async () => {
    const sdk = await import(name);
    for (const [namespace, method] of [['TossAuth','login'],['User','getAnonymousKey'],['Share','sendMessage'],['Screen','close'],['SafeArea','get'],['SafeArea','subscribe'],['graniteEvent','addEventListener'],['Storage','getItem'],['Storage','setItem'],['Storage','removeItem'],['Game','getUserProfile'],['Game','setLeaderboardScore'],['Game','openLeaderboard'],['Device','triggerHaptic']]) {
      assert.equal(typeof sdk[namespace]?.[method], 'function', `${namespace}.${method}`);
    }
    for (const method of ['getUserProfile','setLeaderboardScore','openLeaderboard']) assert.equal(typeof sdk.Game[method].isSupported, 'function', method);
    assert.equal(typeof sdk.User.getAnonymousKey.isSupported, 'function');
  });
}

test('번들된 SDK 리소스는 host를 초기화하고 production에 mock을 넣지 않는다', async () => {
  const {build} = await import('esbuild');
  const {runInNewContext} = await import('node:vm');
  for (const entry of ['mock', 'index']) {
    const bundled = await build({entryPoints: [`sdk/src/webMain/resources/ait-cmp-bridge/${entry}.mjs`], bundle: true, write: false, format: 'iife', platform: 'browser', metafile: true, define: {'process.env.NODE_ENV': '"production"'}});
    const context = {console: {info() {}}, setTimeout, clearTimeout, URL, TextEncoder, TextDecoder};
    runInNewContext(bundled.outputFiles[0].text, context);
    assert.equal(context.aitCmpBridge.host(), entry === 'mock' ? 'mock' : 'browser');
    if (entry === 'index') assert.ok(Object.keys(bundled.metafile.inputs).every(p => !/\/mocks?[/.]/.test(p)));
    else {
      let result;
      context.aitCmpBridge.call('login', '{}', s => { result = JSON.parse(s); }, () => assert.fail());
      await new Promise(setImmediate);
      assert.equal(result.authorizationCode, 'mock-not-for-server');
    }
  }
});

test('최소 SDK에서 액세서리 버튼 API는 UNSUPPORTED로 실패한다', async () => {
  const min = await import('toss-sdk-min');
  const b = createBridge({...min, Environment: {environment: 'sandbox'}});
  await assert.rejects(callBridge(b, 'navigationBarAccessoryAdd', {accessibilityLabel: '찜하기', icon: {name: 'icon-heart-mono'}}), {code: 'UNSUPPORTED'});
  await assert.rejects(callBridge(b, 'navigationBarAccessoryRemove', {}), {code: 'UNSUPPORTED'});
  let error;
  b.stream('navigationBarAccessoryClicks', '{}', () => assert.fail(), e => { error = JSON.parse(e); });
  assert.equal(error.code, 'UNSUPPORTED');
});

test('최소 SDK에서 폴더블·힌지·업데이트 다이얼로그 API는 UNSUPPORTED로 실패한다', async () => {
  const min = await import('toss-sdk-min');
  const current = await import('@apps-in-toss/web-framework');
  // 아래 stub은 Environment를 통째로 바꾸므로 3.0.1에 함수가 없다는 사실은 따로 확인한다. `in`은 getter를 읽지 않는다.
  assert.equal('openAppUpdateDialog' in min.Environment, false);
  assert.equal('openAppUpdateDialog' in current.Environment, true);
  const b = createBridge({...min, Environment: {environment: 'sandbox'}});
  await assert.rejects(callBridge(b, 'foldableDisplayInfo', {}), {code: 'UNSUPPORTED'});
  await assert.rejects(callBridge(b, 'appUpdateDialog', {}), {code: 'UNSUPPORTED'});
  let error;
  b.stream('hingeStates', '{}', () => assert.fail(), e => { error = JSON.parse(e); });
  assert.equal(error.code, 'UNSUPPORTED');
});

test('공식 isSupported가 false이면 폴더블·힌지·업데이트 다이얼로그 API는 UNSUPPORTED다', async () => {
  const off = fn => Object.assign(fn, {isSupported: () => false});
  const b = createBridge({
    Environment: {environment: 'sandbox', openAppUpdateDialog: off(async () => 'close')},
    Device: {getFoldableDisplayInfo: off(async () => ({})), subscribeHingeState: off(() => () => {})},
  });
  for (const capability of ['FOLDABLE_DISPLAY', 'HINGE_STATE', 'APP_UPDATE_DIALOG']) assert.equal(b.supports(capability), false, capability);
  await assert.rejects(callBridge(b, 'foldableDisplayInfo', {}), {code: 'UNSUPPORTED'});
  await assert.rejects(callBridge(b, 'appUpdateDialog', {}), {code: 'UNSUPPORTED'});
  let error;
  b.stream('hingeStates', '{}', () => assert.fail(), e => { error = JSON.parse(e); });
  assert.equal(error.code, 'UNSUPPORTED');
});
