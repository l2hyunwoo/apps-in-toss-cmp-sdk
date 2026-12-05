import {test} from 'node:test';
import assert from 'node:assert/strict';
import {diff, referencePaths, report} from '../watch-official-sdk.mjs';

test('레퍼런스 색인에서 Client SDK 문서 경로만 뽑는다', () => {
  const text = [
    '- [Client SDK](https://developers-apps-in-toss.toss.im/documentation/sdk.md)',
    '- [Ads](https://developers-apps-in-toss.toss.im/documentation/sdk/domains-api/ads.md)',
    '- [Ads](https://developers-apps-in-toss.toss.im/documentation/sdk/domains-api/ads.md)',
    '- [Guide](https://developers-apps-in-toss.toss.im/documentation/guide/start.md)',
  ].join('\n');
  assert.deepEqual(referencePaths(text), ['/documentation/sdk', '/documentation/sdk/domains-api/ads']);
});

test('차이가 없으면 본문이 비어 있다', () => {
  assert.equal(report('3.12.1', diff(['A'], ['A']), diff(['/x'], ['/x'])), '');
});

test('새 export와 사라진 색인 문서를 본문에 쓴다', () => {
  const body = report('3.13.0', diff(['Device.a'], ['Device.a', 'Transfer.request']), diff(['/documentation/sdk/old'], []));
  assert.match(body, /@apps-in-toss\/web-framework@3\.13\.0/);
  assert.match(body, /### 매니페스트에 없는 export\n\n- `Transfer\.request`/);
  assert.match(body, /### 레퍼런스 색인에서 사라진 문서\n\n- `\/documentation\/sdk\/old`/);
  assert.doesNotMatch(body, /사라진 export|추가된 문서/);
});
