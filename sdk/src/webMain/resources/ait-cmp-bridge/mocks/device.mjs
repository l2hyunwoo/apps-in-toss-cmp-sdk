const UNDETECTED = {available: false, angle: null, status: 'unknown'};

// 책상에 놓인 기기처럼 정지 값을 주기마다 보낸다. 기본 주기는 공식 기본값 10Hz다.
const still = (x, y, z) => ({onEvent, options}) => {
  const timer = setInterval(() => onEvent({x, y, z, timestamp: Date.now()}), 1000 / (options?.frequency ?? 10));
  return () => clearInterval(timer);
};

export default {
  Device: {
    triggerHaptic: async () => {},
    locale: 'ko-KR',
    os: 'android',
    openURL: async url => { console.info(`[CMP] Mock openURL: ${url}`); },
    getFoldableDisplayInfo: async () => ({isFoldableDisplay: false, hingeState: UNDETECTED}),
    // 힌지를 감지할 수 없는 기기처럼 상태를 한 번만 보낸다.
    subscribeHingeState: ({onEvent}) => { queueMicrotask(() => onEvent(UNDETECTED)); return () => {}; },
    openScanner: async ({source}) => { console.info(`[CMP] Mock scanner (${source}) returned a sample QR code.`); return {value: 'https://toss.im', type: 'QR_CODE'}; },
    subscribeGyroscope: still(0, 0, 0),
    subscribeGravity: still(0, 0, 9.81),
  },
};
