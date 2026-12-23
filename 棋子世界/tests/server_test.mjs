// 服务端联网与 AI 流程测试：node tests/server_test.mjs
import http from 'node:http';

const BASE = process.env.BASE || 'http://127.0.0.1:18080';
let fails = 0;
function check(name, ok) {
  console.log((ok ? 'PASS ' : 'FAIL ') + name);
  if (!ok) fails++;
}
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function post(path, body) {
  const res = await fetch(BASE + path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body || {}),
  });
  return res.json();
}

function openSse(code, token) {
  const state = { last: null, events: 0 };
  const req = http.get(`${BASE}/api/rooms/${code}/events?token=${encodeURIComponent(token)}`, (res) => {
    let buf = '';
    res.setEncoding('utf8');
    res.on('data', (chunk) => {
      buf += chunk;
      let idx;
      while ((idx = buf.indexOf('\n\n')) >= 0) {
        const block = buf.slice(0, idx);
        buf = buf.slice(idx + 2);
        const dataLine = block.split('\n').find((l) => l.startsWith('data: '));
        if (dataLine) {
          try {
            state.last = JSON.parse(dataLine.slice(6));
            state.events++;
          } catch (e) {}
        }
      }
    });
  });
  req.on('error', () => {});
  state.close = () => req.destroy();
  return state;
}

async function waitFor(fn, timeout = 4000) {
  const t0 = Date.now();
  while (Date.now() - t0 < timeout) {
    if (fn()) return true;
    await sleep(30);
  }
  return false;
}

async function main() {
  const health = await (await fetch(BASE + '/api/health')).json();
  check('健康检查', health.ok === true);

  // ---------- 联网五子棋 ----------
  const created = await post('/api/rooms', { game: 'gomoku', name: '甲' });
  check('创建房间', created.ok && created.code && created.token && created.role === 'host');
  const code = created.code;
  const hostSse = openSse(code, created.token);
  check('房主 SSE 收到初始快照', await waitFor(() => hostSse.last && hostSse.last.status === 'waiting'));

  const joined = await post(`/api/rooms/${code}/join`, { name: '乙' });
  check('对方加入', joined.ok && joined.role === 'guest' && joined.color === 'w');
  const guestSse = openSse(code, joined.token);
  check('开局后双方收到 playing', await waitFor(() => hostSse.last && hostSse.last.status === 'playing' && guestSse.last && guestSse.last.status === 'playing'));

  const t0 = Date.now();
  let r = await post(`/api/rooms/${code}/action`, { token: created.token, action: { type: 'move', move: { x: 7, y: 7 } } });
  check('房主落子', r.ok === true);
  check('对方实时收到棋步', await waitFor(() => guestSse.last && guestSse.last.state.count === 1 && guestSse.last.state.turn === 'w'));
  console.log('  推送延迟 ms=' + (Date.now() - t0));

  r = await post(`/api/rooms/${code}/action`, { token: joined.token, action: { type: 'move', move: { x: 8, y: 8 } } });
  check('对方落子', r.ok === true);
  check('房主实时收到', await waitFor(() => hostSse.last && hostSse.last.state.count === 2));

  r = await post(`/api/rooms/${code}/action`, { token: joined.token, action: { type: 'move', move: { x: 9, y: 9 } } });
  check('未轮到对方时拒绝落子', r.ok === false && /轮到你/.test(r.error));

  // 提示申请
  r = await post(`/api/rooms/${code}/action`, { token: created.token, action: { type: 'hint-request' } });
  check('房主申请提示', r.ok === true);
  check('对方收到提示申请', await waitFor(() => guestSse.last && guestSse.last.pending && guestSse.last.pending.type === 'hint' && guestSse.last.pending.by === 'host'));
  r = await post(`/api/rooms/${code}/action`, { token: joined.token, action: { type: 'hint-response', accept: true } });
  check('对方同意提示', r.ok === true);
  check('房主收到提示着法', await waitFor(() => hostSse.last && hostSse.last.hint && hostSse.last.hint.move));

  // 悔棋
  r = await post(`/api/rooms/${code}/action`, { token: created.token, action: { type: 'undo-request' } });
  check('房主申请悔棋', r.ok === true);
  await waitFor(() => guestSse.last && guestSse.last.pending && guestSse.last.pending.type === 'undo');
  r = await post(`/api/rooms/${code}/action`, { token: joined.token, action: { type: 'undo-response', accept: true } });
  check('对方同意悔棋', r.ok === true);
  check('悔棋后回到第 1 手', await waitFor(() => hostSse.last && hostSse.last.state.count === 1 && hostSse.last.state.turn === 'w' && hostSse.last.hint === null));

  // 认输
  r = await post(`/api/rooms/${code}/action`, { token: created.token, action: { type: 'resign' } });
  check('房主认输', r.ok === true);
  check('对方收到结果', await waitFor(() => guestSse.last && guestSse.last.state.over === true && guestSse.last.state.winner === 'w'));

  // 再来一局
  r = await post(`/api/rooms/${code}/action`, { token: joined.token, action: { type: 'restart-request' } });
  check('对方申请重开', r.ok === true);
  await waitFor(() => hostSse.last && hostSse.last.pending && hostSse.last.pending.type === 'restart');
  r = await post(`/api/rooms/${code}/action`, { token: created.token, action: { type: 'restart-response', accept: true } });
  check('房主同意重开', r.ok === true);
  check('重开后棋盘清空', await waitFor(() => hostSse.last && hostSse.last.status === 'playing' && hostSse.last.state.count === 0));
  hostSse.close();
  guestSse.close();

  // ---------- 人机国际象棋 ----------
  const aiRoom = await post('/api/local', { game: 'chess', mode: 'ai', name: '我', difficulty: 'normal', color: 'w' });
  check('创建人机对局', aiRoom.ok && aiRoom.role === 'host' && aiRoom.color === 'w');
  const aiSse = openSse(aiRoom.code, aiRoom.token);
  check('人机初始快照', await waitFor(() => aiSse.last && aiSse.last.status === 'playing'));
  r = await post(`/api/rooms/${aiRoom.code}/action`, { token: aiRoom.token, action: { type: 'move', move: { from: [6, 4], to: [4, 4] } } });
  check('玩家走 e2-e4', r.ok === true);
  check('AI 自动应招', await waitFor(() => aiSse.last && aiSse.last.state.count === 2 && aiSse.last.state.turn === 'w' && aiSse.last.ai.thinking === false, 8000));
  r = await post(`/api/rooms/${aiRoom.code}/action`, { token: aiRoom.token, action: { type: 'hint' } });
  check('人机模式提示', r.ok === true && await waitFor(() => aiSse.last && aiSse.last.hint));
  r = await post(`/api/rooms/${aiRoom.code}/action`, { token: aiRoom.token, action: { type: 'undo' } });
  check('人机悔棋回到开局', r.ok === true && await waitFor(() => aiSse.last && aiSse.last.state.count === 0));
  aiSse.close();

  // ---------- 同屏象棋 ----------
  const localRoom = await post('/api/local', { game: 'xiangqi', mode: 'local', name: '甲' });
  check('创建同屏对局', localRoom.ok && localRoom.color === 'r');
  const lSse = openSse(localRoom.code, localRoom.token);
  await waitFor(() => lSse.last && lSse.last.status === 'playing');
  r = await post(`/api/rooms/${localRoom.code}/action`, { token: localRoom.token, action: { type: 'move', move: { from: [7, 7], to: [7, 4] } } });
  check('同屏象棋红方走子', r.ok === true && await waitFor(() => lSse.last && lSse.last.state.count === 1 && lSse.last.state.turn === 'b'));
  lSse.close();

  // ---------- 围棋与跳棋接口冒烟 ----------
  const goRoom = await post('/api/local', { game: 'go', mode: 'local' });
  const gSse = openSse(goRoom.code, goRoom.token);
  await waitFor(() => gSse.last && gSse.last.status === 'playing');
  r = await post(`/api/rooms/${goRoom.code}/action`, { token: goRoom.token, action: { type: 'move', move: { x: 3, y: 3 } } });
  check('围棋落子', r.ok === true && await waitFor(() => gSse.last && gSse.last.state.moveCount === 1));
  gSse.close();

  const drRoom = await post('/api/local', { game: 'draughts', mode: 'local' });
  const dSse = openSse(drRoom.code, drRoom.token);
  await waitFor(() => dSse.last && dSse.last.status === 'playing');
  r = await post(`/api/rooms/${drRoom.code}/action`, { token: drRoom.token, action: { type: 'move', move: { from: [2, 1], path: [[3, 0]] } } });
  check('跳棋走子', r.ok === true && await waitFor(() => dSse.last && dSse.last.state.count === 1));
  dSse.close();

  console.log(fails === 0 ? 'ALL PASS' : 'FAILS=' + fails);
  process.exit(fails === 0 ? 0 : 1);
}

main().catch((e) => { console.error(e); process.exit(1); });
