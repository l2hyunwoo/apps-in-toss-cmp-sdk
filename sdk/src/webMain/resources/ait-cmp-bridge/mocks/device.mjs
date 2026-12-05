const UNDETECTED = {available: false, angle: null, status: 'unknown'};

export default {
  Device: {
    triggerHaptic: async () => {},
    locale: 'ko-KR',
    os: 'android',
    openURL: async url => { console.info(`[CMP] Mock openURL: ${url}`); },
    getFoldableDisplayInfo: async () => ({isFoldableDisplay: false, hingeState: UNDETECTED}),
    // 힌지를 감지할 수 없는 기기처럼 상태를 한 번만 보낸다.
    subscribeHingeState: ({onEvent}) => { queueMicrotask(() => onEvent(UNDETECTED)); return () => {}; },
  },
};
