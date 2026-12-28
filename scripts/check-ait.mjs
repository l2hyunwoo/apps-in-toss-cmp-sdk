import { readFile } from 'node:fs/promises';
import { createRequire } from 'node:module';
import { extname } from 'node:path';
import { pathToFileURL } from 'node:url';
import ts from 'typescript';

const GLOBALS = new Set(['globalThis', 'window', 'self', 'global']);

// blocked는 문자열을 코드로 실행하는 자리, review는 실행은 아니지만 심사에서 걸릴 수 있는 eval 이름과 문자열이다.
export function findDynamicCode(source, name = 'script.js') {
  const file = ts.createSourceFile(name, source, ts.ScriptTarget.Latest, true, ts.ScriptKind.JS);
  if (file.parseDiagnostics.length) throw new Error(`Cannot parse ${name}: ${ts.flattenDiagnosticMessageText(file.parseDiagnostics[0].messageText, ' ')}`);
  const blocked = [], review = [];
  const add = (list, kind, node) => {
    const { line, character } = file.getLineAndCharacterOfPosition(node.getStart());
    list.push({ kind, line: line + 1, column: character + 1, code: node.getText().slice(0, 80) });
  };
  const memberName = node => ts.isPropertyAccessExpression(node) ? node.name.text
    : ts.isElementAccessExpression(node) && ts.isStringLiteralLike(node.argumentExpression) ? node.argumentExpression.text : undefined;
  const unwrap = node => {
    while (ts.isParenthesizedExpression(node) || (ts.isBinaryExpression(node) && node.operatorToken.kind === ts.SyntaxKind.CommaToken)) {
      node = ts.isParenthesizedExpression(node) ? node.expression : node.right;
    }
    return node;
  };
  // 전역 이름이면 그 이름을, 다른 객체의 멤버면 undefined를 돌려준다.
  const globalName = node => {
    node = unwrap(node);
    if (ts.isIdentifier(node)) return node.text;
    const member = memberName(node);
    return member && ts.isIdentifier(node.expression) && GLOBALS.has(node.expression.text) ? member : undefined;
  };
  const buildsString = node => {
    while (ts.isBinaryExpression(node) && node.operatorToken.kind === ts.SyntaxKind.PlusToken) {
      if (buildsString(node.right)) return true;
      node = node.left;
    }
    return ts.isStringLiteralLike(node) || ts.isTemplateExpression(node);
  };
  // 압축된 번들은 식이 깊게 겹쳐 재귀로 돌면 호출 스택이 넘친다.
  const pending = [file];
  while (pending.length) {
    const node = pending.pop();
    const parent = node.parent;
    if (ts.isIdentifier(node) && node.text === 'eval') {
      const isName = (ts.isPropertyAccessExpression(parent) && parent.name === node) || (parent.name === node && !ts.isShorthandPropertyAssignment(parent));
      if (!isName) add(blocked, 'eval', parent);
      else if (!(ts.isPropertyAccessExpression(parent) && globalName(parent) === 'eval')) add(review, 'eval name', parent);
    }
    if (globalName(node) === 'eval' && memberName(node)) add(blocked, 'eval', node);
    if (ts.isCallExpression(node) || ts.isNewExpression(node)) {
      const callee = globalName(node.expression);
      const member = memberName(unwrap(node.expression));
      if (callee === 'Function' || (member === 'constructor' && memberName(unwrap(node.expression).expression) === 'constructor')) add(blocked, 'Function', node);
      if (['call', 'apply', 'bind'].includes(member) && globalName(unwrap(node.expression).expression) === 'Function') add(blocked, 'Function', node);
      if (['setTimeout', 'setInterval'].includes(callee) && node.arguments?.[0] && buildsString(node.arguments[0])) add(blocked, `${callee} string`, node);
    }
    if ((ts.isStringLiteralLike(node) || ts.isTemplateHead(node) || ts.isTemplateMiddle(node) || ts.isTemplateTail(node)) && /\beval\s*\(/.test(node.text)) {
      add(review, 'eval string', node);
    }
    ts.forEachChild(node, child => { pending.push(child); });
  }
  return { blocked, review };
}

function scripts(name, content) {
  if (['.js', '.mjs', '.cjs'].includes(extname(name))) return [content];
  if (extname(name) !== '.html') return [];
  // 실행되지 않는 데이터로 알려진 type만 건너뛴다. 모르는 type은 검사한다.
  const data = /(?:^|\s)type\s*=\s*["']?(?:application\/(?:[\w.-]+\+)?json|importmap|speculationrules|text\/template)["'\s]*(?:\s|$)/i;
  return [...content.matchAll(/<script\b([^>]*)>([\s\S]*?)<\/script\s*>/gi)]
    .filter(([, attributes]) => !data.test(attributes))
    .map(match => match[2]);
}

export async function checkAit(path) {
  // ait-format은 공식 CLI의 의존성이라 설치 방식과 관계없이 CLI를 거쳐 찾는다.
  const framework = createRequire(import.meta.resolve('@apps-in-toss/web-framework/package.json'));
  const { AppsInTossBundle } = createRequire(framework.resolve('@apps-in-toss/cli/package.json'))('@apps-in-toss/ait-format');
  const bundle = AppsInTossBundle.reader(await readFile(path));
  const result = { files: 0, blocked: [], review: [] };
  for (const name of bundle.listEntries()) {
    if (!/\.(?:[cm]?js|html)$/.test(name)) continue;
    result.files++;
    for (const source of scripts(name, new TextDecoder().decode(await bundle.readEntry(name)))) {
      const found = findDynamicCode(source, name.endsWith('.html') ? `${name}.js` : name);
      for (const key of ['blocked', 'review']) result[key].push(...found[key].map(item => ({ ...item, file: name })));
    }
  }
  if (!result.files) throw new Error(`No JavaScript found in ${path}`);
  return result;
}

export async function reportAit(path) {
  const { files, blocked, review } = await checkAit(path);
  const format = item => `  ${item.file}:${item.line}:${item.column} [${item.kind}] ${item.code.replace(/\s+/g, ' ')}`;
  if (review.length) console.warn(`Not executed as code, but Apps in Toss review may still flag these:\n${review.map(format).join('\n')}`);
  if (blocked.length) {
    console.error(`${path} runs strings as code, which Apps in Toss review rejects. Do not upload it.\n${blocked.map(format).join('\n')}`);
    return false;
  }
  console.log(`No dynamic code execution in ${path} (${files} files checked).`);
  return true;
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  if (!process.argv[2]) throw new Error('Usage: node scripts/check-ait.mjs <file.ait>');
  if (!await reportAit(process.argv[2])) process.exitCode = 1;
}
