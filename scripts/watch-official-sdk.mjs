// 설치된 공식 SDK의 export와 공식 레퍼런스 색인을 저장본과 비교하고, 차이가 있으면 이슈 본문을 출력한다.
// `--update-index`는 현재 색인으로 저장본을 갱신한다.
import {readFile, writeFile} from 'node:fs/promises';
import {fileURLToPath} from 'node:url';
import {loadManifest, officialNames} from '../sdk/test/coverage.mjs';

const INDEX_URL = 'https://developers-apps-in-toss.toss.im/llms.txt';
const indexFile = new URL('../sdk/test/reference-index.txt', import.meta.url);

/** llms.txt에서 Client SDK 레퍼런스 경로만 중복 없이 정렬해 뽑는다. */
export function referencePaths(text) {
  return [...new Set([...text.matchAll(/\/documentation\/sdk(?:\/[^\s)]*)?\.md/g)].map(m => m[0].slice(0, -3)))].sort();
}

export function diff(before, after) {
  const was = new Set(before);
  const now = new Set(after);
  return {added: after.filter(x => !was.has(x)), removed: before.filter(x => !now.has(x))};
}

/** 차이가 없으면 빈 문자열이다. 본문에는 export 이름, 레퍼런스 경로, 버전만 쓴다. */
export function report(version, exports, index) {
  const sections = [
    ['매니페스트에 없는 export', exports.added],
    ['공식 SDK에서 사라진 export', exports.removed],
    ['레퍼런스 색인에 추가된 문서', index.added],
    ['레퍼런스 색인에서 사라진 문서', index.removed],
  ].filter(([, items]) => items.length);
  if (!sections.length) return '';
  return [
    `\`@apps-in-toss/web-framework@${version}\`과 공식 레퍼런스 색인을 저장된 목록과 비교했습니다.`,
    ...sections.map(([title, items]) => `\n### ${title}\n\n${items.map(x => `- \`${x}\``).join('\n')}`),
    '\n커버리지 매니페스트(`sdk/test/coverage`)에 분류하고, 색인 저장본은 `node scripts/watch-official-sdk.mjs --update-index`로 갱신합니다.',
  ].join('\n');
}

async function main() {
  const response = await fetch(INDEX_URL);
  if (!response.ok) throw new Error(`${INDEX_URL}: HTTP ${response.status}`);
  const current = referencePaths(await response.text());
  // 색인 형식이 바뀌어 아무것도 못 찾으면 모든 문서가 사라졌다고 보고하지 않고 실패한다.
  if (!current.length) throw new Error('No /documentation/sdk entries in the reference index');
  if (process.argv.includes('--update-index')) {
    await writeFile(indexFile, `${current.join('\n')}\n`);
    return;
  }
  const stored = (await readFile(indexFile, 'utf8')).split('\n').filter(Boolean);
  const {version} = JSON.parse(await readFile(new URL('../node_modules/@apps-in-toss/web-framework/package.json', import.meta.url), 'utf8'));
  const names = officialNames(await import('@apps-in-toss/web-framework'));
  const body = report(version, diff(Object.keys(await loadManifest()), names), diff(stored, current));
  if (body) process.stdout.write(`${body}\n`);
}

if (process.argv[1] === fileURLToPath(import.meta.url)) await main();
