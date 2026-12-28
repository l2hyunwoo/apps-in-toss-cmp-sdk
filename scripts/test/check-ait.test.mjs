import test from 'node:test';
import assert from 'node:assert/strict';
import { mkdtemp, rm, writeFile } from 'node:fs/promises';
import { createRequire } from 'node:module';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { checkAit, findDynamicCode } from '../check-ait.mjs';

const kinds = source => {
  const { blocked, review } = findDynamicCode(source);
  return { blocked: blocked.map(item => item.kind), review: review.map(item => item.kind) };
};

test('문자열을 코드로 실행하는 자리를 막는다', () => {
  for (const source of [
    'ASM_CONSTS[start]=eval(func)', '(0,eval)(code)', 'const run = eval; run(code)', 'globalThis.eval(code)', 'window["eval"](code)',
    'const { a = eval } = b', 'const o = { eval }',
    'try{return this||new Function("return this")()}catch(e){}'.replace(/^/, 'function g(){') + '}', 'Function("return 1")()', 'new window.Function("a", body)',
    'Function.apply(null, args)', 'x.constructor.constructor("return this")()',
    'setTimeout("run()", 1)', 'window.setInterval(`run(${id})`, 1)', 'setTimeout("run(" + id + ")", 1)',
  ]) assert.equal(kinds(source).blocked.length, 1, source);
});

test('실행이 아닌 비슷한 이름은 막지 않는다', () => {
  for (const source of [
    'new WebAssembly.Function(sigToWasmTypes(sig), func)', 'typeof f === "function"', 'x instanceof Function', 'new KClass(Function, "Function1")',
    'createLegacyEval(code)', '// eval(code)\nrun()', 'setTimeout(run, 1)', 'setTimeout(() => "text", 1)',
  ]) assert.deepEqual(kinds(source), { blocked: [], review: [] }, source);
});

test('eval 이름의 메서드와 셰이더 문자열은 따로 알린다', () => {
  assert.deepEqual(kinds('regex.eval(input)'), { blocked: [], review: ['eval name'] });
  assert.deepEqual(kinds('class A { eval(x) { return x } }'), { blocked: [], review: ['eval name'] });
  assert.deepEqual(kinds('const s = "half4 c = content.eval(xy);"'), { blocked: [], review: ['eval string'] });
});

test('압축된 번들처럼 깊게 겹친 식도 끝까지 본다', () => {
  assert.equal(kinds(`x=${'a+'.repeat(20000)}eval(b)`).blocked.length, 1);
});

test('해석하지 못한 JS는 통과시키지 않는다', () => {
  assert.throws(() => findDynamicCode('function ('), /Cannot parse/);
});

test('.ait 안의 JS와 HTML 인라인 스크립트를 파일 이름과 함께 찾는다', async t => {
  const framework = createRequire(import.meta.resolve('@apps-in-toss/web-framework/package.json'));
  const { AppsInTossBundle } = createRequire(framework.resolve('@apps-in-toss/cli/package.json'))('@apps-in-toss/ait-format');
  const directory = await mkdtemp(join(tmpdir(), 'check-ait-'));
  t.after(() => rm(directory, { recursive: true, force: true }));
  const write = async files => {
    const writer = AppsInTossBundle.writer({ appName: 'check' });
    for (const [name, content] of Object.entries(files)) writer.addFile(name, new TextEncoder().encode(content));
    await writeFile(join(directory, 'check.ait'), await writer.toBuffer());
    return checkAit(join(directory, 'check.ait'));
  };
  const found = await write({ 'web/a.mjs': 'eval(x)', 'web/index.html': '<script>new Function(x)</script>', 'web/skiko.wasm': 'child.eval(xy)' });
  assert.deepEqual(found.blocked.map(item => item.file).sort(), ['web/a.mjs', 'web/index.html']);
  assert.equal(found.files, 2);
  assert.deepEqual((await write({ 'web/a.js': 'run()' })).blocked, []);
  for (const attributes of ['', ' type="module"', ' type=text/javascript', ' type="text/jscript"', ' data-type="application/json"', ' data-type="x" type="module"', ' data-src="a?type=importmap"']) {
    assert.equal((await write({ 'web/index.html': `<script${attributes}>eval(x)</script>` })).blocked.length, 1, attributes);
  }
  for (const attributes of [' type="application/ld+json"', " id=a type='application/json' nonce=b", ' type=importmap', ' type="text/template"']) {
    assert.deepEqual((await write({ 'web/index.html': `<script${attributes}>{"a": 1}</script>` })).blocked, [], attributes);
  }
  await assert.rejects(write({ 'web/a.txt': 'eval(x)' }), /No JavaScript/);
});
