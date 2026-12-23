// 浏览器端到端测试：首页 → 同屏开局 → 落子/提示/悔棋 → 联网加入 → 对方落子 → 提示授权 → 认输
import { spawn } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';

const BASE = process.env.BASE || 'http://127.0.0.1:18080';
const chrome = 'C:/Program Files/Google/Chrome/Application/chrome.exe';
const port = 9800 + Math.floor(Math.random() * 100);
const userDir = path.join(os.tmpdir(), 'qz_browser_' + Date.now());
const proc = spawn(chrome, [
  '--headless=new', '--disable-gpu', '--no-sandbox', '--hide-scrollbars',
  '--remote-debugging-port=' + port, '--user-data-dir=' + userDir,
  '--window-size=1440,1000', 'about:blank',
], { stdio: 'ignore' });

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
let fails = 0;
function check(name, ok, extra) {
  console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok || !extra ? '' : '  << ' + extra));
  if (!ok) fails++;
}

async function main() {
  let target = null;
  for (let i = 0; i < 60 && !target; i++) {
    try {
      const list = await (await fetch(`http://127.0.0.1:${port}/json/list`)).json();
      target = list.find((t) => t.type === 'page');
    } catch (e) {}
    if (!target) await sleep(150);
  }
  if (!target) throw new Error('chrome not ready');
  const ws = new WebSocket(target.webSocketDebuggerUrl);
  await new Promise((res, rej) => { ws.onopen = res; ws.onerror = rej; });
  let seq = 0;
  const pending = new Map();
  const errors = [];
  ws.onmessage = (ev) => {
    const msg = JSON.parse(ev.data);
    if (msg.id && pending.has(msg.id)) {
      const { resolve, reject } = pending.get(msg.id);
      pending.delete(msg.id);
      if (msg.error) reject(new Error(msg.error.message)); else resolve(msg.result);
    } else if (msg.method === 'Runtime.exceptionThrown') {
      const d = msg.params.exceptionDetails;
      errors.push((d.exception && d.exception.description) || d.text || 'exception');
    } else if (msg.method === 'Log.entryAdded' && msg.params.entry.level === 'error') {
      errors.push(msg.params.entry.text);
    }
  };
  const send = (method, params) => new Promise((resolve, reject) => {
    const id = ++seq;
    pending.set(id, { resolve, reject });
    ws.send(JSON.stringify({ id, method, params: params || {} }));
  });
  const evaluate = async (expression) => {
    const r = await send('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true });
    if (r.exceptionDetails) return { error: r.exceptionDetails.text };
    return r.result.value;
  };
  const nav = async (url, wait = 1600) => {
    await send('Page.navigate', { url });
    await sleep(wait);
  };
  await send('Page.enable');
  await send('Runtime.enable');
  await send('Log.enable');

  // ---------- 1. 首页 ----------
  await nav(BASE + '/', 1800);
  const homeCards = await evaluate("document.querySelectorAll('.game-card').length");
  check('首页显示 5 张棋种卡片', homeCards === 5, 'cards=' + homeCards);
  const title = await evaluate("document.querySelector('.hero h1') && document.querySelector('.hero h1').textContent");
  check('首页标题为棋子世界', (title || '').replace(/\s/g, '') === '棋子世界', title);

  // ---------- 2. 同屏五子棋 ----------
  await evaluate("document.querySelector('[data-play=\"gomoku\"]').click()");
  await sleep(300);
  check('点击开始弹出开局设置', await evaluate("!!document.querySelector('.modal-card')"));
  await evaluate("document.querySelector('.seg[data-seg=\"mode\"] button[data-val=\"local\"]').click()");
  await evaluate("document.querySelector('#setup-name').value='测试员'; document.querySelector('#setup-start').click()");
  await sleep(1200);
  const hash1 = await evaluate('location.hash');
  check('进入同屏对局界面', /^#\/room\//.test(hash1), hash1);
  check('棋盘画布已渲染', await evaluate("(() => { const c = document.getElementById('board'); return c && c.width > 100 && c.height > 100; })()"));

  const clickPoint = async (fx, fy) => {
    await evaluate(`(() => {
      const c = document.getElementById('board');
      const r = c.getBoundingClientRect();
      c.dispatchEvent(new MouseEvent('click', { bubbles: true, clientX: r.left + r.width * ${fx}, clientY: r.top + r.height * ${fy} }));
      return true;
    })()`);
  };
  // 五子棋：cell = 1/15，点 (7,7) → (8/15, 8/15)
  await clickPoint(8 / 15, 8 / 15);
  await sleep(500);
  const h1 = await evaluate("document.getElementById('history').textContent");
  check('点击棋盘落子并写入棋谱', /H8/.test(h1), h1);
  await clickPoint(9 / 15, 9 / 15);
  await sleep(500);
  const h2 = await evaluate("document.getElementById('history').textContent");
  check('第二手落子成功', /I7/.test(h2), h2);
  await evaluate("document.querySelector('[data-act=\"hint\"]').click()");
  await sleep(500);
  const toastTxt = await evaluate("document.getElementById('toast-root').textContent");
  check('提示按钮返回建议', /建议着法|提示/.test(toastTxt), toastTxt);
  await evaluate("document.querySelector('[data-act=\"undo\"]').click()");
  await sleep(500);
  const h3 = await evaluate("document.querySelectorAll('#history li').length");
  check('悔棋撤回一手', h3 === 1, 'moves=' + h3);

  // ---------- 3. 联网加入 ----------
  const created = await (await fetch(BASE + '/api/rooms', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ game: 'gomoku', name: '房主甲' }) })).json();
  await nav(BASE + '/#/room/' + created.code, 1800);
  const joinTitle = await evaluate("document.querySelector('.join-card h2') && document.querySelector('.join-card h2').textContent");
  check('邀请链接打开显示加入页', /加入/.test(joinTitle || ''), joinTitle);
  await evaluate("document.getElementById('join-name').value='访客乙'; document.getElementById('join-ok').click()");
  await sleep(1400);
  const guestStatus = await evaluate("document.getElementById('status-main') && document.getElementById('status-main').textContent");
  check('加入后进入对局且轮到房主', /等待对方落子/.test(guestStatus || ''), guestStatus);
  // 房主（轮到自己）申请提示 → 访客弹窗 → 同意
  await fetch(BASE + `/api/rooms/${created.code}/action`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ token: created.token, action: { type: 'hint-request' } }) });
  await sleep(600);
  const modalTitle = await evaluate("document.querySelector('#modal-root .modal-title') && document.querySelector('#modal-root .modal-title').textContent");
  check('收到提示申请弹窗', /提示/.test(modalTitle || ''), modalTitle);
  await evaluate("document.querySelector('#modal-root [data-act=\"accept\"]').click()");
  await sleep(600);
  const modalGone = await evaluate("!document.querySelector('#modal-root .modal-card')");
  check('同意后弹窗关闭', modalGone);
  // 房主走一步
  await fetch(BASE + `/api/rooms/${created.code}/action`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ token: created.token, action: { type: 'move', move: { x: 7, y: 7 } } }) });
  await sleep(600);
  const guestHist = await evaluate("document.getElementById('history').textContent");
  check('对方落子实时推送到访客', /H8/.test(guestHist), guestHist);
  const guestStatus2 = await evaluate("document.getElementById('status-main').textContent");
  check('访客轮到自己落子', /轮到你落子/.test(guestStatus2), guestStatus2);
  // 访客认输 → 确认 → 结束弹窗
  await evaluate("document.querySelector('[data-act=\"resign\"]').click()");
  await sleep(300);
  check('认输弹出确认框', await evaluate("!!document.querySelector('#modal-root .modal-card')"));
  await evaluate("document.querySelector('#modal-root [data-act=\"ok\"]').click()");
  await sleep(700);
  const overTitle = await evaluate("document.querySelector('#modal-root .modal-title') && document.querySelector('#modal-root .modal-title').textContent");
  check('认输后弹出结果', /获胜/.test(overTitle || ''), overTitle);

  const jsErrors = errors.filter((e) => !/Failed to load resource/.test(e));
  check('浏览器无未捕获异常', jsErrors.length === 0, jsErrors.slice(0, 3).join(' | '));
  ws.close();
}

main().catch((e) => { console.error(e); fails++; }).finally(async () => {
  try { proc.kill(); } catch (e) {}
  await sleep(300);
  try { fs.rmSync(userDir, { recursive: true, force: true }); } catch (e) {}
  console.log(fails === 0 ? 'BROWSER ALL PASS' : 'BROWSER FAILS=' + fails);
  process.exit(fails === 0 ? 0 : 1);
});
