import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {createBridge} from '../src/webMain/resources/ait-cmp-bridge/core.mjs';
import {base, callBridge} from './helpers.mjs';

const failing = error => createBridge({...base(), Transfer: {request: async () => { throw error; }, getResult: async () => { throw error; }}});

const failure = (b, method, payload) => new Promise(resolve => b.call(method, JSON.stringify(payload), () => assert.fail(), resolve));

test('공식 송금 오류 코드만 reason으로 전달하고 메시지는 버린다', async () => {
  const codes = ['TRANSFER_NOT_FOUND', 'SERVICE_UNAVAILABLE', 'FEATURE_NOT_APPROVED', 'INVALID_PARAMS', 'ISSUE_REJECTED', 'UNKNOWN_ERROR'];
  for (const [method, payload] of [['transferRequest', {}], ['transferResult', {transferId: 't'}]]) {
    for (const code of codes) {
      const raw = await failure(failing(Object.assign(new Error('private'), {code})), method, payload);
      assert.deepEqual(JSON.parse(raw), {code: 'SDK_FAILURE', reason: code});
      assert.ok(!raw.includes('private'));
    }
  }
});

test('공식 isSupported()가 false면 TRANSFER가 false이고 호출은 UNSUPPORTED다', async () => {
  const off = fn => Object.assign(fn, {isSupported: () => false});
  const b = createBridge({...base(), Transfer: {request: off(async () => ({})), getResult: off(async () => ({}))}});
  assert.equal(b.supports('TRANSFER'), false);
  await assert.rejects(callBridge(b, 'transferRequest', {}), {code: 'UNSUPPORTED'});
  await assert.rejects(callBridge(b, 'transferResult', {transferId: 't'}), {code: 'UNSUPPORTED'});
});

test('허용 목록 밖의 오류와 공식 오류 객체의 reason 속성은 전달하지 않는다', async () => {
  for (const error of [Object.assign(new Error('x'), {code: 'BOOM'}), {code: 'NEW_CODE', reason: '1234'}, new Error('계좌 1234')]) {
    assert.deepEqual(await callBridge(failing(error), 'transferRequest', {}).catch(e => e), {code: 'SDK_FAILURE'});
  }
});

test('Kotlin 은행 코드가 공식 Transfer.bankCodes와 같다', async () => {
  const {Transfer} = await import('@apps-in-toss/web-framework');
  const source = readFileSync(new URL('../src/commonMain/kotlin/io/github/l2hyunwoo/ait/TransferApi.kt', import.meta.url), 'utf8');
  const body = source.slice(source.indexOf('object TransferBankCodes'));
  const kotlin = Object.fromEntries([...body.matchAll(/const val (\w+): Int = (\d+)/g)].map(([, name, code]) => [name, Number(code)]));
  assert.deepEqual(kotlin, {...Transfer.bankCodes});
});
