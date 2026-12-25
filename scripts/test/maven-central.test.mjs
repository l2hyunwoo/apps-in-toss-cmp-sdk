import assert from 'node:assert/strict';
import { test } from 'node:test';
import { isPublished, releaseFiles, waitUntilPublished } from '../maven-central.mjs';

function fakeIo(respond) {
  let time = 0;
  const calls = [];
  return {
    calls,
    elapsed: () => time,
    request: async (url) => {
      calls.push(url);
      return respond(url, time);
    },
    sleep: async (ms) => {
      time += ms;
    },
    now: () => time,
    log: () => {},
  };
}

test('배포 파일 13개를 확인한다', async () => {
  const io = fakeIo(() => 200);
  await waitUntilPublished('1.0.0', io);
  assert.equal(new Set(io.calls).size, 13);
  assert.equal(releaseFiles('1.0.0').length, 13);
});

test('404이면 공개될 때까지 기다린다', async () => {
  const io = fakeIo((_, time) => (time < 9 * 60_000 ? 404 : 200));
  await waitUntilPublished('1.0.0', io);
  assert.equal(io.elapsed(), 9 * 60_000);
});

test('한 주소가 막히면 다른 주소로 확인한다', async () => {
  const io = fakeIo((url) => (url.includes('apache') ? 429 : 200));
  assert.equal(await isPublished('1.0.0', io), true);
  assert.equal(io.elapsed(), 0);
});

test('일시적으로 막히거나 연결이 끊기면 다시 확인한다', async () => {
  const io = fakeIo((_, time) => {
    if (time === 0) throw new Error('fetch failed');
    return time < 60_000 ? 429 : 404;
  });
  assert.equal(await isPublished('1.0.0', io), false);
});

test('계속 막히면 미공개로 보지 않고 재실행을 안내하며 멈춘다', async () => {
  const io = fakeIo(() => 429);
  await assert.rejects(isPublished('1.0.0', io), /Re-run failed jobs/);
  await assert.rejects(waitUntilPublished('1.0.0', io), /Re-run failed jobs/);
  assert.ok(io.elapsed() <= 20 * 60_000);
});

test('제한 시간이 지나도 404이면 실패한다', async () => {
  const io = fakeIo(() => 404);
  await assert.rejects(waitUntilPublished('1.0.0', io), /아직 공개되지 않았습니다/);
});
