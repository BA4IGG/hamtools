'use strict';

/**
 * 通联日志云同步的纯逻辑自检：不需要 MySQL、不需要 .env、不连网、不需要 Android 源码。
 * 用法：npm run logbook:check
 *
 * 生产机通常只部署 server/ 这一个目录，所以自检只依赖本目录内的文件；
 * 如果恰好同时有 Android 工程源码，会附带核对 App 端接口路径（找不到就跳过，不算失败）。
 */

const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { sanitize } = require('../src/routes/logbook');

const root = path.resolve(__dirname, '..');
let passed = 0;

function check(name, fn) {
  fn();
  passed += 1;
  console.log(`  ✓ ${name}`);
}

check('接受合法日志并保留核心字段', () => {
  const out = sanitize({
    version: 99,
    records: [{
      id: 'rec-1',
      call: 'ba4igg',
      qsoDate: '2026-11-26',
      timeOn: '1146',
      timeOff: '1152',
      band: '20m',
      freqMhz: '14.074',
      mode: 'ft8',
      rstSent: '59',
      rstRcvd: '59',
      myCall: 'ba4igg',
      qth: '上海',
      comment: '中文备注',
      qslSent: 'requested',
      qslRcvd: 'confirmed',
      qslExchangeId: 12,
      updatedAt: 1700000000000,
    }],
  });
  assert.equal(out.version, 1);
  assert.equal(out.records.length, 1);
  assert.equal(out.records[0].call, 'BA4IGG');
  assert.equal(out.records[0].mode, 'FT8');
  assert.equal(out.records[0].qslSent, 'requested');
  assert.equal(out.records[0].qslRcvd, 'confirmed');
  assert.equal(out.records[0].qslExchangeId, 12);
});

check('丢弃未知字段，不把任意内容写进数据库', () => {
  const out = sanitize({
    records: [{
      call: 'K1ABC', qsoDate: '2026-01-01', timeOn: '0100',
      password: 'secret', profile: { email: 'x@y.z' }, evil: 'DROP TABLE',
    }],
    unexpected: { anything: true },
  });
  assert.equal(out.records[0].password, undefined);
  assert.equal(out.records[0].profile, undefined);
  assert.equal(out.records[0].evil, undefined);
  assert.equal(out.unexpected, undefined);
});

check('丢弃缺呼号 / 日期 / 时间或格式错误的记录', () => {
  const out = sanitize({
    records: [
      { qsoDate: '2026-01-01', timeOn: '0100' },
      { call: 'K1ABC', qsoDate: '2026/01/01', timeOn: '0100' },
      { call: 'K1ABC', qsoDate: '2026-01-01', timeOn: '99' },
      { call: 'K1ABC', qsoDate: '2026-01-01', timeOn: '0100' },
    ],
  });
  assert.equal(out.records.length, 1);
});

check('超长字段被截断', () => {
  const out = sanitize({
    records: [{
      call: 'K1ABC', qsoDate: '2026-01-01', timeOn: '0100',
      comment: 'x'.repeat(5000), qth: 'y'.repeat(500),
    }],
  });
  assert.equal(out.records[0].comment.length, 2000);
  assert.equal(out.records[0].qth.length, 120);
});

check('QSL 状态只接受白名单', () => {
  const out = sanitize({
    records: [{
      call: 'K1ABC', qsoDate: '2026-01-01', timeOn: '0100',
      qslSent: 'hacked', qslRcvd: 'confirmed',
    }],
  });
  assert.equal(out.records[0].qslSent, 'none');
  assert.equal(out.records[0].qslRcvd, 'confirmed');
});

check('拒绝非法载荷与超量记录', () => {
  assert.equal(sanitize(null), null);
  assert.equal(sanitize([]), null);
  assert.equal(sanitize({ records: 'nope' }), null);
  assert.equal(sanitize({ records: new Array(20001).fill({}) }), null);
});

check('路由挂载、建表与 2 MB 限制一致', () => {
  const index = fs.readFileSync(path.join(root, 'src/index.js'), 'utf8');
  const db = fs.readFileSync(path.join(root, 'src/db.js'), 'utf8');
  const schema = fs.readFileSync(path.join(root, 'schema.sql'), 'utf8');
  const route = fs.readFileSync(path.join(root, 'src/routes/logbook.js'), 'utf8');

  assert.match(index, /app\.use\('\/api\/logbook', express\.json\(\{ limit: '2mb' \}\)\)/);
  assert.match(index, /app\.use\('\/api\/logbook', logbookRoutes\.router\)/);
  assert.match(db, /CREATE TABLE IF NOT EXISTS qso_logbooks/);
  assert.match(schema, /CREATE TABLE IF NOT EXISTS `qso_logbooks`/);
  assert.match(route, /router\.get\('\/ping'/);
  assert.match(route, /router\.get\('\/records', requireAuth/);
  assert.match(route, /router\.put\('\/records', requireAuth/);
  assert.match(route, /router\.delete\('\/records', requireAuth/);
});

// 可选增强：只有在同一仓库里存在 Android 源码时才核对 App 端路径
const appApi = path.resolve(
  root, '..', 'app/src/main/java/com/ham/tools/data/logbook/LogbookCloudApi.kt'
);
if (fs.existsSync(appApi)) {
  check('App 端接口路径与服务端一致（附带核对）', () => {
    const kotlin = fs.readFileSync(appApi, 'utf8');
    assert.match(kotlin, /"\/api\/logbook\/ping"/);
    assert.match(kotlin, /"\/api\/logbook\/records"/);
  });
} else {
  console.log('  ⓘ 未检测到 Android 源码，跳过 App 端路径核对（不影响服务端自检）');
}

console.log(`\n通联日志自检通过：${passed} 项`);
