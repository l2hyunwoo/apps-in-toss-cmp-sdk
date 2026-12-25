import { pathToFileURL } from 'node:url';

const HOSTS = ['https://repo.maven.apache.org/maven2', 'https://repo1.maven.org/maven2'];
const GROUP = 'io/github/l2hyunwoo';
const MINUTE = 60_000;
const MISSING_DELAY = MINUTE / 3;
const BLOCKED_DELAY = MINUTE / 2;
const MAX_BLOCKED_DELAY = 4 * MINUTE;
// 공용 러너의 IP가 처음부터 막힌 경우에는 기다려도 풀리지 않는다. 일찍 멈추고 새 러너에서 재실행한다.
const BLOCKED_LIMIT = 10 * MINUTE;
const TOTAL_LIMIT = 40 * MINUTE;

export function releaseFiles(version) {
  const file = (artifact, suffix) => `${GROUP}/${artifact}/${version}/${artifact}-${version}${suffix}`;
  const artifacts = { 'apps-in-toss-sdk': 'jar', 'apps-in-toss-sdk-js': 'klib', 'apps-in-toss-sdk-wasmjs': 'klib', 'apps-in-toss-sdk-jvm': 'jar' };
  return [
    ...Object.entries(artifacts).flatMap(([artifact, extension]) => ['pom', 'module', extension].map((name) => file(artifact, `.${name}`))),
    file('apps-in-toss-sdk', '-web-resources.jar'),
  ];
}

const defaults = {
  request: async (url) => (await fetch(url, { method: 'HEAD', signal: AbortSignal.timeout(30_000) })).status,
  sleep: (ms) => new Promise((resolve) => setTimeout(resolve, ms)),
  now: Date.now,
  log: console.error,
};

async function probe(path, { request, log }) {
  for (const host of HOSTS) {
    const status = await request(`${host}/${path}`).catch((error) => error.message);
    if (status === 200) return 'available';
    if (status === 404) return 'missing';
    log(`확인 실패(${status}): ${host}/${path}`);
  }
  return 'blocked';
}

/** 응답이 막히면 간격을 늘리며 다시 묻고, 'available' 또는 'missing'만 돌려준다. */
async function resolveState(path, io) {
  const startedAt = io.now();
  for (let delay = BLOCKED_DELAY; ; delay = Math.min(delay * 2, MAX_BLOCKED_DELAY)) {
    const state = await probe(path, io);
    if (state !== 'blocked') return state;
    if (io.now() - startedAt + delay > BLOCKED_LIMIT) {
      throw new Error('Maven Central이 이 러너의 요청을 계속 거부합니다. 실패한 작업만 다시 실행하세요(Re-run failed jobs).');
    }
    await io.sleep(delay);
  }
}

export async function isPublished(version, io = {}) {
  return (await resolveState(releaseFiles(version)[0], { ...defaults, ...io })) === 'available';
}

export async function waitUntilPublished(version, io = {}) {
  io = { ...defaults, ...io };
  const startedAt = io.now();
  for (const path of releaseFiles(version)) {
    while ((await resolveState(path, io)) === 'missing') {
      if (io.now() - startedAt > TOTAL_LIMIT) throw new Error(`아직 공개되지 않았습니다: ${path}`);
      await io.sleep(MISSING_DELAY);
    }
  }
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const [command, version] = process.argv.slice(2);
  if (!version || !['published', 'wait'].includes(command)) throw new Error('Usage: maven-central.mjs <published|wait> <version>');
  if (command === 'published') console.log(await isPublished(version));
  else await waitUntilPublished(version);
}
