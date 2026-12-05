import assert from 'node:assert/strict';

const hinge = {available: true, angle: 1.57, status: 'partiallyOpen'};

export default {
  calls: {
    haptic: {payload: {type: 'confetti'}, invalid: [{type: 'boom'}], capability: 'HAPTIC', sdk: settle => ({Device: {triggerHaptic: async () => settle(undefined)}}), expect: null},
    deviceValue: {payload: {name: 'locale'}, invalid: [{}, {name: 'getPhotos'}], capability: 'DEVICE_INFO', sdk: settle => ({Device: {get locale() { return settle('ko-KR'); }, get os() { throw Error('unread'); }}}), expect: 'ko-KR'},
    openURL: {payload: {url: 'https://toss.im'}, invalid: [{}, {url: ' '}, {url: 1}], capability: 'OPEN_URL', sdk: settle => ({Device: {openURL: async () => settle(undefined)}}), expect: null},
    foldableDisplayInfo: {payload: {}, capability: 'FOLDABLE_DISPLAY', sdk: settle => ({Device: {getFoldableDisplayInfo: async () => settle({isFoldableDisplay: true, hingeState: hinge})}}), expect: {isFoldableDisplay: true, hingeState: hinge}},
  },
  streams: {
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
  absentInMin: ['FOLDABLE_DISPLAY', 'HINGE_STATE'],
};
