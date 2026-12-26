import { GAMES, colorLabel, colorShort, modeLabel, levelLabel } from './games.js';
import { api, openStream, loadSession, saveSession } from './net.js';
import { drawBoard, pointToCoord } from './render.js';
import { toast, openModal, closeModal, confirmDialog, escapeHtml } from './ui.js';
import { openInviteDialog } from './share.js';
import { mountMusic, playBell } from './music.js';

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

// 吃子记录相关：能产生吃子的棋种、棋子到字符的映射
const CAPTURE_GAMES = ['xiangqi', 'chess', 'draughts', 'go', 'doushouqi', 'junqi'];
const JQ_CHAR = { S: '司', J: '军', Z: '师', L: '旅', T: '团', Y: '营', N: '连', P: '排', G: '工', B: '炸', D: '雷', Q: '旗' };
const DS_CHAR = { 1: '鼠', 2: '猫', 3: '狗', 4: '狼', 5: '豹', 6: '虎', 7: '狮', 8: '象' };
const XQ_CHAR = { K: ['帅', '将'], A: ['仕', '士'], B: ['相', '象'], N: ['马', '马'], R: ['车', '车'], C: ['炮', '炮'], P: ['兵', '卒'] };
const CHESS_CHAR = { K: '♚', Q: '♛', R: '♜', B: '♝', N: '♞', P: '♟' };

export function mountGame(root, code, navigate) {
  const session = loadSession(code);
  if (!session) return renderJoin(root, code, navigate);
  return startRoom(root, code, session, navigate);
}

// ================= 加入房间页 =================
function renderJoin(root, code, navigate) {
  document.title = '加入对局 · 棋子世界';
  root.innerHTML = `<div class="center-page"><div class="join-card"><p style="font-family:var(--font-sans);color:var(--muted);font-size:13px">正在进入房间…</p></div></div>`;
  let disposed = false;
  (async () => {
    const info = await api('/api/rooms/' + encodeURIComponent(code) + '/info', undefined, 'GET');
    if (disposed) return;
    if (!info || !info.ok) {
      root.innerHTML = `<div class="center-page"><div class="join-card">
        <div class="modal-eyebrow">房间不可用</div>
        <h2>未找到该房间</h2>
        <p class="join-meta">房间码 <b>${escapeHtml(code)}</b> 可能已过期或输入有误，请向房主确认后重试。</p>
        <div class="modal-actions"><button class="btn btn-primary" id="join-back">返回首页</button></div>
      </div></div>`;
      root.querySelector('#join-back').addEventListener('click', () => navigate('#/'));
      return;
    }
    const g = GAMES[info.game] || { name: info.gameName };
    if (!info.canJoin) {
      root.innerHTML = `<div class="center-page"><div class="join-card">
        <div class="modal-eyebrow">${escapeHtml(g.name || '房间')} · 房间状态</div>
        <h2>房间已开局</h2>
        <p class="join-meta">房主：<b>${escapeHtml(info.hostName)}</b></p>
        <p class="join-meta">该房间已开始对局或人数已满，可返回首页创建新的房间。</p>
        <div class="modal-actions"><button class="btn btn-primary" id="join-back">返回首页</button></div>
      </div></div>`;
      root.querySelector('#join-back').addEventListener('click', () => navigate('#/'));
      return;
    }
    root.innerHTML = `<div class="center-page"><div class="join-card">
      <div class="modal-eyebrow">对局邀请</div>
      <h2>加入「${escapeHtml(g.name)}」对局</h2>
      <p class="join-meta">房主 <b>${escapeHtml(info.hostName)}</b> 邀请你加入对局，你执后手（${colorLabel(GAMES[info.game] ? GAMES[info.game].second : '')}）。</p>
      <div class="field-label">你的昵称</div>
      <input class="text-input" id="join-name" maxlength="12" placeholder="输入昵称">
      <div class="modal-actions">
        <button class="btn btn-outline" id="join-cancel">返回首页</button>
        <button class="btn btn-primary" id="join-ok">加入对局</button>
      </div>
    </div></div>`;
    const input = root.querySelector('#join-name');
    setTimeout(() => input.focus(), 50);
    root.querySelector('#join-cancel').addEventListener('click', () => navigate('#/'));
    const doJoin = async () => {
      const name = (input.value || '').trim() || '访客';
      const btn = root.querySelector('#join-ok');
      btn.disabled = true;
      btn.textContent = '正在加入…';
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
  // 棋盘上下翻转：有方向性的棋种（象棋 / 国际象棋 / 跳棋）可用，后手方默认翻转
  const FLIPPABLE = gameId === 'xiangqi' || gameId === 'chess' || gameId === 'draughts';
  let flipped = false;
  let flipTouched = false;

  root.innerHTML = `
  <div class="game-shell">
    <div class="net-banner hidden" id="net-banner">网络有点慢，正在自动重连…</div>
    <div class="game-top">
      <div class="game-top-inner">
        <div style="display:flex;align-items:center;gap:10px;min-width:0">
          <button class="back-btn" id="btn-back">← 首页</button>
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
      <div class="left-col" id="left-col">
        <div class="players">
          <div class="player-card" id="pc-host"></div>
          <div class="vs-mark">弈</div>
          <div class="player-card" id="pc-guest"></div>
        </div>
        <div class="board-bar">
          <span class="board-bar-label">棋盘大小</span>
          <button type="button" class="size-btn" id="board-minus" aria-label="缩小棋盘">−</button>
          <input type="range" id="board-range" min="280" max="760" step="20" value="600" aria-label="调整棋盘大小">
          <button type="button" class="size-btn" id="board-plus" aria-label="放大棋盘">＋</button>
          <button type="button" class="size-btn reset" id="board-reset">默认</button>
          ${FLIPPABLE ? '<button type="button" class="size-btn flip" id="board-flip" title="上下翻转棋盘">⇅ 翻转</button>' : ''}
        </div>
        <div class="board-wrap ${gameId === 'xiangqi' ? 'xiangqi' : ''}" id="board-wrap">
          <canvas class="board-canvas" id="board"></canvas>
          <div class="check-banner hidden" id="check-banner" role="alert" aria-live="assertive">
            <div class="check-slash" aria-hidden="true"></div>
            <div class="check-word" aria-hidden="true">
              <span class="cw cw1">将</span><span class="cw cw2">军</span>
            </div>
            <div class="check-seal" aria-hidden="true">CHECK</div>
            <div class="check-sub" id="check-sub"></div>
          </div>
          <div class="board-overlay hidden" id="board-overlay"></div>
        </div>
      </div>
      <aside class="right-col">
        <div class="panel-card status-card">
          <div class="status-badge" id="status-badge">弈</div>
          <div style="flex:1;min-width:0">
            <div class="status-main" id="status-main">连接中…</div>
            <div class="status-sub" id="status-sub"></div>
            <div class="status-sub step-clock" id="step-clock"></div>
            <div class="pending-banner hidden" id="pending-banner"></div>
          </div>
        </div>
        <div class="panel-card">
          <div class="panel-title">对局操作</div>
          <div class="actions-grid" id="actions"></div>
          <button type="button" class="rules-open" id="rules-open">📖 查看游戏规则</button>
        </div>
        ${CAPTURE_GAMES.includes(gameId) ? `
        <div class="panel-card captures-card" id="captures-card">
          <div class="panel-title captures-title">
            <span>吃子记录</span>
            <span class="cap-total" id="cap-total"></span>
          </div>
          <div class="cap-row">
            <div class="cap-head"><i class="cap-dot mine"></i><span id="cap-label-mine">我方被吃</span><span class="cap-latest hidden" id="cap-latest-mine"></span><span class="cap-num" id="cap-num-mine"></span></div>
            <div class="cap-pieces" id="cap-mine"></div>
          </div>
          <div class="cap-row">
            <div class="cap-head"><i class="cap-dot opp"></i><span id="cap-label-opp">对方被吃</span><span class="cap-latest hidden" id="cap-latest-opp"></span><span class="cap-num" id="cap-num-opp"></span></div>
            <div class="cap-pieces" id="cap-opp"></div>
          </div>
        </div>` : ''}
        ${(session.mode || 'online') === 'online' ? `
        <div class="panel-card chat-card" id="chat-card">
          <div class="panel-title chat-title"><span>对局聊天</span><span class="chat-unread hidden" id="chat-unread"></span></div>
          <div class="chat-list" id="chat-list"><div class="chat-empty">还没有消息，打个招呼吧</div></div>
          <div class="chat-quick" id="chat-quick">
            <button type="button" data-q="你好，开始吧！">你好</button>
            <button type="button" data-q="好棋！">好棋</button>
            <button type="button" data-q="该你啦～">该你啦</button>
            <button type="button" data-q="谢谢指教">谢谢指教</button>
            <button type="button" data-q="再来一局？">再来一局</button>
          </div>
          <div class="chat-input-row">
            <input class="text-input chat-input" id="chat-input" maxlength="60" placeholder="说点什么…" autocomplete="off" enterkeyhint="send">
            <button class="mini-btn solid" id="chat-send" type="button">发送</button>
          </div>
        </div>` : ''}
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
  const leftCol = $('left-col');
  const musicBox = mountMusic(root);

  // 棋盘大小：滑块 / 加减按钮调整，记忆到本地
  const DEFAULT_BOARD = gameId === 'xiangqi' ? 540 : (gameId === 'doushouqi' ? 500 : (gameId === 'junqi' ? 440 : (gameId === 'tictactoe' ? 480 : (gameId === 'ninemens' ? 540 : 600))));
  let boardSize = DEFAULT_BOARD;
  try {
    const saved = parseInt(localStorage.getItem('qz_board_size') || '', 10);
    if (saved >= 280 && saved <= 760) boardSize = saved;
  } catch (e) {}
  const boardRange = $('board-range');
  function applyBoardSize(v, persist) {
    boardSize = Math.max(280, Math.min(760, Math.round(v / 20) * 20));
    leftCol.style.setProperty('--board-w', boardSize + 'px');
    if (boardRange) boardRange.value = String(boardSize);
    if (persist) { try { localStorage.setItem('qz_board_size', String(boardSize)); } catch (e) {} }
    scheduleDraw();
  }
  if (boardRange) {
    boardRange.value = String(boardSize);
    boardRange.addEventListener('input', () => applyBoardSize(parseInt(boardRange.value, 10), true));
  }
  $('board-minus').addEventListener('click', () => applyBoardSize(boardSize - 40, true));
  $('board-plus').addEventListener('click', () => applyBoardSize(boardSize + 40, true));
  $('board-reset').addEventListener('click', () => applyBoardSize(DEFAULT_BOARD, true));
  applyBoardSize(boardSize, false);

  // ---------- 对局聊天（仅联网对局） ----------
  let chatUi = null;
  if ((session.mode || 'online') === 'online') {
    const listEl = $('chat-list');
    const inputEl = $('chat-input');
    const sendEl = $('chat-send');
    const unreadEl = $('chat-unread');
    let lastChatId = 0, chatReady = false, unread = 0, sending = false;
    const clearUnread = () => {
      if (!unread) return;
      unread = 0;
      unreadEl.classList.add('hidden');
      unreadEl.textContent = '';
    };
    async function sendChat(text) {
      text = String(text || '').replace(/\s+/g, ' ').trim();
      if (!text || sending) return;
      sending = true;
      sendEl.disabled = true;
      const res = await api('/api/rooms/' + encodeURIComponent(code) + '/action', { token: session.token, action: { type: 'chat', text } });
      sending = false;
      sendEl.disabled = false;
      if (res && res.ok) {
        inputEl.value = '';
        clearUnread();
      } else {
        toast((res && res.error) || '消息没发出去，再试一次', 'err');
      }
    }
    inputEl.addEventListener('keydown', (e) => {
      if (e.key === 'Enter' && !e.isComposing) { e.preventDefault(); sendChat(inputEl.value); }
    });
    inputEl.addEventListener('focus', clearUnread);
    sendEl.addEventListener('click', () => sendChat(inputEl.value));
    $('chat-quick').querySelectorAll('button').forEach((b) => {
      b.addEventListener('click', () => sendChat(b.getAttribute('data-q')));
    });
    chatUi = {
      render() {
        if (!snap) return;
        const msgs = snap.chat || [];
        const lastId = msgs.length ? msgs[msgs.length - 1].id : 0;
        if (chatReady && lastId === lastChatId) return;
        if (chatReady && lastId > lastChatId) {
          const fresh = msgs.filter((m) => m.id > lastChatId && m.role !== session.role);
          if (fresh.length && document.activeElement !== inputEl) {
            unread += fresh.length;
            unreadEl.textContent = unread + ' 条新消息';
            unreadEl.classList.remove('hidden');
          }
        }
        chatReady = true;
        if (lastId > lastChatId) lastChatId = lastId;
        listEl.innerHTML = msgs.length
          ? msgs.map((m) => {
              const mine = m.role === session.role;
              return `<div class="chat-msg${mine ? ' mine' : ''}"><span class="chat-who">${escapeHtml(mine ? '我' : (m.name || '对方'))}</span><span class="chat-bubble">${escapeHtml(m.text)}</span></div>`;
            }).join('')
          : '<div class="chat-empty">还没有消息，打个招呼吧</div>';
        listEl.scrollTop = listEl.scrollHeight;
      },
    };
  }

  // 翻转棋盘：手动切换；进入联网 / 人机对局时若执后手，默认把己方棋摆在下方
  const flipBtn = $('board-flip');
  function updateFlipBtn() {
    if (!flipBtn) return;
    flipBtn.classList.toggle('on', flipped);
    flipBtn.setAttribute('aria-pressed', flipped ? 'true' : 'false');
  }
  if (flipBtn) {
    flipBtn.addEventListener('click', () => {
      flipped = !flipped;
      flipTouched = true;
      updateFlipBtn();
      scheduleDraw();
    });
    updateFlipBtn();
  }
  function applyDefaultFlip() {
    if (!FLIPPABLE || flipTouched || !snap || snap.mode === 'local') return;
    const first = (GAMES[gameId] || {}).first;
    const mine = myColor();
    const want = !!mine && mine !== first;
    if (want !== flipped) {
      flipped = want;
      updateFlipBtn();
      scheduleDraw();
    }
  }

  $('btn-back').addEventListener('click', () => navigate('#/'));
  $('rules-open').addEventListener('click', openRules);
  $('g-mode').textContent = modeLabel(session.mode || 'online') + (session.mode === 'ai' && snap && snap.ai ? ' · ' + levelLabel(snap.ai.level) : '');

  // 顶部右侧：房间码 + 邀请对局（公网地址默认不展示，只在弹窗里给出）
  const topRight = $('top-right');
  if ((session.mode || 'online') === 'online') {
    topRight.innerHTML = `<button class="mini-btn" id="btn-rules">查看规则</button><span class="room-code">房间码 <b>${escapeHtml(code)}</b></span><button class="mini-btn solid" id="btn-invite">邀请对局</button>`;
    $('btn-invite').addEventListener('click', openInvite);
  } else {
    topRight.innerHTML = `<button class="mini-btn" id="btn-rules">查看规则</button>`;
  }
  $('btn-rules').addEventListener('click', openRules);

  function openRules() {
    const items = String(g.rules || '').split(/[；;]/).map((t) => t.trim()).filter(Boolean);
    const modal = openModal(`
      <div class="modal-card rules-modal">
        <button class="modal-close" aria-label="关闭">×</button>
        <div class="modal-eyebrow">${escapeHtml(g.en || '')} · 游戏规则</div>
        <h3 class="modal-title">${escapeHtml(g.name)}</h3>
        <p class="modal-desc">${escapeHtml(g.desc || '')}</p>
        <div class="rules-tags">${(g.tags || []).map((t) => `<span class="tag">${escapeHtml(t)}</span>`).join('')}</div>
        <ol class="rules-list">${items.map((t) => `<li>${escapeHtml(t)}</li>`).join('')}</ol>
        <div class="modal-actions" style="margin-top:14px"><button class="btn btn-primary" data-act="ok">知道了</button></div>
      </div>`);
    modal.querySelector('[data-act="ok"]').addEventListener('click', closeModal);
  }

  function openInvite() {
    openInviteDialog({ code });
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

  sse = openStream(code, session.token, (data) => handleSnapshot(data), (online) => {
    sseOnline = online;
    renderOverlay();
  });

  // ---------- 快照处理 ----------
  function handleSnapshot(data) {
    if (disposed || !data || !data.state) return;
    if (snap && typeof data.version === 'number' && data.version === snap.version) {
      clockSkew = data.clock.serverNow - Date.now();
      return;
    }
    snap = data;
    clockSkew = data.clock.serverNow - Date.now();
    applyDefaultFlip();
    if (data.mode === 'ai' && data.ai) {
      $('g-mode').textContent = '人机对战 · ' + levelLabel(data.ai.level);
    }
    // 通知
    if (data.notice && data.notice.id > lastNoticeId) {
      lastNoticeId = data.notice.id;
      if (data.notice.to === 'all' || data.notice.to === session.role) {
        if (data.notice.warn) showLongCheckWarn(data.notice.text);
        else if (data.notice.kind === 'urge') { playBell(); toast(data.notice.text); }
        else toast(data.notice.text);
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
    renderCaptures();
    if (chatUi) chatUi.render();
    renderCheckBanner();
    renderOverlay();
    draw();
    updateClocks();
  }

  // ---------- 吃子记录：我方 / 对方分栏，上一步被吃的子高亮 ----------
  function capturePieceHtml(c) {
    const latest = c.ply === snap.ply;
    let cls = 'cap-piece';
    let body = '';
    if (gameId === 'xiangqi') {
      const col = c.piece.charAt(0);
      const pair = XQ_CHAR[c.piece.charAt(1)] || ['?', '?'];
      cls += ' xq ' + (col === 'r' ? 'xq-red' : 'xq-dark');
      body = pair[col === 'r' ? 0 : 1];
    } else if (gameId === 'chess') {
      const col = c.piece.charAt(0);
      cls += ' ch ' + (col === 'w' ? 'ch-light' : 'ch-dark');
      body = CHESS_CHAR[c.piece.charAt(1)] || '?';
    } else if (gameId === 'draughts') {
      const king = c.piece === c.piece.toUpperCase();
      cls += ' dr ' + (c.color === 'b' ? 'dr-dark' : 'dr-light') + (king ? ' dr-king' : '');
      body = king ? '♛' : '';
    } else if (gameId === 'doushouqi') {
      const col = c.piece.charAt(0);
      cls += ' ds ' + (col === 'r' ? 'ds-red' : 'ds-dark');
      body = DS_CHAR[parseInt(c.piece.charAt(1), 10)] || '?';
    } else if (gameId === 'go') {
      cls += ' go ' + (c.color === 'b' ? 'go-black' : 'go-white');
    } else if (gameId === 'junqi') {
      const col = c.piece.charAt(0);
      cls += ' ds ' + (col === 'r' ? 'ds-red' : 'ds-dark');
      body = JQ_CHAR[c.piece.charAt(1)] || '?';
    }
    if (latest) cls += ' latest';
    return `<span class="${cls}">${body}</span>`;
  }

  function capturesHtml(list) {
    if (!list.length) return '<span class="cap-empty">暂无</span>';
    if (gameId === 'go') {
      // 围棋提子一次可能很多，按「非最新 / 最新」汇总成圆子 + 数量
      const fresh = list.filter((c) => c.ply === snap.ply);
      const rest = list.filter((c) => c.ply !== snap.ply);
      const dot = (c, extra) => `<span class="cap-piece go ${c.color === 'b' ? 'go-black' : 'go-white'}${extra}"></span>`;
      let html = '';
      if (rest.length) html += `${dot(rest[0], '')}<span class="cap-mult">×${rest.length}</span>`;
      if (fresh.length) html += `${dot(fresh[0], ' latest')}<span class="cap-mult latest">×${fresh.length}<em>最新</em></span>`;
      return html;
    }
    return list.map(capturePieceHtml).join('');
  }

  function renderCaptures() {
    if (!CAPTURE_GAMES.includes(gameId)) return;
    const mine = myColor();
    const g = GAMES[gameId] || {};
    const other = mine === g.first ? g.second : g.first;
    const all = snap.captures || [];
    const mineList = all.filter((c) => c.color === mine);
    const oppList = all.filter((c) => c.color !== mine);
    const localMode = snap.mode === 'local';
    const lmine = $('cap-label-mine');
    const lopp = $('cap-label-opp');
    if (lmine) lmine.textContent = localMode ? colorLabel(mine) + '被吃' : '我方被吃';
    if (lopp) lopp.textContent = localMode ? colorLabel(other) + '被吃' : '对方被吃';
    const fill = (key, list) => {
      const box = $('cap-' + key);
      if (box) box.innerHTML = capturesHtml(list);
      const num = $('cap-num-' + key);
      if (num) num.textContent = list.length ? list.length + ' 枚' : '';
      const badge = $('cap-latest-' + key);
      const fresh = list.filter((c) => c.ply === snap.ply).length;
      if (badge) {
        badge.textContent = fresh ? '上一步 +' + fresh : '';
        badge.classList.toggle('hidden', !fresh);
      }
    };
    fill('mine', mineList);
    fill('opp', oppList);
    const total = $('cap-total');
    if (total) total.textContent = all.length ? '共 ' + all.length + ' 枚' : '';
  }

  // ---------- 棋盘正中的「将军」大字提示 ----------
  // 只在「刚被将军」时闪现 1 秒；同一局面不重复弹，退将后重置
  const CHECK_BANNER_MS = 1000;
  let lastCheckKey = '';
  let checkShownKey = '';
  let checkTimer = 0;
  function hideCheckBannerDone(key) {
    const el = $('check-banner');
    if (!el) return;
    el.classList.remove('pop');
    el.classList.add('hidden');
    wrap.classList.remove('check-shake');
    checkShownKey = key;
  }
  function renderCheckBanner() {
    const el = $('check-banner');
    if (!el) return;
    const st = snap.state;
    const on = snap.status === 'playing' && !!st.check;
    if (!on) {
      // 退将 / 对局结束：清空状态，下一次将军可再次弹出
      lastCheckKey = '';
      checkShownKey = '';
      clearTimeout(checkTimer);
      checkTimer = 0;
      el.classList.remove('pop');
      el.classList.add('hidden');
      wrap.classList.remove('check-shake');
      return;
    }
    const key = st.check + ':' + st.turn + ':' + st.count;
    if (key === lastCheckKey || key === checkShownKey) return;
    lastCheckKey = key;
    // 字号跟着棋盘宽度走：约每字 26% 棋盘宽
    const w = canvas.clientWidth || wrap.clientWidth;
    el.style.setProperty('--check-size', Math.max(56, Math.round(w * 0.26)) + 'px');
    $('check-sub').textContent = colorLabel(st.check) + '被将 · 请应将';
    el.classList.remove('pop');
    el.classList.remove('hidden');
    wrap.classList.remove('check-shake');
    void el.offsetWidth;
    el.classList.add('pop');
    wrap.classList.add('check-shake');
    clearTimeout(checkTimer);
    checkTimer = setTimeout(() => {
      checkTimer = 0;
      lastCheckKey = '';
      hideCheckBannerDone(key);
    }, CHECK_BANNER_MS);
  }

  function showLongCheckWarn(text) {
    playBell();
    const m = openModal(`
      <div class="modal-card narrow warn-card">
        <div class="modal-eyebrow">裁判警告</div>
        <h3 class="modal-title">长将警告</h3>
        <p class="modal-desc">${escapeHtml(text)}</p>
        <div class="modal-actions"><button class="btn btn-primary" data-act="ok">我知道了，变着</button></div>
      </div>`);
    const btn = m.querySelector('[data-act="ok"]');
    if (btn) btn.addEventListener('click', closeModal);
  }

  function playerCardHtml(seat, role) {
    if (!seat) return '';
    const isActive = snap.status === 'playing' && snap.state.turn === seat.color;
    const isYou = (session.mode === 'online' || session.mode === 'ai') && role === session.role;
    const online = session.mode === 'online';
    let sub = colorLabel(seat.color);
    if (online) sub += role === 'host' ? ' · 房主' : ' · 访客';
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
          <div class="player-name">等待加入</div>
          <div class="player-sub">点击「邀请对局」分享</div>
        </div>
      </div>
      <div class="clock" style="opacity:.35">--:--</div>
      <div class="clock-sub"></div>`;
    hostEl.classList.toggle('active', snap.status === 'playing' && snap.state.turn === snap.host.color);
    if (snap.guest) guestEl.classList.toggle('active', snap.status === 'playing' && snap.state.turn === snap.guest.color);
    else guestEl.classList.remove('active');
  }

  function pendingText(type) {
    if (type === 'hint') return '对方请求使用 AI 提示，同意后将显示建议着法。';
    if (type === 'undo') return '对方希望撤回上一手棋。';
    if (type === 'draw') return '对方提议和棋。';
    if (type === 'restart') return '对方希望再来一局。';
    return '';
  }

  function stateExtra() {
    const st = snap.state;
    if (gameId === 'feixingqi') {
      if (snap.status !== 'playing') return '';
      if (st.dice > 0) return colorLabel(st.turn) + ' 掷出 ' + st.dice + ' 点，选择飞机';
      return colorLabel(st.turn) + ' 待掷骰子';
    }
    if (gameId === 'ninemens') {
      if (snap.status !== 'playing') return '';
      if (st.remove) return '成三吃子：吃掉对方一子';
      if (st.phase === 'place') return '摆子阶段 红 ' + st.placed.r + ' / 黑 ' + st.placed.b;
      if (st.phase === 'fly') return '三子可飞';
      return '';
    }
    if (gameId === 'dots') return '占格 红 ' + st.score.r + ' : ' + st.score.b + ' 黑';
    if (gameId === 'mancala') return '红仓 ' + st.store.r + ' · 黑仓 ' + st.store.b;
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
      sub.textContent = '点击「邀请对局」复制链接，发给好友即可入座。';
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
      banner.textContent = mine ? '申请已发送，等待对方确认。' : '请在弹窗中选择「同意」或「拒绝」。';
    } else {
      const turn = st.turn;
      const checkTxt = st.check ? colorLabel(st.check) + '被将军！' : '';
      const lc = st.longCheck;
      let lcTxt = '';
      if (lc && lc.count > 0) {
        lcTxt = colorLabel(lc.color) + '长将 ' + lc.count + ' 次';
        if (lc.count >= (lc.warnAt || 3)) lcTxt += '（再长将 ' + ((lc.limit || 5) - lc.count) + ' 次判负）';
      }
      const skipTxt = st.skipped ? colorLabel(st.skipped) + '无子可下，自动跳过' : '';
      const notes = [checkTxt, lcTxt, skipTxt, stateExtra()].filter(Boolean).join(' · ');
      if (snap.mode === 'online') {
        const mine = turn === myColor();
        badge.textContent = colorShort(turn);
        main.textContent = mine ? '轮到你落子' : '等待对方落子…';
        sub.textContent = (notes ? notes + ' · ' : '') + colorLabel(turn) + '行棋';
        if (checkTxt) main.classList.add('check');
      } else if (snap.mode === 'local') {
        badge.textContent = colorShort(turn);
        main.textContent = '轮到' + colorLabel(turn) + '落子';
        sub.textContent = notes || '同屏双人 · 轮流落子';
        if (checkTxt) main.classList.add('check');
      } else {
        badge.textContent = colorShort(turn);
        const mine = turn === myColor();
        main.textContent = mine ? '轮到你落子' : '等待 AI 落子…';
        sub.textContent = notes || (mine ? '可点击「提示」获取建议着法' : '');
        if (checkTxt) main.classList.add('check');
      }
    }
  }

  // ---------- 催一催：15 秒冷却，由服务端限频兜底 ----------
  let urgeCoolUntil = 0;
  let urgeTimer = null;
  function scheduleUrgeRefresh(ms) {
    if (urgeTimer) clearTimeout(urgeTimer);
    urgeTimer = setTimeout(() => { if (!disposed) renderActions(); }, ms + 60);
  }

  function renderActions() {
    const el = $('actions');
    const st = snap.state;
    const playing = snap.status === 'playing';    const over = snap.status === 'over';
    const waiting = snap.status === 'waiting';
    const pending = !!snap.pending;
    const pendingByMe = snap.pending && snap.pending.by === session.role;
    const aiThinking = snap.ai && snap.ai.thinking;
    const myTurn = canActNow();
    const online = snap.mode === 'online';

    if (waiting) {
      el.innerHTML = `<button class="act-btn wide primary" id="act-copy">邀请对局</button>`;
      $('act-copy').addEventListener('click', openInvite);
      return;
    }

    const btns = [];
    if (gameId === 'feixingqi' && playing) {
      const d = st.dice || 0;
      const canRoll = myTurn && !pending && !aiThinking && d === 0;
      btns.push(`<button class="act-btn wide primary" data-act="roll" ${canRoll ? '' : 'disabled'}>${d > 0 ? '🎲 点数 ' + d + ' · 请点击飞机' : '🎲 掷骰子'}</button>`);
    }
    btns.push(`<button class="act-btn primary" data-act="hint" ${!myTurn || pending ? 'disabled' : ''}>✦ 提示</button>`);
    btns.push(`<button class="act-btn" data-act="undo" ${!(playing && snap.labels.length > 0 && !pending && !aiThinking && !(snap.mode === 'ai' && !myTurn)) ? 'disabled' : ''}>↶ 悔棋</button>`);
    btns.push(`<button class="act-btn" data-act="draw" ${!(playing && !pending && !aiThinking) ? 'disabled' : ''}>⚖ 求和</button>`);
    if (online && playing) {
      const oppTurn = snap.state.turn !== myColor();
      const cooling = Date.now() < urgeCoolUntil;
      btns.push(`<button class="act-btn" data-act="urge" ${(!oppTurn || pendingByMe || cooling) ? 'disabled' : ''}>${cooling ? '✓ 已催' : '⏰ 催一催'}</button>`);
    }
    btns.push(`<button class="act-btn warn" data-act="resign" ${!(playing && !aiThinking) ? 'disabled' : ''}>⚑ 认输</button>`);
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
    const banner = $('net-banner');
    if (banner) banner.classList.toggle('hidden', sseOnline);
    if (!snap) { ov.classList.add('hidden'); return; }
    if (snap.status === 'waiting' && snap.mode === 'online') {
      ov.classList.remove('hidden');
      ov.innerHTML = `<div class="overlay-card">
        <div class="overlay-eyebrow">房间已创建</div>
        <h3>等待好友加入</h3>
        <p>点击下方按钮复制邀请链接，发给好友即可入座。</p>
        <div class="overlay-code">房间码 <b>${escapeHtml(code)}</b></div>
        <button class="btn btn-gold btn-lg" id="overlay-invite">邀请对局</button>
      </div>`;
      $('overlay-invite').addEventListener('click', openInvite);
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

    const stepEl = $('step-clock');
    if (stepEl) {
      if (snap.status !== 'playing') {
        stepEl.textContent = '';
        stepEl.classList.remove('warn');
      } else {
        const turn = snap.state.turn;
        const elapsed = Math.max(0, now - c.turnStart);
        const periodPhase = c.kind === 'byo' && (c.remaining[turn] || 0) <= 0;
        if (periodPhase) {
          stepEl.textContent = '读秒中：本步已用 ' + Math.floor(elapsed / 1000) + ' 秒 · 每步限时 ' + Math.round(c.periodMs / 1000) + ' 秒';
          stepEl.classList.toggle('warn', elapsed >= c.periodMs * 0.66);
        } else {
          const limit = c.moveLimitMs || 90000;
          const left = Math.max(0, Math.ceil((limit - elapsed) / 1000));
          stepEl.textContent = '本步已用 ' + Math.floor(elapsed / 1000) + ' 秒 · 每步上限 ' + Math.round(limit / 1000) + ' 秒（剩 ' + left + ' 秒）';
          stepEl.classList.toggle('warn', elapsed >= 60000);
        }
      }
    }
  }

  // ---------- 每步 30 秒 / 60 秒提醒（弹窗 + 铃铛） ----------
  let remindKey = null, remind30 = false, remind60 = false;
  function checkStepRemind() {
    if (!snap || snap.status !== 'playing') return;
    const c = snap.clock;
    if (!c) return;
    if (c.turnStart !== remindKey) { remindKey = c.turnStart; remind30 = false; remind60 = false; }
    const turn = snap.state.turn;
    if (snap.mode !== 'local' && ((snap.ai && turn === snap.ai.color) || turn !== myColor())) return;
    const periodPhase = c.kind === 'byo' && (c.remaining[turn] || 0) <= 0;
    if (periodPhase) return;
    const limit = c.moveLimitMs || 90000;
    const used = Date.now() + clockSkew - c.turnStart;
    if (used >= 30000 && !remind30) { remind30 = true; fireStepRemind(30, limit); }
    if (used >= 60000 && !remind60) { remind60 = true; fireStepRemind(60, limit); }
  }
  function fireStepRemind(sec, limit) {
    playBell();
    const limitSec = Math.round(limit / 1000);
    const left = Math.max(0, limitSec - sec);
    if (document.querySelector('#modal-root .modal-card')) {
      toast('本步已用 ' + sec + ' 秒，距上限还剩 ' + left + ' 秒');
      return;
    }
    const m = openModal(`
      <div class="modal-card narrow step-remind-card">
        <div class="modal-eyebrow">思考时间提醒</div>
        <h3 class="modal-title">本步已用 ${sec} 秒</h3>
        <p class="modal-desc">每步最多思考 ${limitSec} 秒，还剩 ${left} 秒，请尽快落子。</p>
        <div class="modal-actions"><button class="btn btn-primary" data-act="ok">继续思考</button></div>
      </div>`);
    const btn = m.querySelector('[data-act="ok"]');
    if (btn) btn.addEventListener('click', () => closeModal());
  }

  // ---------- 绘制与交互 ----------
  function uiPayload() {
    let targets = [];
    const st = snap && snap.state;
    const out = { selected: selection, targets, hintMove: snap && snap.hint ? snap.hint.move : null, hover, flip: flipped };
    if (!snap) return out;
    if (gameId === 'feixingqi') {
      const lp = [[false, false, false, false], [false, false, false, false]];
      if (canActNow() && st.dice > 0) {
        const ci = st.turn === 'r' ? 0 : 1;
        for (const m of (snap.legal || [])) if (m.piece != null) lp[ci][m.piece] = true;
      }
      out.legalPieces = lp;
      return out;
    }
    if (gameId === 'mancala') {
      const pits = [];
      if (canActNow()) {
        const row = st.turn === 'r' ? 1 : 0;
        for (let c = 0; c < 6; c++) if (st.board[row][c] > 0) pits.push([row, c]);
      }
      out.legalPits = pits;
      return out;
    }
    if (gameId === 'ninemens') {
      const legal = snap.legal || [];
      if (selection && selection.from) {
        for (const m of legal) {
          if (!m.from || m.from[0] !== selection.from[0] || m.from[1] !== selection.from[1]) continue;
          targets.push({ r: m.to[0], c: m.to[1] });
        }
      } else if (canActNow()) {
        if (st.remove) { for (const m of legal) if (m.x != null) targets.push({ r: m.y, c: m.x, capture: true }); }
        else if (st.phase === 'place') { for (const m of legal) targets.push({ r: m.y, c: m.x }); }
      }
      out.targets = targets;
      return out;
    }
    if (selection) {
      const legal = snap.legal || [];
      const seen = {};
      if (gameId === 'draughts' || gameId === 'cncheckers') {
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
    out.targets = targets;
    return out;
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
    let py = (e.clientY - rect.top) * (layout.H / rect.height);
    if (flipped) py = layout.H - py;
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
      if (snap.mode !== 'local') toast('当前不是你的回合', 'err');
      return;
    }
    const st = snap.state;
    if (gameId === 'tictactoe') {
      if (st.board[r][c] !== 0) return;
      sendMove({ x: c, y: r });
      return;
    }
    if (gameId === 'mancala') {
      const row = st.turn === 'r' ? 1 : 0;
      if (r !== row) { toast('只能选自己一行的坑', 'err'); return; }
      if (st.board[r][c] <= 0) return;
      sendMove({ x: c, y: r });
      return;
    }
    if (gameId === 'dots') {
      sendMove({ edge: r });
      return;
    }
    if (gameId === 'ninemens') {
      const legal = snap.legal || [];
      if (st.remove) {
        const m = legal.find((x) => x.x === c && x.y === r);
        if (m) sendMove({ x: c, y: r }); else toast('这枚棋子不能吃', 'err');
        return;
      }
      if (st.phase === 'place') {
        const m = legal.find((x) => x.x === c && x.y === r);
        if (m) sendMove({ x: c, y: r });
        return;
      }
      if (selection && selection.from) {
        const hit = legal.find((m) => m.from && m.from[0] === selection.from[0] && m.from[1] === selection.from[1] && m.to[0] === r && m.to[1] === c);
        if (hit) { selection = null; sendMove({ from: hit.from, to: hit.to }); return; }
        if (selection.from[0] === r && selection.from[1] === c) { selection = null; draw(); return; }
        const again = legal.filter((m) => m.from && m.from[0] === r && m.from[1] === c);
        if (again.length) { selection = { from: [r, c] }; draw(); return; }
        selection = null; draw(); return;
      }
      const fromMoves = legal.filter((m) => m.from && m.from[0] === r && m.from[1] === c);
      if (fromMoves.length) { selection = { from: [r, c] }; draw(); }
      return;
    }
    if (gameId === 'feixingqi') {
      if (r < 10) return;
      const pie = r - 10, ci = Math.floor(pie / 4), pi = pie % 4;
      const color = ci === 0 ? 'r' : 'b';
      if (color !== st.turn) { toast('还没轮到这方走棋', 'err'); return; }
      if (st.dice === 0) { toast('请先掷骰子', 'err'); return; }
      const ok = (snap.legal || []).some((m) => m.piece === pi);
      if (!ok) { toast('这架飞机现在不能移动', 'err'); return; }
      sendMove({ piece: pi });
      return;
    }
    if (gameId === 'gomoku') {
      if (st.board[r][c] !== 0) return;
      sendMove({ x: c, y: r });
    } else if (gameId === 'go') {
      if (st.board[r][c] !== 0) return;
      if (st.ko && st.ko[0] === c && st.ko[1] === r) { toast('打劫：这里暂时不能落子', 'err'); return; }
      sendMove({ x: c, y: r });
    } else if (gameId === 'reversi') {
      if (st.board[r][c] !== 0) return;
      sendMove({ x: c, y: r });
    } else if (gameId === 'connect4') {
      if (st.board[0][c] !== 0) return;
      sendMove({ col: c });
    } else if (gameId === 'draughts' || gameId === 'cncheckers') {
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
        <h3 class="modal-title">兵到底线，选择升变棋子</h3>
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
  const sleepMs = (ms) => new Promise((r) => setTimeout(r, ms));

  async function refreshSnapshot() {
    const data = await api('/api/rooms/' + encodeURIComponent(code) + '?token=' + encodeURIComponent(session.token), undefined, 'GET', { noRetry: true, timeoutMs: 8000 });
    if (data && data.state) handleSnapshot(data);
    return data;
  }

  async function doAction(action) {
    const url = '/api/rooms/' + encodeURIComponent(code) + '/action';
    const before = snap ? snap.version : -1;
    let res = await api(url, { token: session.token, action });
    if (res && !res.ok && res.net) {
      // 网络抖动：先拉一次快照，确认这一步是否其实已经生效
      await refreshSnapshot();
      if (snap && snap.version !== before) return { ok: true };
      await sleepMs(350);
      res = await api(url, { token: session.token, action });
      if (res && !res.ok && res.net) {
        await refreshSnapshot();
        if (snap && snap.version !== before) return { ok: true };
        toast('网络有点波动，刚才的操作没发出去，请再点一次');
        return res;
      }
    }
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
          eyebrow: '求和', title: '确定要和棋吗？', desc: '确认后本局判为和棋，双方不再继续。', okText: '确认和棋',
          onOk: () => doAction({ type: 'draw' }),
        });
      }
    } else if (act === 'resign') {
      const who = snap.mode === 'local' ? colorLabel(snap.state.turn) : '你';
      confirmDialog({
        eyebrow: '认输', title: '确定认输吗？', desc: who + '认输后本局立即结束，对方获胜。', okText: '确认认输',
        onOk: () => {
          if (snap.mode === 'local') doAction({ type: 'resign', color: snap.state.turn });
          else doAction({ type: 'resign' });
        },
      });
    } else if (act === 'roll') {
      sendMove({ roll: 1 });
    } else if (act === 'pass') {
      sendMove({ pass: true });
    } else if (act === 'restart') {
      if (snap.mode === 'online') {
        doAction({ type: 'restart-request' }).then((r) => { if (r && r.ok) toast('已发出「再来一局」邀请，等待对方确认'); });
      } else {
        doAction({ type: 'restart' });
      }
    } else if (act === 'urge') {
      doAction({ type: 'urge' }).then((r) => {
        if (r && r.ok) {
          urgeCoolUntil = Date.now() + 15000;
          toast('已提醒对方快点落子');
          renderActions();
          scheduleUrgeRefresh(15000);
        }
      });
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
          <button class="btn btn-outline btn-block" data-act="close">查看棋盘</button>
          <button class="btn btn-outline btn-block" data-act="home">返回首页</button>
        </div>
      </div>`, { dismissable: false });
    modal.querySelector('[data-act="again"]').addEventListener('click', async () => {
      if (snap.mode === 'online') {
        const r = await doAction({ type: 'restart-request' });
        if (r && r.ok) { closeModal(); toast('已发出「再来一局」邀请，等待对方确认'); }
      } else {
        closeModal();
        doAction({ type: 'restart' });
      }
    });
    modal.querySelector('[data-act="close"]').addEventListener('click', closeModal);
    modal.querySelector('[data-act="home"]').addEventListener('click', () => { closeModal(); navigate('#/'); });
  }

  function showPendingModal(pending) {
    const titles = { hint: '对方请求使用 AI 提示', undo: '对方请求悔棋', draw: '对方提议和棋', restart: '对方请求再来一局' };
    const okTexts = { hint: '同意', undo: '同意悔棋', draw: '同意和棋', restart: '同意重开' };
    const descs = {
      hint: '同意后将为对方计算下一步建议着法并在棋盘上标出，不会自动落子。',
      undo: '同意后撤回上一手棋，回合回到落子前。',
      draw: '同意后本局判为和棋，双方不再继续。',
      restart: '同意后棋盘重置，开始新的一局。',
    };
    const modal = openModal(`
      <div class="modal-card narrow">
        <div class="modal-eyebrow">对局申请</div>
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
  const ro = new ResizeObserver(() => {
    scheduleDraw();
    // 棋盘尺寸变了要同步「将军」大字字号
    const cb = $('check-banner');
    if (cb && !cb.classList.contains('hidden')) renderCheckBanner();
  });
  ro.observe(wrap);
  window.addEventListener('resize', scheduleDraw);
  const clockTimer = setInterval(() => { if (!disposed) { updateClocks(); checkStepRemind(); } }, 100);

  function cleanup() {
    disposed = true;
    clearInterval(clockTimer);
    if (urgeTimer) clearTimeout(urgeTimer);
    if (sse) sse.close();
    ro.disconnect();
    window.removeEventListener('resize', scheduleDraw);
    musicBox.destroy();
    const banner = document.getElementById('net-banner');
    if (banner) banner.remove();
  }
  return cleanup;
}
