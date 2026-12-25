import assert from 'node:assert/strict';

const reading = {x: 0.1, y: -0.2, z: 9.8, timestamp: 1767225600000};

/** 센서 구독 공통 검사: frequency 검증, 옵션 전달, 해제, 오류 정리. */
const sensorRun = (method, capability, name) => async ({createBridge, base}) => {
  for (const bad of [{frequency: 0}, {frequency: 61}, {frequency: 1.5}, {frequency: '10'}]) {
    assert.throws(() => createBridge(base()).stream(method, JSON.stringify(bad), () => {}, () => {}), TypeError);
  }
  let error;
  createBridge(base()).stream(method, '{}', () => assert.fail(), e => { error = JSON.parse(e); });
  assert.equal(error.code, 'UNSUPPORTED');

  let listener; let removed = 0;
  const sdk = {...base(), Device: {[name]: params => { listener = params; return () => removed++; }}};
  const b = createBridge(sdk);
  assert.equal(b.supports(capability), true);
  const events = [];
  const stop = b.stream(method, '{"frequency":30}', e => events.push(JSON.parse(e)), () => assert.fail());
  assert.deepEqual(listener.options, {frequency: 30});
  listener.onEvent({...reading, accuracy: 'extra'});
  stop(); stop();
  listener.onEvent(reading);
  assert.deepEqual(events, [reading]);
  assert.equal(removed, 1);

  createBridge(sdk).stream(method, '{}', () => {}, e => { error = JSON.parse(e); });
  assert.equal('options' in listener, false, '생략하면 공식 기본값을 쓴다');
  listener.onError(Error('private'));
  assert.deepEqual(error, {code: 'SDK_FAILURE'});
  assert.equal(removed, 2);
};

const hinge = {available: true, angle: 1.57, status: 'partiallyOpen'};

export default {
  calls: {
    haptic: {payload: {type: 'confetti'}, invalid: [{type: 'boom'}], capability: 'HAPTIC', sdk: settle => ({Device: {triggerHaptic: async () => settle(undefined)}}), expect: null},
    deviceValue: {payload: {name: 'locale'}, invalid: [{}, {name: 'getPhotos'}], capability: 'DEVICE_INFO', sdk: settle => ({Device: {get locale() { return settle('ko-KR'); }, get os() { throw Error('unread'); }}}), expect: 'ko-KR'},
    openURL: {payload: {url: 'https://toss.im'}, invalid: [{}, {url: ' '}, {url: 1}], capability: 'OPEN_URL', sdk: settle => ({Device: {openURL: async () => settle(undefined)}}), expect: null},
    foldableDisplayInfo: {payload: {}, capability: 'FOLDABLE_DISPLAY', sdk: settle => ({Device: {getFoldableDisplayInfo: async () => settle({isFoldableDisplay: true, hingeState: hinge})}}), expect: {isFoldableDisplay: true, hingeState: hinge}},
    openScanner: {payload: {source: 'album'}, invalid: [{}, {source: 'gallery'}], capability: 'CODE_SCANNER', sdk: settle => ({Device: {openScanner: async ({source}) => settle({value: source, type: 'QR_CODE', raw: 'dropped'})}}), expect: {value: 'album', type: 'QR_CODE'}},
  },
  streams: {
    gyroscope: {payload: {}, run: sensorRun('gyroscope', 'GYROSCOPE', 'subscribeGyroscope')},
    gravity: {payload: {}, run: sensorRun('gravity', 'GRAVITY', 'subscribeGravity')},
    hingeStates: {
      payload: {},
      run: async ({createBridge, base}) => {
        let error;
        createBridge(base()).stream('hingeStates', '{}', () => assert.fail(), e => { error = JSON.parse(e); });
        assert.equal(error.code, 'UNSUPPORTED');

        let listener; let removed = 0;
        const sdk = {...base(), Device: {subscribeHingeState: params => { listener = params; return () => removed++; }}};
        const events = [];
        const stop = createBridge(sdk).stream('hingeStates', '{}', e => events.push(JSON.parse(e)), () => assert.fail());
        listener.onEvent(hinge);
        listener.onEvent({available: false, angle: null, status: 'unknown'});
        assert.deepEqual(events, [hinge, {available: false, angle: null, status: 'unknown'}]);
        stop(); stop();
        listener.onEvent(hinge);
        assert.equal(events.length, 2);
        assert.equal(removed, 1);

        createBridge(sdk).stream('hingeStates', '{}', () => {}, e => { error = JSON.parse(e); });
        listener.onError(Error('private'));
        assert.deepEqual(error, {code: 'SDK_FAILURE'});
        listener.onEvent(hinge);
        assert.equal(removed, 2);
      },
    },
  },
  absentInMin: ['FOLDABLE_DISPLAY', 'HINGE_STATE', 'CODE_SCANNER', 'GYROSCOPE', 'GRAVITY'],
};
