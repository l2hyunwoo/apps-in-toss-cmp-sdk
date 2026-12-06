import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {createBridge} from '../src/webMain/resources/ait-cmp-bridge/core.mjs';
import {base, callBridge} from './helpers.mjs';

const failing = error => createBridge({...base(), Transfer: {request: async () => { throw error; }, getResult: async () => { throw error; }}});

test('공식 송금 오류 코드만 reason으로 전달하고 메시지는 버린다', async () => {
  for (const method of ['transferRequest', 'transferResult']) {
    const payload = method === 'transferRequest' ? {} : {transferId: 't'};
    const rejected = await callBridge(failing(Object.assign(new Error('계좌 1234 거절'), {code: 'ISSUE_REJECTED'})), method, payload).catch(e => e);
    assert.deepEqual(rejected, {code: 'SDK_FAILURE', reason: 'ISSUE_REJECTED'});
  }
});

test('허용 목록 밖의 오류와 공식 오류 객체의 reason 속성은 전달하지 않는다', async () => {
  for (const error of [Object.assign(new Error('x'), {code: 'NEW_CODE'}), {code: 'NEW_CODE', reason: '1234'}, new Error('계좌 1234')]) {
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
