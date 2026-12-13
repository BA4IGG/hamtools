'use strict';

/**
 * 通联日志「账号云同步」API（可选增强）。
 *
 * 约定：
 * - App 不登录也能完整使用日志；登录后才调用这里，本地文件始终是工作副本。
 * - 一个账号存一整本日志的 JSON（含软删除墓碑），合并由客户端按 updatedAt 完成，
 *   服务端不做业务合并，只做字段白名单、长度截断与体积限制。
 * - 不保存任何与通联无关的个人信息；日志内容只有本人令牌可读写。
 * - GET /ping 是能力探测：旧版服务端返回 404，App 会如实标注「服务端未部署」，
 *   绝不把本机数据伪装成已同步。
 */

const express = require('express');
const db = require('../db');
const { requireAuth } = require('./auth');

const router = express.Router();

const MAX_RECORDS = 20_000;
const MAX_BYTES = 2 * 1024 * 1024;
const QSL_FLAGS = new Set(['none', 'requested', 'sent', 'confirmed', 'not_needed']);

function fail(res, status, code, message) {
  return res.status(status).json({ error: { code, message } });
}

function str(value, max) {
  return typeof value === 'string' ? value.slice(0, max) : '';
}

function long(value, fallback = 0) {
  const n = Number(value);
  if (!Number.isFinite(n)) return fallback;
  return Math.max(0, Math.min(9_000_000_000_000_000, Math.trunc(n)));
}

/**
 * 只保留 App 端 QsoRecord 认识的字段。
 * 无效记录（缺呼号/日期/时间，或日期时间格式不对）直接丢弃，不让脏数据进库。
 */
function sanitize(raw) {
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) return null;
  if (!Array.isArray(raw.records)) return null;
  if (raw.records.length > MAX_RECORDS) return null;

  const records = [];
  for (const item of raw.records) {
    if (!item || typeof item !== 'object' || Array.isArray(item)) continue;
    const call = str(item.call, 16).trim().toUpperCase();
    const qsoDate = str(item.qsoDate, 10).trim();
    const timeOn = str(item.timeOn, 4).trim();
    if (!call) continue;
    if (!/^\d{4}-\d{2}-\d{2}$/.test(qsoDate)) continue;
    if (!/^\d{4}$/.test(timeOn)) continue;

    const id = str(item.id, 80).trim() || `${qsoDate}-${timeOn}-${call}`;
    records.push({
      id,
      call,
      qsoDate,
      timeOn,
      timeOff: str(item.timeOff, 4),
      band: str(item.band, 16),
      freqMhz: str(item.freqMhz, 16),
      mode: str(item.mode, 16).toUpperCase() || 'SSB',
      rstSent: str(item.rstSent, 8) || '59',
      rstRcvd: str(item.rstRcvd, 8) || '59',
      myCall: str(item.myCall, 16).trim().toUpperCase(),
      myGrid: str(item.myGrid, 12).trim().toUpperCase(),
      theirGrid: str(item.theirGrid, 12).trim().toUpperCase(),
      qth: str(item.qth, 120),
      name: str(item.name, 80),
      txPower: str(item.txPower, 16),
      rig: str(item.rig, 80),
      antenna: str(item.antenna, 80),
      comment: str(item.comment, 2000),
      qslSent: QSL_FLAGS.has(item.qslSent) ? item.qslSent : 'none',
      qslRcvd: QSL_FLAGS.has(item.qslRcvd) ? item.qslRcvd : 'none',
      qslExchangeId: Number.isFinite(Number(item.qslExchangeId)) && Number(item.qslExchangeId) > 0
        ? Math.trunc(Number(item.qslExchangeId))
        : null,
      createdAt: long(item.createdAt),
      updatedAt: long(item.updatedAt),
      deleted: item.deleted === true,
    });
  }

  return { version: 1, records };
}

function toIso(value) {
  if (!value) return null;
  if (value instanceof Date) return value.toISOString();
  return String(value);
}

/** GET /api/logbook/ping —— 无需登录的能力探测。 */
router.get('/ping', (_req, res) => {
  res.json({ ok: true, feature: 'logbook-sync', version: 1, requiresLogin: true });
});

/** GET /api/logbook/records —— 取回本账号的整本日志。 */
router.get('/records', requireAuth, async (req, res) => {
  try {
    const [rows] = await db.pool.query(
      'SELECT data, record_count, updated_at FROM qso_logbooks WHERE user_id = ? LIMIT 1',
      [req.userId]
    );
    if (!rows[0]) {
      return res.json({ data: { version: 1, records: [] }, count: 0, updatedAt: null });
    }
    let data;
    try {
      data = JSON.parse(rows[0].data);
    } catch (_error) {
      data = { version: 1, records: [] };
    }
    return res.json({
      data,
      count: rows[0].record_count || 0,
      updatedAt: toIso(rows[0].updated_at),
    });
  } catch (error) {
    console.error('[logbook] get records failed:', error.message);
    return fail(res, 500, 'SERVER_ERROR', '服务器开小差了，请稍后重试');
  }
});

/** PUT /api/logbook/records —— 覆盖保存整本日志（合并已在客户端完成）。 */
router.put('/records', requireAuth, async (req, res) => {
  const data = sanitize(req.body && req.body.data);
  if (!data) return fail(res, 400, 'BAD_PAYLOAD', '日志格式不合法');

  const serialized = JSON.stringify(data);
  const bytes = Buffer.byteLength(serialized, 'utf8');
  if (bytes > MAX_BYTES) {
    return fail(res, 413, 'PAYLOAD_TOO_LARGE', '日志体积超过 2 MB，请先导出备份并精简');
  }

  try {
    await db.pool.query(
      `INSERT INTO qso_logbooks (user_id, data, record_count) VALUES (?, ?, ?)
       ON DUPLICATE KEY UPDATE data = VALUES(data), record_count = VALUES(record_count),
       updated_at = CURRENT_TIMESTAMP`,
      [req.userId, serialized, data.records.length]
    );
    const [rows] = await db.pool.query(
      'SELECT updated_at FROM qso_logbooks WHERE user_id = ? LIMIT 1',
      [req.userId]
    );
    return res.json({
      ok: true,
      count: data.records.length,
      bytes,
      updatedAt: toIso(rows[0] && rows[0].updated_at),
    });
  } catch (error) {
    console.error('[logbook] save records failed:', error.message);
    return fail(res, 500, 'SERVER_ERROR', '服务器开小差了，请稍后重试');
  }
});

/** DELETE /api/logbook/records —— 删除本账号的云端日志。 */
router.delete('/records', requireAuth, async (req, res) => {
  try {
    await db.pool.query('DELETE FROM qso_logbooks WHERE user_id = ?', [req.userId]);
    return res.json({ ok: true });
  } catch (error) {
    console.error('[logbook] delete records failed:', error.message);
    return fail(res, 500, 'SERVER_ERROR', '服务器开小差了，请稍后重试');
  }
});

module.exports = { router, sanitize };
