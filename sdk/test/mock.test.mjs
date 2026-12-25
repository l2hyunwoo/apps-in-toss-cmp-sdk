import {test} from 'node:test';
import assert from 'node:assert/strict';
import {FIXTURES} from './fixtures/index.mjs';
import {tick} from './helpers.mjs';

test('mock bridge는 모든 메서드에 결과나 UNSUPPORTED로 답한다', async () => {
  const info = console.info; console.info = () => {};
  try {
    const {bridge} = await import('../src/webMain/resources/ait-cmp-bridge/mock.mjs');
    assert.equal(bridge.host(), 'mock');
    for (const part of FIXTURES) {
      for (const [method, f] of Object.entries(part.calls)) {
        if (method === 'reply') continue;
        const outcome = await new Promise(resolve => bridge.call(method, JSON.stringify(f.payload), () => resolve('ok'), e => resolve(JSON.parse(e).code)));
        assert.ok(['ok', 'UNSUPPORTED'].includes(outcome), `${method}: ${outcome}`);
      }
      for (const [method, f] of Object.entries(part.streams)) {
        let failure;
        const stop = bridge.stream(method, JSON.stringify(f.payload ?? {}), () => {}, e => { failure = JSON.parse(e).code; });
        await tick();
        stop();
        assert.ok(failure === undefined || failure === 'UNSUPPORTED', `${method}: ${failure}`);
      }
    }
  } finally {
    console.info = info;
  }
});

test('mock bridge는 액세서리 버튼 API를 지원한다', async () => {
  const info = console.info; console.info = () => {};
  try {
    const {bridge} = await import('../src/webMain/resources/ait-cmp-bridge/mock.mjs');
    assert.equal(bridge.supports('NAVIGATION_BAR_ACCESSORY_BUTTON'), true);
    for (const [method, payload] of [['navigationBarAccessoryAdd', {accessibilityLabel: '찜하기', icon: {name: 'icon-heart-mono'}}], ['navigationBarAccessoryRemove', {}]]) {
      const outcome = await new Promise(resolve => bridge.call(method, JSON.stringify(payload), () => resolve('ok'), e => resolve(JSON.parse(e).code)));
      assert.equal(outcome, 'ok', method);
    }
    const stop = bridge.stream('navigationBarAccessoryClicks', '{}', () => assert.fail(), () => assert.fail());
    await tick();
    stop();
  } finally {
    console.info = info;
  }
});

test('mock bridge는 폴더블·힌지·업데이트 다이얼로그를 감지 불가 기기처럼 지원한다', async () => {
  const info = console.info; console.info = () => {};
  try {
    const {bridge} = await import('../src/webMain/resources/ait-cmp-bridge/mock.mjs');
    for (const capability of ['FOLDABLE_DISPLAY', 'HINGE_STATE', 'APP_UPDATE_DIALOG']) assert.equal(bridge.supports(capability), true, capability);
    const call = (method, payload) => new Promise((resolve, reject) => bridge.call(method, JSON.stringify(payload), s => resolve(JSON.parse(s)), e => reject(JSON.parse(e))));
    const undetected = {available: false, angle: null, status: 'unknown'};
    assert.deepEqual(await call('foldableDisplayInfo', {}), {isFoldableDisplay: false, hingeState: undetected});
    assert.equal(await call('appUpdateDialog', {}), 'close');
    const events = [];
    const stop = bridge.stream('hingeStates', '{}', e => events.push(JSON.parse(e)), () => assert.fail());
    await tick();
    stop();
    assert.deepEqual(events, [undetected]);
  } finally {
    console.info = info;
  }
});

test('mock bridge는 3.13 스캐너·센서·화면 밝기·전역 값을 지원한다', async () => {
  const info = console.info; console.info = () => {};
  try {
    const {bridge} = await import('../src/webMain/resources/ait-cmp-bridge/mock.mjs');
    for (const capability of ['CODE_SCANNER', 'GYROSCOPE', 'GRAVITY', 'SCREEN_BRIGHTNESS', 'APPS_IN_TOSS_GLOBALS']) assert.equal(bridge.supports(capability), true, capability);
    const call = (method, payload) => new Promise((resolve, reject) => bridge.call(method, JSON.stringify(payload), s => resolve(JSON.parse(s)), e => reject(JSON.parse(e))));
    assert.deepEqual(await call('openScanner', {source: 'camera'}), {value: 'https://toss.im', type: 'QR_CODE'});
    await call('screenSetBrightness', {brightness: 0.8});
    assert.equal(await call('screenGetBrightness', {}), 0.8);
    assert.equal((await call('appsInTossGlobals', {})).deploymentId, 'local');
    const events = [];
    const stop = bridge.stream('gravity', '{"frequency":60}', e => events.push(JSON.parse(e)), () => assert.fail());
    await new Promise(resolve => setTimeout(resolve, 40));
    stop();
    const count = events.length;
    assert.ok(count > 0);
    assert.equal(events[0].z, 9.81);
    await new Promise(resolve => setTimeout(resolve, 40));
    assert.equal(events.length, count, '해제 후에는 보내지 않는다');
  } finally {
    console.info = info;
  }
});
