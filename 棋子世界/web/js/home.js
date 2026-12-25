import { GAMES, GAME_ORDER, colorLabel } from './games.js';
import { api, saveSession } from './net.js';
import { openModal, closeModal, toast } from './ui.js';
import { openInviteDialog } from './share.js';

function previewSvg(id) {
  if (id === 'gomoku') {
    let lines = '';
    const xs = [40, 66, 92, 118, 144, 170, 196];
    const ys = [18, 42, 66, 90, 114];
    for (const x of xs) lines += `<line x1="${x}" y1="18" x2="${x}" y2="114"/>`;
    for (const y of ys) lines += `<line x1="40" y1="${y}" x2="196" y2="${y}"/>`;
    return `<svg viewBox="0 0 240 132" preserveAspectRatio="xMidYMid meet">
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
    return `<svg viewBox="0 0 240 132" preserveAspectRatio="xMidYMid meet">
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
    return `<svg viewBox="0 0 240 132" preserveAspectRatio="xMidYMid meet">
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
    return `<svg viewBox="0 0 240 132" preserveAspectRatio="xMidYMid meet">
      <g stroke="rgba(52,34,12,.34)" stroke-width="1">${lines}</g>
      <circle cx="98.5" cy="53" r="10" fill="#181818"/><circle cx="141.5" cy="66" r="10" fill="#faf4e4"/>
      <circle cx="120" cy="79" r="10" fill="#181818"/><circle cx="163" cy="53" r="10" fill="#faf4e4"/>
      <circle cx="77" cy="92" r="10" fill="#faf4e4"/><circle cx="120" cy="40" r="10" fill="#181818"/>
      <circle cx="184.5" cy="79" r="12.5" fill="none" stroke="#b23a2e" stroke-width="2.4"/>
    </svg>`;
  }
  if (id === 'reversi') {
    let sq = '';
    for (let r = 0; r < 4; r++) for (let c = 0; c < 8; c++) {
      sq += `<rect x="${c * 30}" y="${r * 33}" width="30" height="33" fill="${(r + c) % 2 === 0 ? 'rgba(30,92,68,.62)' : 'rgba(20,68,50,.36)'}"/>`;
    }
    return `<svg viewBox="0 0 240 132" preserveAspectRatio="xMidYMid meet">
      <g>${sq}</g>
      <circle cx="105" cy="50" r="14" fill="#151515" stroke="#3c3c3c" stroke-width="1.5"/>
      <circle cx="135" cy="50" r="14" fill="#f7f2e4" stroke="#c9bfa8" stroke-width="1.5"/>
      <circle cx="120" cy="66" r="14" fill="#151515" stroke="#3c3c3c" stroke-width="1.5"/>
      <circle cx="150" cy="66" r="14" fill="#f7f2e4" stroke="#c9bfa8" stroke-width="1.5"/>
      <circle cx="90" cy="33" r="14" fill="#151515" stroke="#3c3c3c" stroke-width="1.5"/>
      <circle cx="180" cy="99" r="14" fill="#f7f2e4" stroke="#c9bfa8" stroke-width="1.5"/>
      <circle cx="60" cy="99" r="14" fill="#f7f2e4" stroke="#c9bfa8" stroke-width="1.5"/>
    </svg>`;
  }
  if (id === 'connect4') {
    let holes = '';
    const cx = (c) => 30 + c * 30;
    const cy = (r) => 12 + r * 21;
    for (let r = 0; r < 6; r++) for (let c = 0; c < 7; c++) {
      holes += `<circle cx="${cx(c)}" cy="${cy(r)}" r="9.4" fill="#0d1a2e" stroke="rgba(140,182,235,.42)" stroke-width="1.2"/>`;
    }
    const reds = [[5, 1], [5, 3], [5, 4], [4, 4], [3, 3]];
    const blacks = [[5, 2], [5, 5], [4, 3], [4, 2]];
    let discs = '';
    for (const [r, c] of reds) discs += `<circle cx="${cx(c)}" cy="${cy(r)}" r="8" fill="#e2432f" stroke="#8b180f" stroke-width="1"/>`;
    for (const [r, c] of blacks) discs += `<circle cx="${cx(c)}" cy="${cy(r)}" r="8" fill="#2c3442" stroke="#0a0e16" stroke-width="1"/>`;
    return `<svg viewBox="0 0 240 132" preserveAspectRatio="xMidYMid meet">
      <rect x="6" y="0" width="228" height="132" rx="10" fill="#2c4a78"/>
      <g>${holes}</g><g>${discs}</g>
    </svg>`;
  }
  if (id === 'doushouqi') {
    const ox = 43, oy = 7, cw = 22, ch = 13;
    let grid = '';
    for (let c = 0; c <= 7; c++) grid += `<line x1="${ox + c * cw}" y1="${oy}" x2="${ox + c * cw}" y2="${oy + 9 * ch}"/>`;
    for (let r = 0; r <= 9; r++) grid += `<line x1="${ox}" y1="${oy + r * ch}" x2="${ox + 7 * cw}" y2="${oy + r * ch}"/>`;
    const pc = (r, c, col, ch2) => {
      const x = ox + c * cw + cw / 2, y = oy + r * ch + ch / 2;
      return `<circle cx="${x}" cy="${y}" r="6.2" fill="#fdf6e3" stroke="${col === 'r' ? '#b02a1e' : '#263246'}" stroke-width="1.4"/><text x="${x}" y="${y + 3.4}" text-anchor="middle" font-size="9" font-weight="bold" fill="${col === 'r' ? '#a8281c' : '#202c3e'}" font-family="KaiTi,serif">${ch2}</text>`;
    };
    return `<svg viewBox="0 0 240 132" preserveAspectRatio="xMidYMid meet">
      <rect x="0" y="0" width="240" height="132" fill="#ead9b0"/>
      <rect x="${ox + cw}" y="${oy + 3 * ch}" width="${2 * cw}" height="${3 * ch}" fill="#6fb6d8"/>
      <rect x="${ox + 4 * cw}" y="${oy + 3 * ch}" width="${2 * cw}" height="${3 * ch}" fill="#6fb6d8"/>
      <rect x="${ox + 3 * cw}" y="${oy + 7 * ch}" width="${cw}" height="${ch}" fill="rgba(186,74,52,.35)"/>
      <rect x="${ox + 3 * cw}" y="${oy + 8 * ch}" width="${cw}" height="${ch}" fill="rgba(186,74,52,.6)"/>
      <rect x="${ox + 3 * cw}" y="${oy}" width="${cw}" height="${ch}" fill="rgba(46,60,92,.45)"/>
      <g stroke="rgba(96,68,30,.4)" stroke-width=".8">${grid}</g>
      ${pc(0, 0, 'b', '狮')}${pc(0, 6, 'b', '虎')}${pc(2, 0, 'b', '鼠')}${pc(2, 6, 'b', '象')}
      ${pc(6, 0, 'r', '象')}${pc(6, 6, 'r', '鼠')}${pc(8, 0, 'r', '虎')}${pc(8, 6, 'r', '狮')}
      ${pc(4, 1, 'r', '豹')}${pc(4, 5, 'b', '狼')}
    </svg>`;
  }
  if (id === 'cncheckers') {
    const LEN = [1, 2, 3, 4, 13, 12, 11, 10, 9, 10, 11, 12, 13, 4, 3, 2, 1];
    const LEFT2 = [12, 11, 10, 9, 0, 1, 2, 3, 4, 3, 2, 1, 0, 9, 10, 11, 12];
    const u = 7.6, oy = 8, dy = 6.58;
    let dots = '', reds = '', blacks = '';
    for (let r = 0; r < 17; r++) for (let c = 0; c < LEN[r]; c++) {
      const x = 120 + (LEFT2[r] / 2 + c - 6) * u, y = oy + r * dy;
      dots += `<circle cx="${x.toFixed(1)}" cy="${y.toFixed(1)}" r="2.9" fill="rgba(255,251,238,.72)" stroke="rgba(120,86,40,.32)" stroke-width=".6"/>`;
      if (r <= 3) blacks += `<circle cx="${x.toFixed(1)}" cy="${y.toFixed(1)}" r="3.1" fill="#2b3546"/>`;
      else if (r >= 13) reds += `<circle cx="${x.toFixed(1)}" cy="${y.toFixed(1)}" r="3.1" fill="#cf3828"/>`;
    }
    // 中间几颗行进中的棋子
    const mid = [[8, 4, '#cf3828'], [7, 3, '#2b3546'], [9, 5, '#cf3828'], [6, 4, '#2b3546'], [10, 4, '#cf3828'], [5, 3, '#2b3546']];
    let mids = '';
    for (const [r, c, col] of mid) {
      const x = 120 + (LEFT2[r] / 2 + c - 6) * u, y = oy + r * dy;
      mids += `<circle cx="${x.toFixed(1)}" cy="${y.toFixed(1)}" r="3.1" fill="${col}"/>`;
    }
    return `<svg viewBox="0 0 240 132" preserveAspectRatio="xMidYMid meet">
      <rect x="0" y="0" width="240" height="132" fill="#e6cf9f"/>
      <g>${dots}</g>${blacks}${reds}${mids}
    </svg>`;
  }
  // draughts
  let sq = '';
  const cell = 32;
  for (let r = 0; r < 4; r++) for (let c = 0; c < 8; c++) {
    if ((r + c) % 2 === 0) sq += `<rect x="${c * cell}" y="${r * cell - 2}" width="${cell}" height="${cell}" fill="rgba(239,227,200,.9)"/>`;
  }
  return `<svg viewBox="0 0 256 132" preserveAspectRatio="xMidYMid meet">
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
  document.title = '棋子世界 · 九种棋在线对弈';
  root.innerHTML = `
  <nav class="site-nav">
    <div class="nav-inner">
      <a class="brand" href="#/">
        <div class="seal">棋</div>
        <div>
          <div class="brand-name">棋子世界</div>
          <div class="brand-sub">NINE REALMS OF CHESS</div>
        </div>
      </a>
      <div class="nav-actions">
        <button type="button" class="btn btn-nav-ghost" data-join>加入房间</button>
        <button type="button" class="btn btn-nav-primary" data-invite>邀请对局</button>
      </div>
    </div>
  </nav>

  <aside class="side-dock" aria-label="页面导航">
    <button type="button" class="dock-item" data-scroll="games"><i>棋</i><span>九种棋</span></button>
    <button type="button" class="dock-item" data-scroll="how"><i>卷</i><span>玩法</span></button>
    <a class="dock-item" href="https://github.com/leejh2008/lanqiao-csdn-programm" target="_blank" rel="noopener"><i>源</i><span>源码</span></a>
  </aside>

  <header class="hero">
    <div class="hero-inner">
      <div class="hero-copy">
        <div class="eyebrow rise">五子棋 · 中国象棋 · 国际象棋 · 围棋 · 国际跳棋</div>
        <h1 class="rise rise-1">棋子<em>世界</em></h1>
        <p class="hero-sub rise rise-2">一方棋盘，九种棋。与好友实时在线对弈，或与 AI 切磋；每一步都有计时，需要时还能请求提示，让对局更从容。</p>
        <div class="hero-actions rise rise-3">
          <button type="button" class="btn btn-gold btn-lg" data-scroll="games">开始对弈</button>
          <button type="button" class="btn btn-ghost btn-lg" data-join>加入房间</button>
        </div>
        <div class="hero-stats rise rise-3">
          <div class="hero-stat"><b>5</b><span>种棋</span></div>
          <div class="hero-stat"><b>3</b><span>种模式</span></div>
          <div class="hero-stat"><b>3</b><span>档 AI</span></div>
          <div class="hero-stat"><b>实时</b><span>对局同步</span></div>
        </div>
      </div>
      <div class="hero-visual">
        <div class="float-card one"><b>实时同步</b>落子即达 · 双端一致</div>
        <div class="float-card two"><b>智能提示</b>经同意后显示建议</div>
        <div class="float-card three"><b>分棋种计时</b>加秒制 / 读秒制</div>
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
          <span class="eyebrow-dark">NINE GAMES</span>
          <h2>选一种棋，开始对弈</h2>
        </div>
        <p>点击棋种即可开局，联网对战、人机对战、同屏双人都支持。</p>
      </div>
      <div class="games-grid">${gameCardsHtml()}</div>
    </section>

    <section class="section" id="how">
      <div class="section-head">
        <div>
          <span class="eyebrow-dark">HOW TO PLAY</span>
          <h2>三步开始对局</h2>
        </div>
        <p>无需注册，无需安装，浏览器打开即可对弈。</p>
      </div>
      <div class="how-grid">
        <div class="how-card">
          <div class="how-num">壹</div>
          <div class="how-icon">棋</div>
          <h4>选择棋种与模式</h4>
          <p>九种棋任选其一：邀请好友联网对弈、与 AI 过招，或同屏轮流落子。</p>
        </div>
        <div class="how-card">
          <div class="how-num">贰</div>
          <div class="how-icon">邀</div>
          <h4>邀请或加入房间</h4>
          <p>创建房间后点击「邀请对局」复制链接发给好友；也可在首页输入 6 位房间码直接加入。</p>
        </div>
        <div class="how-card">
          <div class="how-num">叁</div>
          <div class="how-icon">弈</div>
          <h4>对弈与辅助</h4>
          <p>落子、计时与结果实时同步。需要建议时点击「提示」，联网对局需经对方同意后显示。</p>
        </div>
      </div>
      <div class="feature-strip">
        <div class="feature-item"><i>⚡</i><div><b>实时同步</b><span>落子与计时双端一致</span></div></div>
        <div class="feature-item"><i>✦</i><div><b>三档 AI</b><span>简单 / 普通 / 困难</span></div></div>
        <div class="feature-item"><i>◷</i><div><b>分棋种计时</b><span>加秒制与读秒制</span></div></div>
        <div class="feature-item"><i>✓</i><div><b>自动判胜负</b><span>胜负与和棋自动生效</span></div></div>
      </div>
    </section>
  </main>

  <footer class="site-footer">
    <div class="footer-inner">
      <div class="footer-brand">
        <div class="seal">棋</div>
        <div>
          <div class="brand-name">棋子世界</div>
          <div class="brand-sub" style="color:rgba(246,240,226,.55)">九种棋在线对弈</div>
        </div>
      </div>
      <div class="footer-note">
        源码地址：<a href="https://github.com/leejh2008/lanqiao-csdn-programm" target="_blank" rel="noopener">github.com/leejh2008/lanqiao-csdn-programm</a>
      </div>
    </div>
  </footer>`;

  root.querySelectorAll('[data-scroll]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const target = document.getElementById(btn.getAttribute('data-scroll'));
      if (target) target.scrollIntoView({ behavior: 'smooth', block: 'start' });
    });
  });
  root.querySelectorAll('[data-join]').forEach((btn) => {
    btn.addEventListener('click', () => openJoinDialog(navigate));
  });
  root.querySelectorAll('[data-invite]').forEach((btn) => {
    btn.addEventListener('click', () => openInviteDialog({ onPick: (gameId) => openSetup(gameId, navigate) }));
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

function openJoinDialog(navigate) {
  const modal = openModal(`
    <div class="modal-card narrow">
      <button class="modal-close" aria-label="关闭">×</button>
      <div class="modal-eyebrow">加入房间</div>
      <h3 class="modal-title">输入房间码</h3>
      <p class="modal-desc">向房主索取 6 位房间码，输入后即可入座。房间码在房主对局页右上角与「邀请对局」中都能看到。</p>
      <div class="field-label">房间码</div>
      <input class="text-input code-input" id="join-code-input" maxlength="6" placeholder="例如 K7M2QX" autocomplete="off" spellcheck="false">
      <div class="modal-actions">
        <button class="btn btn-outline" data-act="cancel">取消</button>
        <button class="btn btn-primary" data-act="ok">加入对局</button>
      </div>
    </div>`, { dismissable: true });
  const input = modal.querySelector('#join-code-input');
  setTimeout(() => input.focus(), 60);
  input.addEventListener('input', () => {
    input.value = input.value.toUpperCase().replace(/[^A-Z0-9]/g, '').slice(0, 6);
  });
  const go = () => {
    const code = input.value.trim().toUpperCase();
    if (code.length < 6) {
      toast('请输入完整的 6 位房间码', 'err');
      input.focus();
      return;
    }
    closeModal();
    navigate('#/room/' + code);
  };
  modal.querySelector('[data-act="cancel"]').addEventListener('click', closeModal);
  modal.querySelector('[data-act="ok"]').addEventListener('click', go);
  input.addEventListener('keydown', (e) => { if (e.key === 'Enter') go(); });
}

function openSetup(gameId, navigate) {
  const g = GAMES[gameId];
  const timeOptions = gameId === 'go' ? [15, 30, 60] : [5, 10, 15, 30, 60];
  const defaultMinutes = gameId === 'go' ? 15 : 10;
  const state = { mode: 'online', difficulty: 'normal', color: 'first', minutes: defaultMinutes };
  const modal = openModal(`
    <div class="modal-card">
      <button class="modal-close" aria-label="关闭">×</button>
      <div class="modal-eyebrow">${g.en} · 对局设置</div>
      <h3 class="modal-title">${g.name}</h3>
      <p class="modal-desc">${g.rules}</p>

      <div class="field-label">对局模式</div>
      <div class="seg" data-seg="mode">
        <button data-val="online" class="on">联网对战<small>邀请好友</small></button>
        <button data-val="ai">人机对战<small>与 AI 对弈</small></button>
        <button data-val="local">同屏双人<small>同屏轮流</small></button>
      </div>

      <div class="field-label">对局时长</div>
      <div class="seg time-seg" data-seg="minutes">
        ${timeOptions.map((m) => `<button data-val="${m}"${m === defaultMinutes ? ' class="on"' : ''}>${m} 分钟</button>`).join('')}
      </div>
      <p class="field-hint">发起人决定总时长；每步最多思考 90 秒，超过判负，每步第 30 / 60 秒会提醒。</p>

      <div class="field-label">你的昵称</div>
      <input class="text-input" id="setup-name" maxlength="12" placeholder="输入昵称" value="">

      <div id="ai-options" class="hidden">
        <div class="field-label">AI 难度</div>
        <div class="seg" data-seg="difficulty">
          <button data-val="easy">简单<small>轻松入门</small></button>
          <button data-val="normal" class="on">普通<small>均衡对弈</small></button>
          <button data-val="hard">困难<small>多步计算</small></button>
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
      note.textContent = '创建后生成 6 位房间码与邀请链接，你先手（' + colorLabel(g.first) + '）；好友打开链接或输入房间码即可加入。总时长 ' + state.minutes + ' 分钟。';
      start.textContent = '创建房间';
    } else if (state.mode === 'ai') {
      note.textContent = '你落子后 AI 自动应招；需要建议时可点击「提示」。总时长 ' + state.minutes + ' 分钟。';
      start.textContent = '开始对局';
    } else {
      note.textContent = '两人共用一台设备，轮流落子。总时长 ' + state.minutes + ' 分钟。';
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
    const minutes = parseInt(state.minutes, 10) || 0;
    if (state.mode === 'online') {
      res = await api('/api/rooms', { game: gameId, name, minutes });
    } else {
      const colorCode = state.color === 'first' ? g.first : g.second;
      res = await api('/api/local', { game: gameId, mode: state.mode, name, difficulty: state.difficulty, color: colorCode, minutes });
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
