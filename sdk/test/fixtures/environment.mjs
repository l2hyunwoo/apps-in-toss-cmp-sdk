const GLOBALS = {deploymentId: 'local', brandDisplayName: '가위바위보', brandIcon: 'https://static.toss.im/icon.png', brandPrimaryColor: '#3182F6'};

// Environment stub은 `environment`를 유지해야 하므로 이 fixture가 표준 검사를 직접 실행한다.
const environment = (settle, extra = {}) => ({
  Environment: {
    environment: 'sandbox', deviceId: 'device', groupId: 'group', tossAppVersion: '5.270.0', deploymentId: 'local', initialURL: 'intoss://app',
    getNetworkStatus: async () => settle('WIFI'),
    getServerTime: Object.assign(async () => settle(1767225600000), {isSupported: () => true}),
    openAppUpdateDialog: async options => settle({options, result: 'update'}),
    getAppsInTossGlobals: () => settle({...GLOBALS, extra: 'dropped'}),
    ...extra,
  },
  isMinVersionSupported: () => settle(true),
});

const check = (method, payload, capability, expect, sdk = environment) => async ({createBridge, base, callBridge, tick, assert}) => {
  const missing = createBridge(base());
  assert.equal(missing.supports(capability), false);
  await assert.rejects(callBridge(missing, method, payload), {code: 'UNSUPPORTED'});

  const ok = createBridge(sdk(v => v));
  assert.equal(ok.supports(capability), true);
  assert.deepEqual(await callBridge(ok, method, payload), expect);

  let release;
  const late = createBridge(sdk(v => new Promise(resolve => { release = () => resolve(v); })));
  late.call(method, JSON.stringify(payload), () => assert.fail('late success'), () => assert.fail('late failure'))();
  release?.();
  await tick();

  const browser = createBridge(sdk(v => v, {environment: 'web'}));
  assert.equal(browser.supports(capability), false);
  await assert.rejects(callBridge(browser, method, payload), {code: 'HOST_UNAVAILABLE'});
};

const deviceIdLater = (settle, extra) => environment(settle, {get deviceId() { return settle('device'); }, ...extra});

export default {
  calls: {
    environmentValue: {payload: {name: 'deviceId'}, invalid: [{}, {name: 'getServerTime'}], run: check('environmentValue', {name: 'deviceId'}, 'ENVIRONMENT_INFO', 'device', deviceIdLater)},
    isMinVersionSupported: {payload: {android: '5.0.0', ios: 'always'}, invalid: [{}, {android: '5.0', ios: 'never'}, {android: ['5.0.0'], ios: 'never'}], run: check('isMinVersionSupported', {android: '5.0.0', ios: 'always'}, 'ENVIRONMENT_INFO', true)},
    // 3.13 `Environment` 경로를 쓰고, 공식 값에 없는 필드는 넘기지 않는다.
    appsInTossGlobals: {payload: {}, run: check('appsInTossGlobals', {}, 'APPS_IN_TOSS_GLOBALS', GLOBALS)},
    networkStatus: {payload: {}, run: check('networkStatus', {}, 'NETWORK_STATUS', 'WIFI')},
    serverTime: {payload: {}, run: check('serverTime', {}, 'SERVER_TIME', 1767225600000)},
    // fake는 받은 옵션을 결과와 함께 돌려준다. 생략한 필드는 공식 옵션에 들어가지 않는다.
    appUpdateDialog: {
      payload: {title: '업데이트', closeOnDimmerClick: false},
      invalid: [{title: 1}, {description: ['x']}, {closeOnDimmerClick: 'no'}],
      run: check('appUpdateDialog', {title: '업데이트', closeOnDimmerClick: false}, 'APP_UPDATE_DIALOG', {options: {title: '업데이트', closeOnDimmerClick: false}, result: 'update'}),
    },
  },
  streams: {},
  absentInMin: ['APP_UPDATE_DIALOG'],
};
