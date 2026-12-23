import { GAMES, colorLabel, colorShort, modeLabel, levelLabel } from './games.js';
import { api, openSse, loadSession, saveSession } from './net.js';
import { drawBoard, pointToCoord } from './render.js';
import { toast, openModal, closeModal, confirmDialog, escapeHtml, copyText } from './ui.js';

function seatColor(snap, role) {
  if (!snap) return null;
  const seat = role === 'host' ? snap.host : snap.guest;
  return seat ? seat.color : null;
}

function fmtClock(ms) {
  const s = Math.max(0, Math.ceil(ms / 1000));
  const m = Math.floor(s / 60);
  const r = s % 60;
  return m + ':' + (r < 10 ? '0' : '') + r;
}

export function mountGame(root, code, navigate) {
  const session = loadSession(code);
  if (!session) return renderJoin(root, code, navigate);
  return startRoom(root, code, session, navigate);
}

// ================= 加入房间页 =================
function renderJoin(root, code, navigate) {
  document.title = '加入对局 · 棋子世界';
  root.innerHTML = `<div class="center-page"><div class="join-card"><p style="font-family:var(--font-sans);color:var(--muted);font-size:13px">正在读取房间…</p></div></div>`;
  let disposed = false;
  (async () => {
    const info = await api('/api/rooms/' + encodeURIComponent(code) + '/info', undefined, 'GET');
    if (disposed) return;
    if (!info || !info.ok) {
      root.innerHTML = `<div class="center-page"><div class="join-card">
        <div class="modal-eyebrow">房间不存在</div>
        <h2>这个房间找不到了</h2>
        <p class="join-meta">房间码 <b>${escapeHtml(code)}</b> 无效，或者房间已经过期（超过 2 小时无人活动会自动清理）。</p>
        <div class="modal-actions"><button class="btn btn-primary" id="join-back">返回大厅</button></div>
      </div></div>`;
      root.querySelector('#join-back').addEventListener('click', () => navigate('#/'));
      return;
    }
    const g = GAMES[info.game] || { name: info.gameName };
    if (!info.canJoin) {
      root.innerHTML = `<div class="center-page"><div class="join-card">
        <div class="modal-eyebrow">${escapeHtml(g.en || 'ROOM')} · 房间状态</div>
        <h2>${escapeHtml(g.name)}</h2>
        <p class="join-meta">房主：<b>${escapeHtml(info.hostName)}</b></p>
        <p class="join-meta">这个房间已经开局或已坐满，不能再加入了。想要对局可以自己开一个新房间。</p>
        <div class="modal-actions"><button class="btn btn-primary" id="join-back">返回大厅</button></div>
      </div></div>`;
      root.querySelector('#join-back').addEventListener('click', () => navigate('#/'));
      return;
    }
    root.innerHTML = `<div class="center-page"><div class="join-card">
      <div class="modal-eyebrow">${escapeHtml(g.en || '')} · 对局邀请</div>
      <h2>加入「${escapeHtml(g.name)}」对局</h2>
      <p class="join-meta">房主 <b>${escapeHtml(info.hostName)}</b> 邀请你入座，你执后手（${colorLabel(GAMES[info.game] ? GAMES[info.game].second : '')}）。</p>
      <div class="field-label">你的昵称</div>
      <input class="text-input" id="join-name" maxlength="12" placeholder="输入昵称，例如：小明">
      <div class="modal-actions">
        <button class="btn btn-outline" id="join-cancel">返回大厅</button>
        <button class="btn btn-primary" id="join-ok">加入对局</button>
      </div>
    </div></div>`;
    const input = root.querySelector('#join-name');
    setTimeout(() => input.focus(), 50);
    root.querySelector('#join-cancel').addEventListener('click', () => navigate('#/'));
    const doJoin = async () => {
      const name = (input.value || '').trim() || '挑战者';
      const btn = root.querySelector('#join-ok');
      btn.disabled = true;
      btn.textContent = '正在入座…';
      const res = await api('/api/rooms/' + encodeURIComponent(code) + '/join', { name });
      if (!res || !res.ok) {
        btn.disabled = false;
        btn.textContent = '加入对局';
        toast((res && res.error) || '加入失败', 'err');
        return;
      }
      saveSession(code, { token: res.token, role: res.role, name, game: info.game, mode: 'online' });
      startRoom(root, code, loadSession(code), navigate);
    };
    root.querySelector('#join-ok').addEventListener('click', doJoin);
    input.addEventListener('keydown', (e) => { if (e.key === 'Enter') doJoin(); });
  })();
  return () => { disposed = true; };
}

// ================= 对局主界面 =================
function startRoom(root, code, session, navigate) {
  const gameId = session.game;
  const g = GAMES[gameId];
  document.title = g.name + ' · 棋子世界';

  let snap = null;
  let sse = null;
  let sseOnline = true;
  let clockSkew = 0;
  let lastNoticeId = 0;
  let lastHintId = 0;
  let lastLabelCount = -1;
  let overShown = false;
  let lastStatus = null;
  let shownPendingId = 0;
  let selection = null; // {from:[r,c], path:[[r,c]...]}
  let hover = null;
  let layout = null;
  let rafPending = false;
  let disposed = false;

  root.innerHTML = `
  <div class="game-shell">
    <div class="game-top">
      <div class="game-top-inner">
        <div style="display:flex;align-items:center;gap:10px;min-width:0">
          <button class="back-btn" id="btn-back">← 大厅</button>
          <div class="game-heading">
            <div class="seal">棋</div>
            <h2 id="g-title">${escapeHtml(g.name)}</h2>
            <span class="mode-pill" id="g-mode">${escapeHtml(modeLabel(session.mode || 'online'))}</span>
          </div>
        </div>
        <div class="top-right" id="top-right"></div>
      </div>
    </div>
    <div class="game-layout">
      <div class="left-col">
        <div class="players">
          <div class="player-card" id="pc-host"></div>
          <div class="vs-mark">弈</div>
          <div class="player-card" id="pc-guest"></div>
        </div>
        <div class="board-wrap ${gameId === 'xiangqi' ? 'xiangqi' : ''}" id="board-wrap">
          <canvas class="board-canvas" id="board"></canvas>
          <div class="board-overlay hidden" id="board-overlay"></div>
        </div>
      </div>
      <aside class="right-col">
        <div class="panel-card status-card">
          <div class="status-badge" id="status-badge">弈</div>
          <div style="flex:1;min-width:0">
            <div class="status-main" id="status-main">连接中…</div>
            <div class="status-sub" id="status-sub"></div>
            <div class="pending-banner hidden" id="pending-banner"></div>
          </div>
        </div>
        <div class="panel-card">
          <div class="panel-title">对局操作</div>
          <div class="actions-grid" id="actions"></div>
          <div class="rules-note">${escapeHtml(g.rules)}</div>
        </div>
        <div class="panel-card history-card">
          <div class="panel-title">棋谱</div>
          <ol class="history-list" id="history"></ol>
        </div>
      </aside>
    </div>
  </div>`;

  const $ = (id) => root.querySelector('#' + id);
  const canvas = $('board');
  const wrap = $('board-wrap');

  $('btn-back').addEventListener('click', () => navigate('#/'));
  $('g-mode').textContent = modeLabel(session.mode || 'online') + (session.mode === 'ai' && snap && snap.ai ? ' · ' + levelLabel(snap.ai.level) : '');

  // 顶部右侧
  const topRight = $('top-right');
  if ((session.mode || 'online') === 'online') {
    topRight.innerHTML = `<span class="room-code">房间 <b>${escapeHtml(code)}</b></span><button class="mini-btn" id="btn-copy">复制邀请链接</button>`;
    $('btn-copy').addEventListener('click', () => copyInvite());
  }

  async function copyInvite() {
    const link = location.origin + '/#/room/' + code;
    const ok = await copyText(link);
    toast(ok ? '邀请链接已复制，发给对方即可' : '复制失败，请手动复制地址栏链接');
  }

  // 初始快照
  (async () => {
    const data = await api('/api/rooms/' + encodeURIComponent(code) + '?token=' + encodeURIComponent(session.token), undefined, 'GET');
    if (disposed) return;
    if (data && data.ok === false) {
      toast(data.error || '身份已失效', 'err');
      return;
    }
    if (data && data.state) handleSnapshot(data);
  })();

  sse = openSse(code, session.token, (data) => handleSnapshot(data), (online) => {
    sseOnline = online;
    if (snap) renderOverlay();
  });

  // ---------- 快照处理 ----------
  function handleSnapshot(data) {
    if (disposed || !data || !data.state) return;
    snap = data;
    clockSkew = data.clock.serverNow - Date.now();
    if (data.mode === 'ai' && data.ai) {
      $('g-mode').textContent = '人机对战 · ' + levelLabel(data.ai.level);
    }
    // 通知
    if (data.notice && data.notice.id > lastNoticeId) {
      lastNoticeId = data.notice.id;
      if (data.notice.to === 'all' || data.notice.to === session.role) {
        toast(data.notice.text);
      }
    }
    // 提示
    if (data.hint && data.hint.id !== lastHintId) {
      lastHintId = data.hint.id;
      if (data.hint.for === session.role || data.mode !== 'online') toast('已标出建议着法');
    }
    if (!data.hint) lastHintId = 0;
    // 状态切换
    if (data.status === 'playing' && lastStatus !== 'playing') {
      overShown = false;
      selection = null;
    }
    if (data.status !== 'over' && lastStatus === 'over') {
      overShown = false;
    }
    lastStatus = data.status;

    // 我方在非本地模式且未轮到 → 清掉选中
    if (selection && !canActNow()) selection = null;

    renderAll();

    // 结束弹窗
    if (data.status === 'over' && !overShown) {
      overShown = true;
      showOverModal();
    }
    // 对方申请弹窗
    if (data.pending && data.pending.by !== session.role && data.pending.id !== shownPendingId) {
      shownPendingId = data.pending.id;
      showPendingModal(data.pending);
    }
    if (!data.pending) shownPendingId = 0;
  }

  function myColor() { return seatColor(snap, session.role); }

  function canActNow() {
    if (!snap || snap.status !== 'playing') return false;
    if (snap.pending) return false;
    if (snap.ai && snap.ai.thinking) return false;
    if (snap.mode === 'local') return true;
    return snap.state.turn === myColor();
  }

  function seatName(color) {
    if (!snap) return colorLabel(color);
    if (snap.host && snap.host.color === color) return snap.host.name;
    if (snap.guest && snap.guest.color === color) return snap.guest.name;
    return colorLabel(color);
  }

  function resultHeadline() {
    const st = snap.state;
    if (st.winner) return seatName(st.winner) + ' 获胜';
    return '和棋';
  }

  // ---------- 渲染 ----------
  function renderAll() {
    renderPlayers();
    renderStatus();
    renderActions();
    renderHistory();
    renderOverlay();
    draw();
    updateClocks();
  }

  function playerCardHtml(seat, role) {
    if (!seat) return '';
    const isActive = snap.status === 'playing' && snap.state.turn === seat.color;
    const isYou = (session.mode === 'online' || session.mode === 'ai') && role === session.role;
    const online = session.mode === 'online';
    let sub = colorLabel(seat.color);
    if (online) sub += role === 'host' ? ' · 房主' : ' · 挑战者';
    else if (session.mode === 'ai' && role === 'guest') sub = colorLabel(seat.color) + ' · ' + levelLabel(snap.ai ? snap.ai.level : 'normal') + '难度';
    else if (session.mode === 'local') sub += role === 'host' ? ' · 先手' : ' · 后手';
    const dot = online ? `<span class="dot ${seat.connected ? '' : 'off'}" title="${seat.connected ? '在线' : '离线'}"></span>` : '';
    return `
      <div class="player-top">
        <div class="avatar c-${seat.color}">${colorShort(seat.color)}</div>
        <div class="player-meta">
          <div class="player-name">${escapeHtml(seat.name)}${isYou ? '<span class="you">你</span>' : ''}</div>
          <div class="player-sub">${escapeHtml(sub)} ${online ? '<span style="opacity:.5">·</span> ' + dot : ''}</div>
        </div>
      </div>
      <div class="clock" id="clock-${role}">--:--</div>
      <div class="clock-sub" id="clocksub-${role}"></div>`;
  }

  function renderPlayers() {
    const hostEl = $('pc-host');
    const guestEl = $('pc-guest');
    hostEl.innerHTML = playerCardHtml(snap.host, 'host');
    guestEl.innerHTML = snap.guest ? playerCardHtml(snap.guest, 'guest') : `
      <div class="player-top">
        <div class="avatar c-w" style="opacity:.4">?</div>
        <div class="player-meta">
          <div class="player-name">等待对手</div>
          <div class="player-sub">把链接发给对方</div>
        </div>
      </div>
      <div class="clock" style="opacity:.35">--:--</div>
      <div class="clock-sub"></div>`;
    hostEl.classList.toggle('active', snap.status === 'playing' && snap.state.turn === snap.host.color);
    if (snap.guest) guestEl.classList.toggle('active', snap.status === 'playing' && snap.state.turn === snap.guest.color);
    else guestEl.classList.remove('active');
  }

  function pendingText(type) {
    if (type === 'hint') return '对方想使用 AI 提示，同意后才会显示建议着法。';
    if (type === 'undo') return '对方想撤回上一手棋。';
    if (type === 'draw') return '对方提议和棋。';
    if (type === 'restart') return '对方想再来一局。';
    return '';
  }

  function renderStatus() {
    const st = snap.state;
    const main = $('status-main');
    const sub = $('status-sub');
    const badge = $('status-badge');
    const banner = $('pending-banner');
    main.classList.remove('check');
    banner.classList.add('hidden');

    if (snap.status === 'waiting') {
      badge.textContent = '候';
      main.textContent = '等待对方加入…';
      sub.textContent = '把邀请链接发给对方，对方打开并输入昵称即可入座。';
    } else if (snap.status === 'over') {
      badge.textContent = '终';
      main.textContent = resultHeadline();
      let reason = st.reason || '';
      if (gameId === 'go' && st.score) reason += ' · 黑 ' + st.score.b + ' 目 / 白 ' + st.score.w + ' 目（含贴目 7.5）';
      sub.textContent = reason;
    } else if (snap.ai && snap.ai.thinking) {
      badge.textContent = '思';
      main.innerHTML = 'AI 思考中<span class="thinking-dots"></span>';
      sub.textContent = '难度：' + levelLabel(snap.ai.level) + '，请稍候';
    } else if (snap.pending) {
      const mine = snap.pending.by === session.role;
      badge.textContent = mine ? '候' : '询';
      main.textContent = mine ? '等待对方确认…' : '请确认对方的申请';
      sub.textContent = pendingText(snap.pending.type);
      banner.classList.remove('hidden');
      banner.textContent = mine ? '已发出申请，对方同意后自动生效。' : '请在弹窗中点击“同意”或“拒绝”。';
    } else {
      const turn = st.turn;
      const checkTxt = st.check ? colorLabel(st.check) + '被将军！' : '';
      if (snap.mode === 'online') {
        const mine = turn === myColor();
        badge.textContent = colorShort(turn);
        main.textContent = mine ? '轮到你落子' : '等待对方落子…';
        sub.textContent = (checkTxt ? checkTxt + ' ' : '') + '当前 ' + colorLabel(turn) + '行棋';
        if (checkTxt) main.classList.add('check');
      } else if (snap.mode === 'local') {
        badge.textContent = colorShort(turn);
        main.textContent = '轮到' + colorLabel(turn) + '落子';
        sub.textContent = checkTxt || '同屏双人：同一台设备轮流落子';
        if (checkTxt) main.classList.add('check');
      } else {
        badge.textContent = colorShort(turn);
        const mine = turn === myColor();
        main.textContent = mine ? '轮到你落子' : '等待 AI 落子…';
        sub.textContent = checkTxt || (mine ? '想不出棋时可以点“提示”' : '');
        if (checkTxt) main.classList.add('check');
      }
    }
  }

  function renderActions() {
    const el = $('actions');
    const st = snap.state;
    const playing = snap.status === 'playing';
    const over = snap.status === 'over';
    const waiting = snap.status === 'waiting';
    const pending = !!snap.pending;
    const pendingByMe = snap.pending && snap.pending.by === session.role;
    const aiThinking = snap.ai && snap.ai.thinking;
    const myTurn = canActNow();
    const online = snap.mode === 'online';

    if (waiting) {
      el.innerHTML = `<button class="act-btn wide" id="act-copy">复制邀请链接</button>`;
      $('act-copy').addEventListener('click', copyInvite);
      return;
    }

    const btns = [];
    btns.push(`<button class="act-btn primary" data-act="hint" ${!myTurn || pending ? 'disabled' : ''}>✦ 提示</button>`);
    btns.push(`<button class="act-btn" data-act="undo" ${!(playing && snap.labels.length > 0 && !pending && !aiThinking && !(snap.mode === 'ai' && !myTurn)) ? 'disabled' : ''}>↶ 悔棋</button>`);
    btns.push(`<button class="act-btn" data-act="draw" ${!(playing && !pending && !aiThinking) ? 'disabled' : ''}>和 求和</button>`);
    btns.push(`<button class="act-btn warn" data-act="resign" ${!(playing && !aiThinking) ? 'disabled' : ''}>旗 认输</button>`);
    if (gameId === 'go') {
      btns.push(`<button class="act-btn wide" data-act="pass" ${!myTurn || pending ? 'disabled' : ''}>停一手（Pass）</button>`);
    }
    if (over) {
      btns.push(`<button class="act-btn wide primary" data-act="restart" ${pendingByMe ? 'disabled' : ''}>再来一局</button>`);
    }
    el.innerHTML = btns.join('');

    el.querySelectorAll('button[data-act]').forEach((b) => {
      b.addEventListener('click', () => onAction(b.getAttribute('data-act')));
    });
  }

  function renderHistory() {
    const el = $('history');
    const labels = snap.labels || [];
    if (!labels.length) {
      el.innerHTML = '<div class="history-empty">还没有落子</div>';
      lastLabelCount = 0;
      return;
    }
    el.innerHTML = labels.map((l, i) => `<li class="${i === labels.length - 1 ? 'latest' : ''}"><span class="no">${i + 1}.</span><span>${escapeHtml(l)}</span></li>`).join('');
    if (lastLabelCount !== labels.length) {
      lastLabelCount = labels.length;
      el.scrollTop = el.scrollHeight;
    }
  }

  function renderOverlay() {
    const ov = $('board-overlay');
    if (!snap) { ov.classList.add('hidden'); return; }
    if (!sseOnline) {
      ov.classList.remove('hidden');
      ov.innerHTML = `<div class="overlay-card"><h3>连接已断开</h3><p>正在自动重连，棋局不会丢失…</p></div>`;
      return;
    }
    if (snap.status === 'waiting' && snap.mode === 'online') {
      const link = location.origin + '/#/room/' + code;
      ov.classList.remove('hidden');
      ov.innerHTML = `<div class="overlay-card">
        <h3>等待对方加入</h3>
        <p>把下面的链接发给对方，对方用手机或电脑浏览器打开，输入昵称即可入座。</p>
        <div class="invite-box"><input id="invite-link" readonly value="${escapeHtml(link)}"><button id="invite-copy">复制链接</button></div>
        <p style="margin-top:10px">房间码：<b style="color:var(--gold-2);letter-spacing:2px">${escapeHtml(code)}</b>　·　你先手（${colorLabel(snap.host.color)}）</p>
      </div>`;
      $('invite-copy').addEventListener('click', copyInvite);
      const inp = $('invite-link');
      if (inp) inp.addEventListener('focus', () => inp.select());
      return;
    }
    ov.classList.add('hidden');
    ov.innerHTML = '';
  }

  // ---------- 时钟 ----------
  function updateClocks() {
    if (!snap) return;
    const c = snap.clock;
    const now = Date.now() + clockSkew;
    const st = snap.state;
    for (const role of ['host', 'guest']) {
      const seat = role === 'host' ? snap.host : snap.guest;
      const clockEl = $('clock-' + role);
      const subEl = $('clocksub-' + role);
      if (!clockEl || !seat) continue;
      const color = seat.color;
      const active = snap.status === 'playing' && st.turn === color;
      const rem = c.remaining[color] != null ? c.remaining[color] : 0;
      const elapsed = active ? Math.max(0, now - c.turnStart) : 0;
      let mainText, subText, low = false;
      if (c.kind === 'byo') {
        const periods = (c.periods && c.periods[color] != null) ? c.periods[color] : 0;
        if (rem > 0) {
          const left = Math.max(0, rem - elapsed);
          mainText = fmtClock(left);
          subText = '读秒 ' + periods + ' 次 · 每步 30 秒';
          low = active && left <= 30000;
        } else if (active) {
          const left = Math.max(0, c.periodMs - elapsed);
          mainText = Math.ceil(left / 1000) + 's';
          subText = '读秒中 · 剩余 ' + periods + ' 次';
          low = left <= 10000;
        } else {
          mainText = fmtClock(c.periodMs);
          subText = '读秒 ' + periods + ' 次 · 每步 30 秒';
        }
      } else {
        const left = Math.max(0, rem - elapsed);
        mainText = fmtClock(left);
        subText = '每步 +' + Math.round(c.inc / 1000) + ' 秒';
        low = active && left <= 30000;
      }
      clockEl.textContent = mainText;
      clockEl.classList.toggle('low', low);
      subEl.textContent = subText;
    }
  }

  // ---------- 绘制与交互 ----------
  function uiPayload() {
    let targets = [];
    if (snap && selection) {
      const legal = snap.legal || [];
      const seen = {};
      if (gameId === 'draughts') {
        const prefix = selection.path || [];
        for (const m of legal) {
          if (m.from[0] !== selection.from[0] || m.from[1] !== selection.from[1]) continue;
          if (m.path.length <= prefix.length) continue;
          let ok = true;
          for (let i = 0; i < prefix.length; i++) {
            if (m.path[i][0] !== prefix[i][0] || m.path[i][1] !== prefix[i][1]) { ok = false; break; }
          }
          if (!ok) continue;
          const nxt = m.path[prefix.length];
          const k = nxt[0] + ',' + nxt[1];
          if (!seen[k]) { seen[k] = true; targets.push({ r: nxt[0], c: nxt[1] }); }
        }
      } else {
        for (const m of legal) {
          if (m.from[0] !== selection.from[0] || m.from[1] !== selection.from[1]) continue;
          const k = m.to[0] + ',' + m.to[1];
          if (seen[k]) continue;
          seen[k] = true;
          const occupied = !!snap.state.board[m.to[0]][m.to[1]];
          targets.push({ r: m.to[0], c: m.to[1], capture: occupied || !!m.enPassant });
        }
      }
    }
    return {
      selected: selection,
      targets,
      hintMove: snap && snap.hint ? snap.hint.move : null,
      hover,
    };
  }

  function draw() {
    if (!snap) return;
    layout = drawBoard(canvas, snap, uiPayload());
  }

  function scheduleDraw() {
    if (rafPending) return;
    rafPending = true;
    requestAnimationFrame(() => { rafPending = false; if (!disposed) draw(); });
  }

  function eventCoord(e) {
    if (!layout) return null;
    const rect = canvas.getBoundingClientRect();
    const px = (e.clientX - rect.left) * (layout.W / rect.width);
    const py = (e.clientY - rect.top) * (layout.H / rect.height);
    return pointToCoord(gameId, layout, px, py);
  }

  canvas.addEventListener('click', (e) => {
    if (!snap || !layout) return;
    const p = eventCoord(e);
    if (!p) return;
    const { r, c } = p;
    if (!canActNow()) {
      if (snap.status === 'waiting') return;
      if (snap.status === 'over') return;
      if (snap.ai && snap.ai.thinking) return;
      if (snap.mode !== 'local') toast('还没轮到你', 'err');
      return;
    }
    const st = snap.state;
    if (gameId === 'gomoku') {
      if (st.board[r][c] !== 0) return;
      sendMove({ x: c, y: r });
    } else if (gameId === 'go') {
      if (st.board[r][c] !== 0) return;
      if (st.ko && st.ko[0] === c && st.ko[1] === r) { toast('打劫：这里暂时不能落子', 'err'); return; }
      sendMove({ x: c, y: r });
    } else if (gameId === 'draughts') {
      const legal = snap.legal || [];
      if (selection) {
        const cand = (selection.path || []).concat([[r, c]]);
        const matches = legal.filter((m) => {
          if (m.from[0] !== selection.from[0] || m.from[1] !== selection.from[1]) return false;
          if (m.path.length < cand.length) return false;
          for (let i = 0; i < cand.length; i++) {
            if (m.path[i][0] !== cand[i][0] || m.path[i][1] !== cand[i][1]) return false;
          }
          return true;
        });
        if (matches.length) {
          const complete = matches.find((m) => m.path.length === cand.length);
          if (complete) {
            selection = null;
            sendMove({ from: complete.from, path: complete.path });
          } else {
            selection = { from: selection.from, path: cand };
            draw();
          }
          return;
        }
      }
      const fromMoves = legal.filter((m) => m.from[0] === r && m.from[1] === c);
      if (fromMoves.length) {
        if (selection && selection.from[0] === r && selection.from[1] === c && selection.path.length === 0) {
          selection = null;
        } else {
          selection = { from: [r, c], path: [] };
        }
        draw();
      } else {
        selection = null;
        draw();
      }
    } else {
      // 象棋 / 国际象棋
      const legal = snap.legal || [];
      if (selection) {
        const matches = legal.filter((m) => m.from[0] === selection.from[0] && m.from[1] === selection.from[1] && m.to[0] === r && m.to[1] === c);
        if (matches.length) {
          if (matches.length > 1 && matches[0].promotion) {
            openPromotion(matches);
          } else {
            selection = null;
            sendMove({ from: matches[0].from, to: matches[0].to });
          }
          return;
        }
        if (selection.from[0] === r && selection.from[1] === c) {
          selection = null;
          draw();
          return;
        }
      }
      const fromMoves = legal.filter((m) => m.from[0] === r && m.from[1] === c);
      if (fromMoves.length) {
        selection = { from: [r, c] };
        draw();
      } else {
        selection = null;
        draw();
      }
    }
  });

  canvas.addEventListener('mousemove', (e) => {
    if (!snap || (gameId !== 'gomoku' && gameId !== 'go')) return;
    if (!canActNow()) { if (hover) { hover = null; scheduleDraw(); } return; }
    const p = eventCoord(e);
    if (!p || snap.state.board[p.r][p.c] !== 0) {
      if (hover) { hover = null; scheduleDraw(); }
      return;
    }
    const color = snap.mode === 'local' ? (snap.state.turn === 'b' ? 'b' : 'w') : myColor();
    if (!hover || hover.r !== p.r || hover.c !== p.c || hover.color !== color) {
      hover = { r: p.r, c: p.c, color };
      scheduleDraw();
    }
  });
  canvas.addEventListener('mouseleave', () => {
    if (hover) { hover = null; scheduleDraw(); }
  });

  function openPromotion(matches) {
    const names = { Q: '后', R: '车', B: '象', N: '马' };
    const modal = openModal(`
      <div class="modal-card narrow">
        <button class="modal-close">×</button>
        <div class="modal-eyebrow">国际象棋 · 升变</div>
        <h3 class="modal-title">兵到底线，选一个棋子</h3>
        <div class="seg" style="grid-template-columns:repeat(4,1fr)" id="promo-seg">
          ${['Q', 'R', 'B', 'N'].map((p) => `<button data-p="${p}">${names[p]}</button>`).join('')}
        </div>
      </div>`);
    modal.querySelectorAll('[data-p]').forEach((b) => {
      b.addEventListener('click', () => {
        const m = matches.find((x) => x.promotion === b.getAttribute('data-p')) || matches[0];
        closeModal();
        selection = null;
        sendMove({ from: m.from, to: m.to, promotion: m.promotion });
      });
    });
  }

  // ---------- 动作 ----------
  async function doAction(action) {
    const res = await api('/api/rooms/' + encodeURIComponent(code) + '/action', { token: session.token, action });
    if (!res || !res.ok) toast((res && res.error) || '操作失败', 'err');
    return res;
  }

  async function sendMove(move) {
    if (!canActNow()) return;
    const res = await doAction({ type: 'move', move });
    if (!res || !res.ok) { selection = null; draw(); }
  }

  function onAction(act) {
    if (act === 'hint') {
      if (snap.mode === 'online') doAction({ type: 'hint-request' });
      else doAction({ type: 'hint' });
    } else if (act === 'undo') {
      if (snap.mode === 'online') doAction({ type: 'undo-request' });
      else doAction({ type: 'undo' });
    } else if (act === 'draw') {
      if (snap.mode === 'online') doAction({ type: 'draw-request' });
      else {
        confirmDialog({
          eyebrow: '求和', title: '确定提议和棋？', desc: '本局将直接判为和棋。', okText: '确定和棋',
          onOk: () => doAction({ type: 'draw' }),
        });
      }
    } else if (act === 'resign') {
      const who = snap.mode === 'local' ? colorLabel(snap.state.turn) : '你';
      confirmDialog({
        eyebrow: '认输', title: '确定认输吗？', desc: who + '认输后本局立即结束，对方获胜。', okText: '确定认输',
        onOk: () => {
          if (snap.mode === 'local') doAction({ type: 'resign', color: snap.state.turn });
          else doAction({ type: 'resign' });
        },
      });
    } else if (act === 'pass') {
      sendMove({ pass: true });
    } else if (act === 'restart') {
      if (snap.mode === 'online') {
        doAction({ type: 'restart-request' }).then((r) => { if (r && r.ok) toast('已发出“再来一局”邀请，等待对方同意'); });
      } else {
        doAction({ type: 'restart' });
      }
    }
  }

  function showOverModal() {
    const st = snap.state;
    const win = !!st.winner;
    let extra = '';
    if (gameId === 'go' && st.score) {
      extra = `黑 ${st.score.b} 目 · 白 ${st.score.w} 目（白含贴目 7.5）`;
    }
    const modal = openModal(`
      <div class="modal-card narrow" style="text-align:center">
        <div class="modal-eyebrow" style="letter-spacing:4px">${escapeHtml(g.name)} · 对局结束</div>
        <div style="width:64px;height:64px;border-radius:16px;background:linear-gradient(145deg,#cf5444,#b23a2e);color:#fff;font-family:var(--font-display);font-size:36px;display:flex;align-items:center;justify-content:center;margin:14px auto 6px;transform:rotate(-4deg);box-shadow:0 10px 24px rgba(178,58,46,.35)">${win ? '胜' : '和'}</div>
        <h3 class="modal-title" style="font-size:32px">${escapeHtml(resultHeadline())}</h3>
        <p class="modal-desc">${escapeHtml(st.reason || '')}${extra ? '<br>' + escapeHtml(extra) : ''}</p>
        <div class="modal-actions" style="flex-direction:column">
          <button class="btn btn-primary btn-block" data-act="again">再来一局</button>
          <button class="btn btn-outline btn-block" data-act="close">看看棋盘</button>
          <button class="btn btn-outline btn-block" data-act="home">返回大厅</button>
        </div>
      </div>`, { dismissable: false });
    modal.querySelector('[data-act="again"]').addEventListener('click', async () => {
      if (snap.mode === 'online') {
        const r = await doAction({ type: 'restart-request' });
        if (r && r.ok) { closeModal(); toast('已发出“再来一局”邀请，等待对方同意'); }
      } else {
        closeModal();
        doAction({ type: 'restart' });
      }
    });
    modal.querySelector('[data-act="close"]').addEventListener('click', closeModal);
    modal.querySelector('[data-act="home"]').addEventListener('click', () => { closeModal(); navigate('#/'); });
  }

  function showPendingModal(pending) {
    const titles = { hint: '对方申请使用 AI 提示', undo: '对方请求悔棋', draw: '对方提议和棋', restart: '对方想再来一局' };
    const okTexts = { hint: '同意', undo: '同意悔棋', draw: '同意和棋', restart: '同意重开' };
    const descs = {
      hint: '同意后，系统会为对方计算下一步建议着法并在棋盘上标出；只提示，不会自动落子。',
      undo: '同意后将撤回上一手棋，回合回到落子前。',
      draw: '同意后本局判为和棋，双方不再继续。',
      restart: '同意后棋盘重置，双方重新开始一局。',
    };
    const modal = openModal(`
      <div class="modal-card narrow">
        <div class="modal-eyebrow">对方申请</div>
        <h3 class="modal-title">${titles[pending.type] || '对方请求'}</h3>
        <p class="modal-desc">${descs[pending.type] || ''}</p>
        <div class="modal-actions">
          <button class="btn btn-outline" data-act="reject">拒绝</button>
          <button class="btn btn-primary" data-act="accept">${okTexts[pending.type] || '同意'}</button>
        </div>
      </div>`, { dismissable: false });
    const respond = async (accept) => {
      closeModal();
      const res = await doAction({ type: pending.type + '-response', accept });
      if (!res || !res.ok) toast((res && res.error) || '操作失败', 'err');
    };
    modal.querySelector('[data-act="reject"]').addEventListener('click', () => respond(false));
    modal.querySelector('[data-act="accept"]').addEventListener('click', () => respond(true));
  }

  // ---------- 尺寸与计时器 ----------
  const ro = new ResizeObserver(() => scheduleDraw());
  ro.observe(wrap);
  window.addEventListener('resize', scheduleDraw);
  const clockTimer = setInterval(() => { if (!disposed) updateClocks(); }, 100);

  function cleanup() {
    disposed = true;
    clearInterval(clockTimer);
    if (sse) sse.close();
    ro.disconnect();
    window.removeEventListener('resize', scheduleDraw);
  }
  return cleanup;
}
