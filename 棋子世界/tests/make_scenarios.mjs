// 生成截图用的测试对局：node tests/make_scenarios.mjs > shots/scenarios.json
const BASE = process.env.BASE || 'http://127.0.0.1:18080';
const out = {};

async function post(path, body) {
  const res = await fetch(BASE + path, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body || {}) });
  return res.json();
}
async function move(code, token, m) {
  const r = await post(`/api/rooms/${code}/action`, { token, action: { type: 'move', move: m } });
  if (!r.ok) console.error('move failed', JSON.stringify(m), r.error);
}
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

// 1. 联网五子棋（带提示红圈）
{
  const c = await post('/api/rooms', { game: 'gomoku', name: '李锦鸿' });
  const j = await post(`/api/rooms/${c.code}/join`, { name: '隔壁老王' });
  await move(c.code, c.token, { x: 7, y: 7 });
  await move(c.code, j.token, { x: 8, y: 8 });
  await move(c.code, c.token, { x: 7, y: 8 });
  await move(c.code, j.token, { x: 8, y: 7 });
  await move(c.code, c.token, { x: 6, y: 6 });
  await move(c.code, j.token, { x: 9, y: 9 });
  await post(`/api/rooms/${c.code}/action`, { token: c.token, action: { type: 'hint-request' } });
  await post(`/api/rooms/${c.code}/action`, { token: j.token, action: { type: 'hint-response', accept: true } });
  out.gomoku = { code: c.code, hostToken: c.token, guestToken: j.token };
}
// 2. 同屏中国象棋
{
  const r = await post('/api/local', { game: 'xiangqi', mode: 'local', name: '李锦鸿' });
  const moves = [
    { from: [7, 7], to: [7, 4] }, { from: [0, 7], to: [2, 6] },
    { from: [9, 7], to: [7, 6] }, { from: [3, 6], to: [4, 6] },
    { from: [9, 8], to: [9, 7] }, { from: [2, 1], to: [2, 4] },
    { from: [6, 4], to: [5, 4] }, { from: [2, 1], to: [2, 4] },
  ];
  for (const m of moves) await move(r.code, r.token, m);
  out.xiangqi = { code: r.code, token: r.token };
}
// 3. 同屏国际象棋
{
  const r = await post('/api/local', { game: 'chess', mode: 'local', name: '李锦鸿' });
  const moves = [
    { from: [6, 4], to: [4, 4] }, { from: [1, 4], to: [3, 4] },
    { from: [7, 6], to: [5, 5] }, { from: [0, 1], to: [2, 2] },
    { from: [7, 5], to: [3, 1] }, { from: [1, 0], to: [2, 0] },
    { from: [3, 1], to: [4, 0] }, { from: [0, 6], to: [2, 5] },
    { from: [7, 4], to: [7, 6] }, { from: [1, 3], to: [2, 3] },
  ];
  for (const m of moves) await move(r.code, r.token, m);
  out.chess = { code: r.code, token: r.token };
}
// 4. 同屏围棋
{
  const r = await post('/api/local', { game: 'go', mode: 'local', name: '李锦鸿' });
  const pts = [[3, 3], [15, 15], [3, 4], [15, 14], [2, 3], [14, 15], [2, 4], [14, 14], [4, 5], [16, 16], [16, 13], [13, 16]];
  for (const p of pts) await move(r.code, r.token, { x: p[0], y: p[1] });
  out.go = { code: r.code, token: r.token };
}
// 5. 同屏国际跳棋（按合法着法自动走 9 步）
{
  const r = await post('/api/local', { game: 'draughts', mode: 'local', name: '李锦鸿' });
  for (let i = 0; i < 9; i++) {
    const snap = await (await fetch(`${BASE}/api/rooms/${r.code}?token=${r.token}`)).json();
    const legal = snap.legal || [];
    if (!legal.length) break;
    const pick = legal.find((m) => m.path.length > 1) || legal[i % legal.length];
    await move(r.code, r.token, { from: pick.from, path: pick.path });
  }
  out.draughts = { code: r.code, token: r.token };
}
// 6. 人机中国象棋（玩家执红先手）
{
  const r = await post('/api/local', { game: 'xiangqi', mode: 'ai', name: '李锦鸿', difficulty: 'normal', color: 'r' });
  await move(r.code, r.token, { from: [7, 7], to: [7, 4] });
  await sleep(1400);
  await move(r.code, r.token, { from: [9, 7], to: [7, 6] });
  await sleep(1400);
  out.aiXiangqi = { code: r.code, token: r.token };
}
console.log(JSON.stringify(out, null, 2));
