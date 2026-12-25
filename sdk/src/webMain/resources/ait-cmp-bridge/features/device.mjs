const HAPTIC_TYPES = new Set(['tickWeak', 'tap', 'tickMedium', 'softMedium', 'basicWeak', 'basicMedium', 'success', 'error', 'wiggle', 'confetti']);
const DEVICE_VALUES = new Set(['locale', 'os']);
const SCAN_SOURCES = new Set(['camera', 'album']);

function sensorOptions(frequency) {
  if (frequency == null) return undefined;
  if (!Number.isSafeInteger(frequency) || frequency < 1 || frequency > 60) throw new TypeError('frequency must be an integer from 1 to 60');
  return {frequency};
}

const sensor = (requireCapability, capability, subscribe) => ({frequency}) => {
  const options = sensorOptions(frequency);
  return ({emit, fail}) => {
    requireCapability(capability);
    return subscribe()({onEvent: ({x, y, z, timestamp}) => emit({x, y, z, timestamp}), onError: fail, ...(options && {options})});
  };
};

export default ({sdk, available, requireCapability}) => ({
  capabilities: {
    HAPTIC: () => available(sdk.Device?.triggerHaptic),
    // `in`은 getter를 읽지 않고 확인한다. host 밖에서 읽으면 예외가 난다.
    DEVICE_INFO: () => typeof sdk.Device === 'object' && [...DEVICE_VALUES].every(name => name in sdk.Device),
    OPEN_URL: () => available(sdk.Device?.openURL),
    FOLDABLE_DISPLAY: () => available(sdk.Device?.getFoldableDisplayInfo),
    HINGE_STATE: () => available(sdk.Device?.subscribeHingeState),
    CODE_SCANNER: () => available(sdk.Device?.openScanner),
    GYROSCOPE: () => available(sdk.Device?.subscribeGyroscope),
    GRAVITY: () => available(sdk.Device?.subscribeGravity),
  },
  calls: {
    haptic: ({type}) => {
      if (!HAPTIC_TYPES.has(type)) throw new TypeError('Unknown haptic type');
      return () => { requireCapability('HAPTIC'); return sdk.Device.triggerHaptic({type}); };
    },
    deviceValue: ({name}) => {
      if (!DEVICE_VALUES.has(name)) throw new TypeError('Unknown device value');
      return () => { requireCapability('DEVICE_INFO'); return sdk.Device[name]; };
    },
    openURL: ({url}) => {
      if (typeof url !== 'string' || !url.trim()) throw new TypeError('URL is required');
      return () => { requireCapability('OPEN_URL'); return sdk.Device.openURL(url); };
    },
    foldableDisplayInfo: () => () => { requireCapability('FOLDABLE_DISPLAY'); return sdk.Device.getFoldableDisplayInfo(); },
    openScanner: ({source}) => {
      if (!SCAN_SOURCES.has(source)) throw new TypeError('source must be camera or album');
      return () => { requireCapability('CODE_SCANNER'); return sdk.Device.openScanner({source}).then(({value, type}) => ({value, type})); };
    },
  },
  streams: {
    // 공식 구독은 시작할 때 현재 상태를 한 번 보낸다.
    hingeStates: () => ({emit, fail}) => {
      requireCapability('HINGE_STATE');
      return sdk.Device.subscribeHingeState({onEvent: state => emit(state), onError: fail});
    },
    gyroscope: sensor(requireCapability, 'GYROSCOPE', () => sdk.Device.subscribeGyroscope),
    gravity: sensor(requireCapability, 'GRAVITY', () => sdk.Device.subscribeGravity),
  },
});
