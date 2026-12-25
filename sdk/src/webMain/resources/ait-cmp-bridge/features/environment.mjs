const ENVIRONMENT_VALUES = new Set(['deviceId', 'groupId', 'environment', 'tossAppVersion', 'deploymentId', 'initialURL']);
const VERSION = /^(\d+\.\d+\.\d+|always|never)$/;
// 3.13부터 `Environment` 멤버가 정식 경로다. 기존 최상위 함수와 같은 함수다.
const env = (sdk, name) => sdk.Environment?.[name] ?? sdk[name];

export default ({sdk, available, requireCapability}) => ({
  capabilities: {
    // `in`은 getter를 읽지 않고 확인한다. host 밖에서 읽으면 예외가 난다.
    ENVIRONMENT_INFO: () => typeof sdk.Environment === 'object' && [...ENVIRONMENT_VALUES].every(name => name in sdk.Environment) && typeof env(sdk, 'isMinVersionSupported') === 'function',
    NETWORK_STATUS: () => available(sdk.Environment?.getNetworkStatus),
    SERVER_TIME: () => available(sdk.Environment?.getServerTime),
    APP_UPDATE_DIALOG: () => available(sdk.Environment?.openAppUpdateDialog),
    APPS_IN_TOSS_GLOBALS: () => typeof env(sdk, 'getAppsInTossGlobals') === 'function',
  },
  calls: {
    environmentValue: ({name}) => {
      if (!ENVIRONMENT_VALUES.has(name)) throw new TypeError('Unknown environment value');
      return () => { requireCapability('ENVIRONMENT_INFO'); return sdk.Environment[name]; };
    },
    isMinVersionSupported: ({android, ios}) => {
      if (![android, ios].every(v => typeof v === 'string' && VERSION.test(v))) throw new TypeError('Invalid minimum version');
      return () => { requireCapability('ENVIRONMENT_INFO'); return env(sdk, 'isMinVersionSupported')({android, ios}); };
    },
    appsInTossGlobals: () => () => {
      requireCapability('APPS_IN_TOSS_GLOBALS');
      const {deploymentId, brandDisplayName, brandIcon, brandPrimaryColor} = env(sdk, 'getAppsInTossGlobals')();
      return {deploymentId, brandDisplayName, brandIcon, brandPrimaryColor};
    },
    networkStatus: () => () => { requireCapability('NETWORK_STATUS'); return sdk.Environment.getNetworkStatus(); },
    serverTime: () => () => { requireCapability('SERVER_TIME'); return sdk.Environment.getServerTime(); },
    appUpdateDialog: payload => {
      const options = {};
      for (const [name, type] of [['title', 'string'], ['description', 'string'], ['closeOnDimmerClick', 'boolean']]) {
        if (payload[name] === undefined) continue;
        if (typeof payload[name] !== type) throw new TypeError(`${name} must be a ${type}`);
        options[name] = payload[name];
      }
      return () => { requireCapability('APP_UPDATE_DIALOG'); return sdk.Environment.openAppUpdateDialog(options); };
    },
  },
});
