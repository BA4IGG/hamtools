'use strict';

/**
 * DMR ID 代理的纯逻辑自检：不需要 MySQL、不需要 .env、不连网、不需要 Android 源码。
 * 用法：npm run dmrid:check
 *
 * 生产机通常只部署 server/ 这一个目录，所以自检只依赖本目录内的文件；
 * 如果恰好同时有 Android 工程源码，会附带核对 App 端的接口路径（找不到就跳过，不算失败）。
 */

const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { normalizeDmrQuery } = require('../src/routes/ham');

const root = path.resolve(__dirname, '..');
let passed = 0;

function check(name, fn) {
  fn();
  passed += 1;
  console.log(`  ✓ ${name}`);
}

check('接受 1–7 位 DMR ID', () => {
  assert.deepEqual(normalizeDmrQuery({ id: '3101234' }), { param: 'id', value: '3101234' });
  assert.deepEqual(normalizeDmrQuery({ id: ' 4-606-666 ' }), { param: 'id', value: '4606666' });
});

check('接受呼号并去掉 SSID 与非法字符', () => {
  assert.deepEqual(normalizeDmrQuery({ callsign: 'ba4igg-7' }), { param: 'callsign', value: 'BA4IGG' });
  assert.deepEqual(normalizeDmrQuery({ callsign: 'W1AW/P' }), { param: 'callsign', value: 'W1AW' });
});

check('拒绝空输入与 0 开头的 ID', () => {
  assert.equal(normalizeDmrQuery({}), null);
  assert.equal(normalizeDmrQuery({ id: '' }), null);
  assert.equal(normalizeDmrQuery({ id: '0123456' }), null);
});

check('拒绝 8 位数字，不让其落进呼号分支', () => {
  assert.equal(normalizeDmrQuery({ id: '12345678' }), null);
  assert.equal(normalizeDmrQuery({ id: '99999999' }), null);
});

check('拒绝纯符号与太短的呼号', () => {
  assert.equal(normalizeDmrQuery({ callsign: '!!!' }), null);
  assert.equal(normalizeDmrQuery({ callsign: 'AB' }), null);
});

check('拒绝 URL / 查询串注入', () => {
  assert.equal(normalizeDmrQuery({ id: '3101234&foo=bar' }), null);
  assert.equal(normalizeDmrQuery({ callsign: "W1AW'%20OR%201=1" }), null);
});

check('路由存在且上游错误以结构化 error 返回', () => {
  const source = fs.readFileSync(path.join(root, 'src/routes/ham.js'), 'utf8');
  assert.match(source, /router\.get\('\/dmrid'/);
  assert.match(source, /error: 'UPSTREAM'/);
  assert.match(source, /dmridCache/);
  assert.match(source, /RADIOID_URL/);
});

check('App 端路径与参数名一致（源码存在时才核对）', () => {
  const appConfig = path.join(root, '../app/src/main/java/com/ham/tools/data/AppConfig.kt');
  const parser = path.join(root, '../app/src/main/java/com/ham/tools/data/dmrid/DmrIdParser.kt');
  if (!fs.existsSync(appConfig) || !fs.existsSync(parser)) return; // 生产机只有 server/，跳过
  const configText = fs.readFileSync(appConfig, 'utf8');
  const parserText = fs.readFileSync(parser, 'utf8');
  assert.match(configText, /api\/ham\/dmrid/);
  assert.match(configText, /database\.radioid\.net\/api\/dmr\/user\//);
  assert.match(parserText, /DmrQueryKind\.ID -> "id"/);
  assert.match(parserText, /DmrQueryKind\.CALLSIGN -> "callsign"/);
});

console.log(`\nDMR ID 代理自检通过：${passed} 项`);
