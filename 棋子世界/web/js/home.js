import { GAMES, GAME_ORDER, colorLabel } from './games.js';
import { api, saveSession } from './net.js';
import { openModal, closeModal, toast, escapeHtml } from './ui.js';

function previewSvg(id) {
  if (id === 'gomoku') {
    let lines = '';
    const xs = [40, 66, 92, 118, 144, 170, 196];
    const ys = [18, 42, 66, 90, 114];
    for (const x of xs) lines += `<line x1="${x}" y1="18" x2="${x}" y2="114"/>`;
    for (const y of ys) lines += `<line x1="40" y1="${y}" x2="196" y2="${y}"/>`;
    return `<svg viewBox="0 0 240 132" preserveAspectRatio="xMidYMid slice">
      <g stroke="rgba(70,44,16,.32)" stroke-width="1">${lines}</g>
      <circle cx="118" cy="42" r="10.5" fill="#1b1b1b"/><circle cx="144" cy="42" r="10.5" fill="#faf4e4"/>
      <circle cx="92" cy="66" r="10.5" fill="#faf4e4"/><circle cx="118" cy="66" r="10.5" fill="#1b1b1b"/>
      <circle cx="144" cy="66" r="10.5" fill="#faf4e4"/>
      <circle cx="170" cy="90" r="13" fill="none" stroke="#b23a2e" stroke-width="2.6"/>
    </svg>`;
  }
  if (id === 'xiangqi') {
    let g = '';
    for (let i = 0; i < 9; i++) g += `<line x1="${42 + i * 19.5}" y1="16" x2="${42 + i * 19.5}" y2="116"/>`;
    for (let j = 0; j < 6; j++) g += `<line x1="42" y1="${16 + j * 20}" x2="198" y2="${16 + j * 20}"/>`;
    return `<svg viewBox="0 0 240 132" preserveAspectRatio="xMidYMid slice">
      <g stroke="rgba(92,54,20,.35)" stroke-width="1">${g}</g>
      <rect x="42" y="16" width="156" height="100" fill="none" stroke="rgba(92,54,20,.5)" stroke-width="1.4"/>
      <text x="120" y="70" text-anchor="middle" font-size="13" fill="rgba(92,54,20,.45)" font-family="KaiTi,serif">楚河 · 汉界</text>
      <circle cx="81" cy="56" r="15" fill="#f8edd2" stroke="#a82a1f" stroke-width="2"/>
      <text x="81" y="61" text-anchor="middle" font-size="17" font-weight="bold" fill="#a82a1f" font-family="KaiTi,serif">帅</text>
      <circle cx="159" cy="76" r="15" fill="#f8edd2" stroke="#24211c" stroke-width="2"/>
      <text x="159" y="81" text-anchor="middle" font-size="17" font-weight="bold" fill="#24211c" font-family="KaiTi,serif">将</text>
    </svg>`;
  }
  if (id === 'chess') {
    let sq = '';
    const cell = 30;
    for (let r = 0; r < 4; r++) for (let c = 0; c < 8; c++) {
      sq += `<rect x="${c * cell}" y="${r * cell + 6}" width="${cell}" height="${cell}" fill="${(r + c) % 2 === 0 ? 'rgba(240,227,201,.92)' : 'rgba(120,86,55,.55)'}"/>`;
    }
    return `<svg viewBox="0 0 240 132" preserveAspectRatio="xMidYMid slice">
      <g transform="translate(0,0)">${sq}</g>
      <text x="150" y="92" text-anchor="middle" font-size="58" fill="#fdf7e8" stroke="#2c2117" stroke-width="2.2" font-family="Segoe UI Symbol,serif">♞</text>
      <text x="105" y="92" text-anchor="middle" font-size="52" fill="#1d150e" font-family="Segoe UI Symbol,serif">♟</text>
    </svg>`;
  }
  if (id === 'go') {
    let lines = '';
    for (let i = 0; i < 9; i++) {
      lines += `<line x1="${34 + i * 21.5}" y1="14" x2="${34 + i * 21.5}" y2="118"/>`;
      lines += `<line x1="34" y1="${14 + i * 13}" x2="206" y2="${14 + i * 13}"/>`;
    }
    return `<svg viewBox="0 0 240 132" preserveAspectRatio="xMidYMid slice">
      <g stroke="rgba(52,34,12,.34)" stroke-width="1">${lines}</g>
      <circle cx="98.5" cy="53" r="10" fill="#181818"/><circle cx="141.5" cy="66" r="10" fill="#faf4e4"/>
      <circle cx="120" cy="79" r="10" fill="#181818"/><circle cx="163" cy="53" r="10" fill="#faf4e4"/>
      <circle cx="77" cy="92" r="10" fill="#faf4e4"/><circle cx="120" cy="40" r="10" fill="#181818"/>
      <circle cx="184.5" cy="79" r="12.5" fill="none" stroke="#b23a2e" stroke-width="2.4"/>
    </svg>`;
  }
  // draughts
  let sq = '';
  const cell = 32;
  for (let r = 0; r < 4; r++) for (let c = 0; c < 8; c++) {
    if ((r + c) % 2 === 0) sq += `<rect x="${c * cell}" y="${r * cell - 2}" width="${cell}" height="${cell}" fill="rgba(239,227,200,.9)"/>`;
  }
  return `<svg viewBox="0 0 256 132" preserveAspectRatio="xMidYMid slice">
    <g>${sq}</g>
    <circle cx="96" cy="46" r="13" fill="#f7efdc" stroke="rgba(90,70,40,.5)" stroke-width="1.5"/>
    <circle cx="128" cy="78" r="13" fill="#1e1e1e" stroke="rgba(230,200,140,.45)" stroke-width="1.5"/>
    <circle cx="160" cy="46" r="13" fill="#1e1e1e" stroke="rgba(230,200,140,.45)" stroke-width="1.5"/>
    <text x="160" y="51" text-anchor="middle" font-size="14" fill="#e6bd6a" font-family="Segoe UI Symbol,serif">♛</text>
    <circle cx="192" cy="78" r="13" fill="#f7efdc" stroke="rgba(90,70,40,.5)" stroke-width="1.5"/>
  </svg>`;
}

function gameCardsHtml() {
  return GAME_ORDER.map((id) => {
    const g = GAMES[id];
    return `<article class="game-card" data-game="${id}">
      <div class="game-preview ${g.preview}">${previewSvg(id)}</div>
      <h3>${g.name}</h3>
      <div class="en">${g.en}</div>
      <p class="desc">${g.desc}</p>
      <div class="game-tags">${g.tags.map((t) => `<span class="tag">${t}</span>`).join('')}</div>
      <button class="play-btn" data-play="${id}">开始对弈 <span>→</span></button>
    </article>`;
  }).join('');
}

export function renderHome(root, navigate) {
  document.title = '棋子世界 · 五方棋境';
  root.innerHTML = `
  <nav class="site-nav">
    <div class="nav-inner">
      <a class="brand" href="#/">
        <div class="seal">棋</div>
        <div>
          <div class="brand-name">棋子世界</div>
          <div class="brand-sub">FIVE REALMS OF CHESS</div>
        </div>
      </a>
      <div class="nav-links">
        <button type="button" class="nav-link" data-scroll="games">五种棋</button>
        <button type="button" class="nav-link" data-scroll="how">玩法说明</button>
        <a href="https://github.com/leejh2008/lanqiao-csdn-programm" target="_blank" rel="noopener">GitHub</a>
      </div>
      <div class="nav-tag">Java 服务端 · 实时对战</div>
    </div>
  </nav>

  <header class="hero">
    <div class="hero-inner">
      <div>
        <div class="eyebrow rise">QÍ ZǏ SHÌ JIÈ · 五方棋境</div>
        <h1 class="rise rise-1">棋子<em>世界</em></h1>
        <p class="hero-sub rise rise-2">五种棋，一张链接。五子棋、中国象棋、国际象棋、围棋、国际跳棋——联网对战、人机对弈、AI 提示与分棋种计时，都收在这一方棋盘里。</p>
        <div class="hero-actions rise rise-3">
          <button type="button" class="btn btn-gold" data-scroll="games">开始对弈</button>
          <button type="button" class="btn btn-ghost" data-scroll="how">看看怎么玩</button>
        </div>
        <div class="hero-stats rise rise-3">
          <div class="hero-stat"><b>5</b><span>种棋</span></div>
          <div class="hero-stat"><b>3</b><span>种模式</span></div>
          <div class="hero-stat"><b>3</b><span>档 AI</span></div>
          <div class="hero-stat"><b>SSE</b><span>毫秒级推送</span></div>
        </div>
      </div>
      <div class="hero-visual">
        <div class="float-card one"><b>实时同步</b>SSE 推送 · 落子即到</div>
        <div class="float-card two"><b>AI 提示</b>对方同意才显示</div>
        <div class="float-card three"><b>分棋种计时</b>加秒 / 读秒</div>
        <div class="hero-board">
          <div class="hero-stone b" style="left:87px;top:47px"></div>
          <div class="hero-stone w" style="left:167px;top:87px"></div>
          <div class="hero-stone b" style="left:127px;top:127px"></div>
          <div class="hero-stone w" style="left:207px;top:167px"></div>
          <div class="hero-stone b" style="left:207px;top:87px"></div>
          <div class="hero-ring" style="left:163px;top:123px"></div>
        </div>
        <div class="hero-seal">弈</div>
      </div>
    </div>
  </header>

  <main>
    <section class="section" id="games">
      <div class="section-head">
        <div>
          <span class="eyebrow-dark">CHOOSE YOUR BOARD</span>
          <h2>择一棋，落一子</h2>
        </div>
        <p>每个棋种都是完整规则：合法走子校验、胜负与和棋判定、AI 提示和分棋种计时，联网对局由服务端统一裁决。</p>
      </div>
      <div class="games-grid">${gameCardsHtml()}</div>
    </section>

    <section class="section" id="how">
      <div class="section-head">
        <div>
          <span class="eyebrow-dark">HOW IT WORKS</span>
          <h2>三步开局，链接即房间</h2>
        </div>
        <p>不用注册、不用安装。选棋种、选模式，把链接发给对方，点开就能下。</p>
      </div>
      <div class="how-grid">
        <div class="how-card">
          <div class="how-num">壹</div>
          <div class="how-icon">棋</div>
          <h4>选棋种与模式</h4>
          <p>五种棋任选其一。可以创建联网房间邀请对方，也可以直接和 AI 对弈，或者同屏双人轮流落子。</p>
        </div>
        <div class="how-card">
          <div class="how-num">贰</div>
          <div class="how-icon">链</div>
          <h4>分享链接或房间码</h4>
          <p>联网房间会生成一条邀请链接和 6 位房间码。对方打开链接、填个昵称就入座；掉线了刷新页面即可重连。</p>
        </div>
        <div class="how-card">
          <div class="how-num">叁</div>
          <div class="how-icon">时</div>
          <h4>对弈、提示与计时</h4>
          <p>棋步、回合、结果实时同步。点“我要提示”要经对方同意；超时判负，围棋主时用完进入读秒。</p>
        </div>
      </div>
      <div class="feature-strip">
        <div class="feature-item"><i>⚡</i><div><b>SSE 实时推送</b><span>状态一变即推送，不靠轮询</span></div></div>
        <div class="feature-item"><i>✦</i><div><b>三档 AI</b><span>简单 / 普通 / 困难，提示固定快速</span></div></div>
        <div class="feature-item"><i>◷</i><div><b>分棋种计时</b><span>10 分 + 5 秒 / 围棋 3 次读秒</span></div></div>
        <div class="feature-item"><i>✓</i><div><b>规则服务端裁决</b><span>合法走子、胜负和棋都有校验</span></div></div>
      </div>
    </section>
  </main>

  <footer class="site-footer">
    <div class="footer-inner">
      <div class="footer-brand">
        <div class="seal">棋</div>
        <div>
          <div class="brand-name">棋子世界</div>
          <div class="brand-sub" style="color:rgba(246,240,226,.55)">JAVA CORE · WEB FRONT</div>
        </div>
      </div>
      <div class="footer-note">
        李锦鸿 · 软件工程课程设计 · 2026<br>
        源码：<a href="https://github.com/leejh2008/lanqiao-csdn-programm" target="_blank" rel="noopener">github.com/leejh2008/lanqiao-csdn-programm</a>
      </div>
    </div>
  </footer>`;

  root.querySelectorAll('[data-scroll]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const target = document.getElementById(btn.getAttribute('data-scroll'));
      if (target) target.scrollIntoView({ behavior: 'smooth', block: 'start' });
    });
  });
  root.querySelectorAll('[data-play]').forEach((btn) => {
    btn.addEventListener('click', () => openSetup(btn.getAttribute('data-play'), navigate));
  });
  root.querySelectorAll('.game-card').forEach((card) => {
    card.addEventListener('click', (e) => {
      if (e.target.closest('[data-play]')) return;
      openSetup(card.getAttribute('data-game'), navigate);
    });
  });
}

function openSetup(gameId, navigate) {
  const g = GAMES[gameId];
  const state = { mode: 'online', difficulty: 'normal', color: 'first' };
  const modal = openModal(`
    <div class="modal-card">
      <button class="modal-close" aria-label="关闭">×</button>
      <div class="modal-eyebrow">${g.en} · 开局设置</div>
      <h3 class="modal-title">${g.name}</h3>
      <p class="modal-desc">${g.rules}</p>

      <div class="field-label">对局模式</div>
      <div class="seg" data-seg="mode">
        <button data-val="online" class="on">联网对战<small>发链接给对方</small></button>
        <button data-val="ai">人机对战<small>和 AI 下一盘</small></button>
        <button data-val="local">同屏双人<small>一台设备轮流下</small></button>
      </div>

      <div class="field-label">你的昵称</div>
      <input class="text-input" id="setup-name" maxlength="12" placeholder="给自己起个名字" value="">

      <div id="ai-options" class="hidden">
        <div class="field-label">AI 难度</div>
        <div class="seg" data-seg="difficulty">
          <button data-val="easy">简单<small>随手快棋</small></button>
          <button data-val="normal" class="on">普通<small>约 1 秒一步</small></button>
          <button data-val="hard">困难<small>多想几步</small></button>
        </div>
        <div class="field-label">执子</div>
        <div class="seg two" data-seg="color">
          <button data-val="first" class="on">执先手（${colorLabel(g.first)}）</button>
          <button data-val="second">执后手（${colorLabel(g.second)}）</button>
        </div>
      </div>

      <p class="modal-desc" id="mode-note" style="margin-top:16px;margin-bottom:0"></p>

      <div class="modal-actions">
        <button class="btn btn-outline" data-act="cancel">取消</button>
        <button class="btn btn-primary" data-act="start" id="setup-start">创建房间</button>
      </div>
    </div>`, { dismissable: true });

  function updateNote() {
    const note = modal.querySelector('#mode-note');
    const start = modal.querySelector('#setup-start');
    modal.querySelector('#ai-options').classList.toggle('hidden', state.mode !== 'ai');
    if (state.mode === 'online') {
      note.textContent = '创建后会生成邀请链接和 6 位房间码，发给对方打开即可加入；你先手（' + colorLabel(g.first) + '）。';
      start.textContent = '创建房间';
    } else if (state.mode === 'ai') {
      note.textContent = 'AI 由服务端计算，你落子后 AI 会自动应招；想不出棋时可以点“提示”。';
      start.textContent = '开始对局';
    } else {
      note.textContent = '同一台设备上两人轮流落子，悔棋、求和、提示都立即生效。';
      start.textContent = '开始对局';
    }
  }
  updateNote();

  modal.querySelectorAll('.seg').forEach((seg) => {
    seg.addEventListener('click', (e) => {
      const btn = e.target.closest('button[data-val]');
      if (!btn) return;
      seg.querySelectorAll('button').forEach((b) => b.classList.remove('on'));
      btn.classList.add('on');
      const key = seg.getAttribute('data-seg');
      state[key] = btn.getAttribute('data-val');
      updateNote();
    });
  });

  modal.querySelector('[data-act="cancel"]').addEventListener('click', closeModal);
  modal.querySelector('[data-act="start"]').addEventListener('click', async () => {
    const name = (modal.querySelector('#setup-name').value || '').trim() || '玩家';
    const startBtn = modal.querySelector('#setup-start');
    startBtn.disabled = true;
    startBtn.textContent = '正在开局…';
    let res;
    if (state.mode === 'online') {
      res = await api('/api/rooms', { game: gameId, name });
    } else {
      const colorCode = state.color === 'first' ? g.first : g.second;
      res = await api('/api/local', { game: gameId, mode: state.mode, name, difficulty: state.difficulty, color: colorCode });
    }
    if (!res || !res.ok) {
      startBtn.disabled = false;
      updateNote();
      toast((res && res.error) || '开局失败', 'err');
      return;
    }
    saveSession(res.code, { token: res.token, role: res.role, name, game: gameId, mode: res.mode || state.mode });
    closeModal();
    navigate('#/room/' + res.code);
  });
  setTimeout(() => { const inp = modal.querySelector('#setup-name'); if (inp) inp.focus(); }, 60);
}
