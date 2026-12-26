// Canvas 棋盘绘制：五子棋 / 围棋 / 中国象棋 / 国际象棋 / 国际跳棋
const XQ_NAMES = {
  K: ['帅', '将'], A: ['仕', '士'], B: ['相', '象'], N: ['马', '马'],
  R: ['车', '车'], C: ['炮', '炮'], P: ['兵', '卒'],
};
const CHESS_GLYPH = { K: '♚', Q: '♛', R: '♜', B: '♝', N: '♞', P: '♟' };
const KAI = '"STKaiti","KaiTi","Kaiti SC","Songti SC",serif';
const SYMBOL = '"Segoe UI Symbol","Arial Unicode MS","Noto Sans Symbols 2","DejaVu Sans",serif';
const SANS = '"PingFang SC","Microsoft YaHei",sans-serif';

export const CN_LEN = [1, 2, 3, 4, 13, 12, 11, 10, 9, 10, 11, 12, 13, 4, 3, 2, 1];
const CN_LEFT2 = [12, 11, 10, 9, 0, 1, 2, 3, 4, 3, 2, 1, 0, 9, 10, 11, 12];
export const DS_ROWS = 9, DS_COLS = 7;

export function cnPoint(layout, r, c) {
  return { x: layout.ox + (CN_LEFT2[r] / 2 + c) * layout.cell, y: layout.oy + r * layout.dy };
}

export function getLayout(gameId, W) {
  if (gameId === 'xiangqi') {
    const m = Math.round(W * 0.078);
    const cell = (W - 2 * m) / 8;
    const H = Math.round(2 * m + cell * 9);
    return { W, H, cell, ox: m, oy: m, type: 'grid' };
  }
  if (gameId === 'gomoku' || gameId === 'go') {
    // 四周各留一格边距：cell = W/(n+1)，最右/最下边线距画布边缘正好一格，棋子不会被裁
    const n = gameId === 'go' ? 19 : 15;
    const cell = W / (n + 1);
    return { W, H: W, cell, ox: cell, oy: cell, type: 'grid' };
  }
  if (gameId === 'reversi') {
    const cell = W / 8;
    return { W, H: W, cell, ox: 0, oy: 0, type: 'cell' };
  }
  if (gameId === 'connect4') {
    const cell = W / 7;
    return { W, H: Math.round(cell * 6), cell, ox: 0, oy: 0, type: 'connect4' };
  }
  if (gameId === 'doushouqi') {
    const m = Math.round(W * 0.05);
    const cell = (W - 2 * m) / 7;
    return { W, H: Math.round(2 * m + 9 * cell), cell, ox: m, oy: m, type: 'doushouqi' };
  }
  if (gameId === 'cncheckers') {
    const unit = W / 14;
    const dy = unit * 0.866;
    const my = unit * 0.62;
    return { W, H: Math.round(2 * my + 16 * dy), cell: unit, ox: unit, oy: my, dy, type: 'hex' };
  }
  if (gameId === 'junqi') {
    const cell = W / 6.2;
    const ox = (W - 5 * cell) / 2;
    const oy = cell * 0.42;
    return { W, H: Math.round(oy * 2 + 12 * cell), cell, ox, oy, type: 'junqi' };
  }
  if (gameId === 'feixingqi') {
    const fx = fxqGeometry(W);
    return { W, H: W, cell: W * 0.035, ox: 0, oy: 0, fx, type: 'fx' };
  }
  if (gameId === 'ninemens') {
    const m = Math.round(W * 0.085);
    const cell = (W - 2 * m) / 6;
    return { W, H: W, cell, ox: m, oy: m, type: 'nm' };
  }
  if (gameId === 'mancala') {
    const pad = W * 0.03;
    const sw = (W - 2 * pad) * 0.125;
    const pitW = (W - 2 * pad - 2 * sw) / 6;
    const pitH = Math.min(pitW * 1.18, W * 0.24);
    const topY = pad * 2.2;
    const gap = pad * 2.4;
    return { W, H: Math.round(topY * 2 + pitH * 2 + gap), cell: pitW, ox: pad, oy: topY, sw, pitW, pitH, gap, pad, type: 'mancala' };
  }
  if (gameId === 'dots') {
    const m = Math.round(W * 0.09);
    const cell = (W - 2 * m) / 4;
    return { W, H: W, cell, ox: m, oy: m, type: 'dots' };
  }
  if (gameId === 'tictactoe') {
    const m = Math.round(W * 0.08);
    const cell = (W - 2 * m) / 3;
    return { W, H: W, cell, ox: m, oy: m, type: 'ttt' };
  }
  const cell = W / 8;
  return { W, H: W, cell, ox: 0, oy: 0, type: 'cell' };
}

export function pointToCoord(gameId, layout, px, py) {
  const cell = layout.cell, ox = layout.ox, oy = layout.oy;
  if (gameId === 'reversi') {
    const r = Math.floor((py - oy) / cell), c = Math.floor((px - ox) / cell);
    if (r < 0 || r > 7 || c < 0 || c > 7) return null;
    return { r, c };
  }
  if (gameId === 'connect4') {
    const c = Math.floor((px - ox) / cell);
    if (c < 0 || c > 6) return null;
    const r = Math.max(0, Math.min(5, Math.floor((py - oy) / cell)));
    return { r, c };
  }
  if (gameId === 'doushouqi') {
    const r = Math.floor((py - oy) / cell), c = Math.floor((px - ox) / cell);
    if (r < 0 || r > 8 || c < 0 || c > 6) return null;
    return { r, c };
  }
  if (gameId === 'cncheckers') {
    let best = null, bd = layout.cell * 0.56;
    for (let r = 0; r < 17; r++) {
      for (let c = 0; c < CN_LEN[r]; c++) {
        const p = cnPoint(layout, r, c);
        const d = Math.hypot(px - p.x, py - p.y);
        if (d < bd) { bd = d; best = { r, c }; }
      }
    }
    return best;
  }
  if (gameId === 'junqi') {
    const r = Math.floor((py - oy) / cell), c = Math.floor((px - ox) / cell);
    if (r < 0 || r > 11 || c < 0 || c > 4) return null;
    // 要求点在某格中心附近，避免点到边框空白
    const cx = ox + (c + 0.5) * cell, cy = oy + (r + 0.5) * cell;
    if (Math.hypot(px - cx, py - cy) > cell * 0.62) return null;
    return { r, c };
  }
  if (gameId === 'feixingqi') {
    const fx = layout.fx, st = layout.state;
    if (!fx || !st || !st.pos) return null;
    let best = null, bd = W_FX_HIT(layout);
    for (let ci = 0; ci < 2; ci++) {
      for (let i = 0; i < 4; i++) {
        const p = fxPlanePoint(layout, ci, i, st.pos[ci][i], st.pos);
        const d = Math.hypot(px - p.x, py - p.y);
        if (d < bd) { bd = d; best = { r: 10 + ci * 4 + i, c: 0 }; }
      }
    }
    return best;
  }
  if (gameId === 'ninemens') {
    let best = null, bd = cell * 0.52;
    for (let i = 0; i < 24; i++) {
      const x = ox + NM_PTS[i][1] * cell, y = oy + NM_PTS[i][0] * cell;
      const d = Math.hypot(px - x, py - y);
      if (d < bd) { bd = d; best = { r: NM_PTS[i][0], c: NM_PTS[i][1] }; }
    }
    return best;
  }
  if (gameId === 'mancala') {
    const { ox, sw, pitW } = layout;
    if (px < ox + sw || px > ox + sw + 6 * pitW) return null;
    const c = Math.floor((px - ox - sw) / pitW);
    if (c < 0 || c > 5) return null;
    const r = py < layout.H / 2 ? 0 : 1;
    return { r, c };
  }
  if (gameId === 'dots') {
    const st = layout.state;
    let best = -1, bd = cell * 0.42;
    for (let e = 0; e < 40; e++) {
      if (st && st.h && st.v) {
        const drawn = e < 20 ? st.h[Math.floor(e / 4)][e % 4] : st.v[Math.floor((e - 20) / 5)][(e - 20) % 5];
        if (drawn) continue;
      }
      const seg = dotsEdgeSeg(layout, e);
      const d = distToSeg(px, py, seg.x1, seg.y1, seg.x2, seg.y2);
      if (d < bd) { bd = d; best = e; }
    }
    if (best < 0) return null;
    return { r: best, c: 0 };
  }
  if (gameId === 'tictactoe') {
    const c = Math.floor((px - ox) / cell), r = Math.floor((py - oy) / cell);
    if (r < 0 || r > 2 || c < 0 || c > 2) return null;
    return { r, c };
  }
  if (layout.type === 'cell') {
    const c = Math.floor((px - ox) / cell);
    const r = Math.floor((py - oy) / cell);
    if (r < 0 || r > 7 || c < 0 || c > 7) return null;
    return { r, c };
  }
  const c = Math.round((px - ox) / cell);
  const r = Math.round((py - oy) / cell);
  const rows = gameId === 'xiangqi' ? 10 : (gameId === 'go' ? 19 : 15);
  const cols = gameId === 'xiangqi' ? 9 : (gameId === 'go' ? 19 : 15);
  if (r < 0 || r >= rows || c < 0 || c >= cols) return null;
  const dx = px - (ox + c * cell), dy = py - (oy + r * cell);
  if (Math.hypot(dx, dy) > cell * 0.56) return null;
  return { r, c };
}

function pos(layout, r, c) {
  return { x: layout.ox + c * layout.cell, y: layout.oy + r * layout.cell };
}

function wood(ctx, W, H, c1, c2) {
  const g = ctx.createLinearGradient(0, 0, W, H);
  g.addColorStop(0, c1);
  g.addColorStop(1, c2);
  ctx.fillStyle = g;
  ctx.fillRect(0, 0, W, H);
  ctx.save();
  ctx.globalAlpha = 0.06;
  ctx.strokeStyle = '#5b3a17';
  ctx.lineWidth = 1;
  for (let i = 0; i < 14; i++) {
    const y = (H / 14) * i + 3;
    ctx.beginPath();
    ctx.moveTo(0, y);
    ctx.bezierCurveTo(W * 0.3, y + 5, W * 0.6, y - 5, W, y + 2);
    ctx.stroke();
  }
  ctx.restore();
}

function drawStone(ctx, x, y, r, color, alpha) {
  ctx.save();
  if (alpha != null) ctx.globalAlpha = alpha;
  ctx.beginPath();
  ctx.arc(x, y + r * 0.12, r, 0, Math.PI * 2);
  ctx.fillStyle = 'rgba(20,10,0,.28)';
  ctx.fill();
  const g = ctx.createRadialGradient(x - r * 0.32, y - r * 0.36, r * 0.1, x, y, r * 1.05);
  if (color === 'b' || color === 1) {
    g.addColorStop(0, '#6a6a6a');
    g.addColorStop(0.45, '#2a2a2a');
    g.addColorStop(1, '#080808');
  } else {
    g.addColorStop(0, '#ffffff');
    g.addColorStop(0.55, '#f4eee0');
    g.addColorStop(1, '#c9c0ac');
  }
  ctx.beginPath();
  ctx.arc(x, y, r, 0, Math.PI * 2);
  ctx.fillStyle = g;
  ctx.fill();
  ctx.restore();
}

function ring(ctx, x, y, r, color, width, glow) {
  ctx.save();
  if (glow) { ctx.shadowColor = color; ctx.shadowBlur = 12; }
  ctx.strokeStyle = color;
  ctx.lineWidth = width;
  ctx.beginPath();
  ctx.arc(x, y, r, 0, Math.PI * 2);
  ctx.stroke();
  ctx.restore();
}

function arrow(ctx, x1, y1, x2, y2, color, width) {
  ctx.save();
  const dx = x2 - x1, dy = y2 - y1;
  const len = Math.hypot(dx, dy) || 1;
  const ux = dx / len, uy = dy / len;
  const startX = x1 + ux * width * 1.6, startY = y1 + uy * width * 1.6;
  const endX = x2 - ux * width * 2.2, endY = y2 - uy * width * 2.2;
  ctx.strokeStyle = color;
  ctx.fillStyle = color;
  ctx.lineWidth = width;
  ctx.lineCap = 'round';
  ctx.globalAlpha = 0.88;
  ctx.beginPath();
  ctx.moveTo(startX, startY);
  ctx.lineTo(endX, endY);
  ctx.stroke();
  const ah = width * 3.6;
  ctx.beginPath();
  ctx.moveTo(x2 - ux * width * 0.6, y2 - uy * width * 0.6);
  ctx.lineTo(endX - uy * ah, endY + ux * ah);
  ctx.lineTo(endX + uy * ah, endY - ux * ah);
  ctx.closePath();
  ctx.fill();
  ctx.restore();
}

function corners(ctx, x, y, half, color, len, width) {
  ctx.save();
  ctx.strokeStyle = color;
  ctx.lineWidth = width;
  ctx.lineCap = 'round';
  const pts = [
    [x - half, y - half, 1, 1], [x + half, y - half, -1, 1],
    [x - half, y + half, 1, -1], [x + half, y + half, -1, -1],
  ];
  for (const [px, py, sx, sy] of pts) {
    ctx.beginPath();
    ctx.moveTo(px + sx * len, py);
    ctx.lineTo(px, py);
    ctx.lineTo(px, py + sy * len);
    ctx.stroke();
  }
  ctx.restore();
}

function markLast(ctx, x, y, r, color) {
  ctx.save();
  ctx.beginPath();
  ctx.arc(x, y, Math.max(2.5, r * 0.22), 0, Math.PI * 2);
  ctx.fillStyle = color === 'b' ? '#e6b45c' : '#b23a2e';
  ctx.fill();
  ctx.restore();
}

function drawHintPoint(ctx, x, y, r, color) {
  ctx.save();
  ctx.globalAlpha = 0.95;
  ring(ctx, x, y, r, color, Math.max(2.5, r * 0.16), true);
  ring(ctx, x, y, r * 1.32, color, 1.2, false);
  ctx.restore();
}

// 翻转棋盘时整个画布已做上下镜像，文字需要局部再翻一次才正立
function upright(ctx, flip, text, x, y, stroke) {
  if (!flip) { if (stroke) ctx.strokeText(text, x, y); else ctx.fillText(text, x, y); return; }
  ctx.save();
  ctx.translate(x, y);
  ctx.scale(1, -1);
  if (stroke) ctx.strokeText(text, 0, 0); else ctx.fillText(text, 0, 0);
  ctx.restore();
}

// ================= 五子棋 =================
function drawGomoku(ctx, layout, snapshot, ui) {
  const { W, H, cell, ox, oy } = layout;
  const st = snapshot.state;
  wood(ctx, W, H, '#e9cf9c', '#d3ac70');
  ctx.save();
  ctx.strokeStyle = 'rgba(74,46,18,.55)';
  ctx.lineWidth = 1;
  for (let i = 0; i < 15; i++) {
    const p = ox + i * cell;
    ctx.beginPath(); ctx.moveTo(ox, p); ctx.lineTo(ox + 14 * cell, p); ctx.stroke();
    ctx.beginPath(); ctx.moveTo(p, oy); ctx.lineTo(p, oy + 14 * cell); ctx.stroke();
  }
  ctx.strokeStyle = 'rgba(74,46,18,.8)';
  ctx.lineWidth = 2;
  ctx.strokeRect(ox, oy, 14 * cell, 14 * cell);
  ctx.fillStyle = 'rgba(60,38,14,.75)';
  for (const sy of [3, 7, 11]) for (const sx of [3, 7, 11]) {
    ctx.beginPath();
    ctx.arc(ox + sx * cell, oy + sy * cell, Math.max(2, cell * 0.1), 0, Math.PI * 2);
    ctx.fill();
  }
  ctx.restore();
  const R = cell * 0.42;
  for (let y = 0; y < 15; y++) for (let x = 0; x < 15; x++) {
    const v = st.board[y][x];
    if (!v) continue;
    drawStone(ctx, ox + x * cell, oy + y * cell, R, v === 1 ? 'b' : 'w');
  }
  if (ui.hover && st.board[ui.hover.r][ui.hover.c] === 0 && !st.over) {
    drawStone(ctx, ox + ui.hover.c * cell, oy + ui.hover.r * cell, R, ui.hover.color, 0.35);
  }
  if (st.lastMove && st.lastMove.x >= 0) {
    markLast(ctx, ox + st.lastMove.x * cell, oy + st.lastMove.y * cell, R, st.lastMove.color);
  }
  if (ui.hintMove && ui.hintMove.x != null) {
    drawHintPoint(ctx, ox + ui.hintMove.x * cell, oy + ui.hintMove.y * cell, R * 1.25, '#c9352a');
  }
}

// ================= 围棋 =================
function drawGo(ctx, layout, snapshot, ui) {
  const { W, H, cell, ox, oy } = layout;
  const st = snapshot.state;
  wood(ctx, W, H, '#e6c48c', '#cc9e5f');
  ctx.save();
  ctx.strokeStyle = 'rgba(52,34,12,.62)';
  ctx.lineWidth = 1;
  for (let i = 0; i < 19; i++) {
    const p = ox + i * cell;
    ctx.beginPath(); ctx.moveTo(ox, p); ctx.lineTo(ox + 18 * cell, p); ctx.stroke();
    ctx.beginPath(); ctx.moveTo(p, oy); ctx.lineTo(p, oy + 18 * cell); ctx.stroke();
  }
  ctx.strokeStyle = 'rgba(52,34,12,.85)';
  ctx.lineWidth = 2;
  ctx.strokeRect(ox, oy, 18 * cell, 18 * cell);
  ctx.fillStyle = 'rgba(45,28,10,.8)';
  for (const sy of [3, 9, 15]) for (const sx of [3, 9, 15]) {
    ctx.beginPath();
    ctx.arc(ox + sx * cell, oy + sy * cell, Math.max(2, cell * 0.11), 0, Math.PI * 2);
    ctx.fill();
  }
  ctx.restore();
  const R = cell * 0.46;
  for (let y = 0; y < 19; y++) for (let x = 0; x < 19; x++) {
    const v = st.board[y][x];
    if (!v) continue;
    drawStone(ctx, ox + x * cell, oy + y * cell, R, v === 1 ? 'b' : 'w');
  }
  if (ui.hover && st.board[ui.hover.r][ui.hover.c] === 0 && !st.over) {
    drawStone(ctx, ox + ui.hover.c * cell, oy + ui.hover.r * cell, R, ui.hover.color, 0.32);
  }
  if (st.lastMove && st.lastMove.x != null && !st.lastMove.pass) {
    markLast(ctx, ox + st.lastMove.x * cell, oy + st.lastMove.y * cell, R, st.lastMove.color);
  }
  if (ui.hintMove && ui.hintMove.x != null) {
    drawHintPoint(ctx, ox + ui.hintMove.x * cell, oy + ui.hintMove.y * cell, R * 1.2, '#c9352a');
  }
  if (st.ko) {
    const kx = ox + st.ko[0] * cell, ky = oy + st.ko[1] * cell;
    ctx.save();
    ctx.strokeStyle = 'rgba(178,58,46,.8)';
    ctx.lineWidth = 1.5;
    const s = cell * 0.22;
    ctx.strokeRect(kx - s, ky - s, s * 2, s * 2);
    ctx.restore();
  }
}

// ================= 中国象棋 =================
function drawXiangqi(ctx, layout, snapshot, ui, flip) {
  const { W, H, cell, ox, oy } = layout;
  const st = snapshot.state;
  wood(ctx, W, H, '#eed6a5', '#ddba7d');
  ctx.save();
  // 外框
  ctx.strokeStyle = 'rgba(92,54,20,.85)';
  ctx.lineWidth = 2.5;
  ctx.strokeRect(ox - cell * 0.5, oy - cell * 0.5, cell * 9, cell * 10);
  ctx.lineWidth = 1.2;
  ctx.strokeRect(ox - cell * 0.34, oy - cell * 0.34, cell * 8.68, cell * 9.68);
  // 网格
  ctx.strokeStyle = 'rgba(92,54,20,.62)';
  ctx.lineWidth = 1.1;
  for (let r = 0; r < 10; r++) {
    const y = oy + r * cell;
    ctx.beginPath(); ctx.moveTo(ox, y); ctx.lineTo(ox + 8 * cell, y); ctx.stroke();
  }
  for (let c = 0; c < 9; c++) {
    const x = ox + c * cell;
    if (c === 0 || c === 8) {
      ctx.beginPath(); ctx.moveTo(x, oy); ctx.lineTo(x, oy + 9 * cell); ctx.stroke();
    } else {
      ctx.beginPath(); ctx.moveTo(x, oy); ctx.lineTo(x, oy + 4 * cell); ctx.stroke();
      ctx.beginPath(); ctx.moveTo(x, oy + 5 * cell); ctx.lineTo(x, oy + 9 * cell); ctx.stroke();
    }
  }
  // 九宫斜线
  ctx.beginPath();
  ctx.moveTo(ox + 3 * cell, oy); ctx.lineTo(ox + 5 * cell, oy + 2 * cell);
  ctx.moveTo(ox + 5 * cell, oy); ctx.lineTo(ox + 3 * cell, oy + 2 * cell);
  ctx.moveTo(ox + 3 * cell, oy + 7 * cell); ctx.lineTo(ox + 5 * cell, oy + 9 * cell);
  ctx.moveTo(ox + 5 * cell, oy + 7 * cell); ctx.lineTo(ox + 3 * cell, oy + 9 * cell);
  ctx.stroke();
  // 楚河汉界
  ctx.fillStyle = 'rgba(92,54,20,.55)';
  ctx.font = 'bold ' + Math.round(cell * 0.58) + 'px ' + KAI;
  ctx.textAlign = 'center';
  ctx.textBaseline = 'middle';
  upright(ctx, flip, '楚  河', ox + 2 * cell, oy + 4.5 * cell);
  upright(ctx, flip, '汉  界', ox + 6 * cell, oy + 4.5 * cell);
  ctx.restore();

  const R = cell * 0.43;
  // 上一步 / 选中 / 提示
  const last = st.lastMove;
  if (last && last.from) {
    for (const q of [last.from, last.to]) {
      const p = pos(layout, q[0], q[1]);
      corners(ctx, p.x, p.y, R * 1.08, 'rgba(194,160,97,.95)', R * 0.36, 2.4);
    }
  }
  if (ui.selected) {
    const p = pos(layout, ui.selected.from[0], ui.selected.from[1]);
    ring(ctx, p.x, p.y, R * 1.16, '#c2a061', 3, true);
  }
  if (ui.targets) {
    for (const t of ui.targets) {
      const p = pos(layout, t.r, t.c);
      if (t.capture) ring(ctx, p.x, p.y, R * 1.16, 'rgba(178,58,46,.85)', 3, false);
      else {
        ctx.save();
        ctx.beginPath();
        ctx.arc(p.x, p.y, R * 0.3, 0, Math.PI * 2);
        ctx.fillStyle = 'rgba(178,58,46,.72)';
        ctx.fill();
        ctx.restore();
      }
    }
  }
  // 棋子
  for (let r = 0; r < 10; r++) for (let c = 0; c < 9; c++) {
    const p = st.board[r][c];
    if (!p) continue;
    const x = ox + c * cell, y = oy + r * cell;
    const color = p[0];
    const type = p[1];
    const isRed = color === 'r';
    ctx.save();
    ctx.beginPath();
    ctx.arc(x, y + R * 0.12, R, 0, Math.PI * 2);
    ctx.fillStyle = 'rgba(50,25,5,.28)';
    ctx.fill();
    const g = ctx.createRadialGradient(x - R * 0.3, y - R * 0.34, R * 0.1, x, y, R);
    g.addColorStop(0, '#fffaf0');
    g.addColorStop(0.7, '#f3e6c8');
    g.addColorStop(1, '#dfc99d');
    ctx.beginPath();
    ctx.arc(x, y, R, 0, Math.PI * 2);
    ctx.fillStyle = g;
    ctx.fill();
    ctx.lineWidth = Math.max(1.5, R * 0.09);
    ctx.strokeStyle = isRed ? '#a82a1f' : '#24211c';
    ctx.stroke();
    ctx.beginPath();
    ctx.arc(x, y, R * 0.8, 0, Math.PI * 2);
    ctx.lineWidth = 1;
    ctx.strokeStyle = isRed ? 'rgba(168,42,31,.55)' : 'rgba(36,33,28,.5)';
    ctx.stroke();
    const names = XQ_NAMES[type] || ['?', '?'];
    ctx.font = 'bold ' + Math.round(R * 1.18) + 'px ' + KAI;
    ctx.textAlign = 'center';
    ctx.textBaseline = 'middle';
    ctx.fillStyle = isRed ? '#a82a1f' : '#24211c';
    upright(ctx, flip, names[isRed ? 0 : 1], x, y + (flip ? -R * 0.06 : R * 0.06));
    ctx.restore();
  }
  if (st.check) {
    for (let r = 0; r < 10; r++) for (let c = 0; c < 9; c++) {
      if (st.board[r][c] === st.check + 'K') {
        const p = pos(layout, r, c);
        ring(ctx, p.x, p.y, R * 1.22, 'rgba(210,60,45,.9)', 3, true);
      }
    }
  }
  // 提示箭头
  if (ui.hintMove && ui.hintMove.from) {
    const a = pos(layout, ui.hintMove.from[0], ui.hintMove.from[1]);
    const b = pos(layout, ui.hintMove.to[0], ui.hintMove.to[1]);
    arrow(ctx, a.x, a.y, b.x, b.y, '#c9352a', Math.max(2.5, cell * 0.07));
    drawHintPoint(ctx, a.x, a.y, R * 1.18, '#c9352a');
    drawHintPoint(ctx, b.x, b.y, R * 1.18, '#c9352a');
  }
}

// ================= 国际象棋 =================
function drawChess(ctx, layout, snapshot, ui, flip) {
  const { W, H, cell } = layout;
  const st = snapshot.state;
  const light = '#f0e3c9', dark = '#94704c';
  for (let r = 0; r < 8; r++) for (let c = 0; c < 8; c++) {
    ctx.fillStyle = (r + c) % 2 === 0 ? light : dark;
    ctx.fillRect(c * cell, r * cell, cell + 0.5, cell + 0.5);
  }
  // 坐标
  ctx.save();
  ctx.font = Math.round(cell * 0.2) + 'px ' + SANS;
  ctx.textAlign = 'center';
  ctx.textBaseline = 'middle';
  for (let i = 0; i < 8; i++) {
    ctx.fillStyle = 'rgba(40,28,16,.55)';
    upright(ctx, flip, 'abcdefgh'[i], (i + 0.5) * cell, H - cell * 0.2);
    upright(ctx, flip, String(8 - i), cell * 0.22, (i + 0.5) * cell);
  }
  ctx.restore();
  // 上一步
  if (st.lastMove && st.lastMove.from) {
    ctx.save();
    ctx.fillStyle = 'rgba(230,180,80,.38)';
    for (const q of [st.lastMove.from, st.lastMove.to]) {
      ctx.fillRect(q[1] * cell, q[0] * cell, cell, cell);
    }
    ctx.restore();
  }
  if (ui.selected) {
    ctx.save();
    ctx.fillStyle = 'rgba(230,180,80,.5)';
    ctx.fillRect(ui.selected.from[1] * cell, ui.selected.from[0] * cell, cell, cell);
    ctx.strokeStyle = 'rgba(194,160,97,1)';
    ctx.lineWidth = 3;
    ctx.strokeRect(ui.selected.from[1] * cell + 1.5, ui.selected.from[0] * cell + 1.5, cell - 3, cell - 3);
    ctx.restore();
  }
  if (ui.targets) {
    for (const t of ui.targets) {
      const cx = (t.c + 0.5) * cell, cy = (t.r + 0.5) * cell;
      if (t.capture) ring(ctx, cx, cy, cell * 0.44, 'rgba(178,58,46,.85)', 3.2, false);
      else {
        ctx.save();
        ctx.beginPath();
        ctx.arc(cx, cy, cell * 0.15, 0, Math.PI * 2);
        ctx.fillStyle = 'rgba(178,58,46,.62)';
        ctx.fill();
        ctx.restore();
      }
    }
  }
  // 被将军的王
  if (st.check) {
    for (let r = 0; r < 8; r++) for (let c = 0; c < 8; c++) {
      if (st.board[r][c] === st.check + 'K') {
        const g = ctx.createRadialGradient((c + 0.5) * cell, (r + 0.5) * cell, cell * 0.1, (c + 0.5) * cell, (r + 0.5) * cell, cell * 0.62);
        g.addColorStop(0, 'rgba(214,60,45,.85)');
        g.addColorStop(1, 'rgba(214,60,45,0)');
        ctx.fillStyle = g;
        ctx.fillRect(c * cell, r * cell, cell, cell);
      }
    }
  }
  // 棋子
  ctx.save();
  ctx.font = Math.round(cell * 0.84) + 'px ' + SYMBOL;
  ctx.textAlign = 'center';
  ctx.textBaseline = 'middle';
  for (let r = 0; r < 8; r++) for (let c = 0; c < 8; c++) {
    const p = st.board[r][c];
    if (!p) continue;
    const glyph = CHESS_GLYPH[p[1]];
    const x = (c + 0.5) * cell, y = (r + 0.5) * cell + cell * 0.03;
    ctx.save();
    ctx.fillStyle = 'rgba(20,12,4,.28)';
    upright(ctx, flip, glyph, x + cell * 0.03, y + cell * 0.05);
    if (p[0] === 'w') {
      ctx.lineWidth = Math.max(1, cell * 0.03);
      ctx.strokeStyle = '#4a3726';
      ctx.lineJoin = 'round';
      upright(ctx, flip, glyph, x, y, true);
      ctx.fillStyle = '#fdf7e8';
      upright(ctx, flip, glyph, x, y);
    } else {
      ctx.fillStyle = '#231a12';
      upright(ctx, flip, glyph, x, y);
    }
    ctx.restore();
  }
  ctx.restore();
  // 提示箭头
  if (ui.hintMove && ui.hintMove.from) {
    const a = { x: (ui.hintMove.from[1] + 0.5) * cell, y: (ui.hintMove.from[0] + 0.5) * cell };
    const b = { x: (ui.hintMove.to[1] + 0.5) * cell, y: (ui.hintMove.to[0] + 0.5) * cell };
    arrow(ctx, a.x, a.y, b.x, b.y, '#c9352a', Math.max(2.5, cell * 0.07));
    ring(ctx, a.x, a.y, cell * 0.45, '#c9352a', 3, true);
    ring(ctx, b.x, b.y, cell * 0.45, '#c9352a', 3, true);
  }
}

// ================= 国际跳棋 =================
function drawDraughts(ctx, layout, snapshot, ui, flip) {
  const { W, H, cell } = layout;
  const st = snapshot.state;
  const light = '#efe3c8', dark = '#31514a';
  for (let r = 0; r < 8; r++) for (let c = 0; c < 8; c++) {
    ctx.fillStyle = (r + c) % 2 === 0 ? light : dark;
    ctx.fillRect(c * cell, r * cell, cell + 0.5, cell + 0.5);
  }
  // 上一步
  if (st.lastMove && st.lastMove.from) {
    ctx.save();
    ctx.fillStyle = 'rgba(230,190,100,.32)';
    const q = st.lastMove.from;
    ctx.fillRect(q[1] * cell, q[0] * cell, cell, cell);
    if (st.lastMove.path) {
      for (const p of st.lastMove.path) ctx.fillRect(p[1] * cell, p[0] * cell, cell, cell);
    }
    ctx.restore();
  }
  if (ui.selected) {
    const q = ui.selected.from;
    ctx.save();
    ctx.strokeStyle = '#e0b866';
    ctx.lineWidth = 3;
    ctx.strokeRect(q[1] * cell + 2, q[0] * cell + 2, cell - 4, cell - 4);
    ctx.restore();
  }
  if (ui.targets) {
    for (const t of ui.targets) {
      const cx = (t.c + 0.5) * cell, cy = (t.r + 0.5) * cell;
      ctx.save();
      ctx.beginPath();
      ctx.arc(cx, cy, cell * 0.17, 0, Math.PI * 2);
      ctx.fillStyle = 'rgba(178,58,46,.75)';
      ctx.fill();
      ctx.restore();
    }
  }
  const R = cell * 0.36;
  for (let r = 0; r < 8; r++) for (let c = 0; c < 8; c++) {
    const p = st.board[r][c];
    if (!p) continue;
    const x = (c + 0.5) * cell, y = (r + 0.5) * cell;
    const isWhite = p === 'w' || p === 'W';
    const isKing = p === 'B' || p === 'W';
    ctx.save();
    ctx.beginPath();
    ctx.arc(x, y + R * 0.14, R, 0, Math.PI * 2);
    ctx.fillStyle = 'rgba(0,0,0,.3)';
    ctx.fill();
    const g = ctx.createRadialGradient(x - R * 0.32, y - R * 0.34, R * 0.1, x, y, R * 1.05);
    if (isWhite) {
      g.addColorStop(0, '#fffdf5');
      g.addColorStop(0.6, '#f1e8d2');
      g.addColorStop(1, '#c9bc9e');
    } else {
      g.addColorStop(0, '#5c5c5c');
      g.addColorStop(0.5, '#2c2c2c');
      g.addColorStop(1, '#0d0d0d');
    }
    ctx.beginPath();
    ctx.arc(x, y, R, 0, Math.PI * 2);
    ctx.fillStyle = g;
    ctx.fill();
    ctx.lineWidth = Math.max(1.2, R * 0.09);
    ctx.strokeStyle = isWhite ? 'rgba(90,70,40,.55)' : 'rgba(230,200,140,.4)';
    ctx.stroke();
    ctx.beginPath();
    ctx.arc(x, y, R * 0.72, 0, Math.PI * 2);
    ctx.lineWidth = 1;
    ctx.strokeStyle = isWhite ? 'rgba(120,95,55,.35)' : 'rgba(230,200,140,.25)';
    ctx.stroke();
    if (isKing) {
      ctx.font = 'bold ' + Math.round(R * 1.05) + 'px ' + SYMBOL;
      ctx.textAlign = 'center';
      ctx.textBaseline = 'middle';
      ctx.fillStyle = isWhite ? '#9a6a24' : '#e6bd6a';
      upright(ctx, flip, '♛', x, y + R * 0.05);
    }
    ctx.restore();
  }
  if (ui.hintMove && ui.hintMove.from) {
    const pts = [ui.hintMove.from].concat(ui.hintMove.path || []);
    for (let i = 0; i < pts.length - 1; i++) {
      const a = { x: (pts[i][1] + 0.5) * cell, y: (pts[i][0] + 0.5) * cell };
      const b = { x: (pts[i + 1][1] + 0.5) * cell, y: (pts[i + 1][0] + 0.5) * cell };
      arrow(ctx, a.x, a.y, b.x, b.y, '#c9352a', Math.max(2.5, cell * 0.07));
    }
    for (const q of pts) {
      ring(ctx, (q[1] + 0.5) * cell, (q[0] + 0.5) * cell, cell * 0.44, '#c9352a', 3, true);
    }
  }
}

// ================= 黑白棋 =================
function drawReversi(ctx, layout, snapshot, ui) {
  const { W, H, cell } = layout;
  const st = snapshot.state;
  const g = ctx.createLinearGradient(0, 0, W, H);
  g.addColorStop(0, '#2f7a5c'); g.addColorStop(1, '#1b5440');
  ctx.fillStyle = g; ctx.fillRect(0, 0, W, H);
  ctx.save();
  ctx.strokeStyle = 'rgba(10, 38, 28, .55)';
  ctx.lineWidth = Math.max(1, W / 430);
  for (let i = 0; i <= 8; i++) {
    ctx.beginPath(); ctx.moveTo(i * cell, 0); ctx.lineTo(i * cell, H); ctx.stroke();
    ctx.beginPath(); ctx.moveTo(0, i * cell); ctx.lineTo(W, i * cell); ctx.stroke();
  }
  ctx.fillStyle = 'rgba(8, 30, 22, .65)';
  for (const [r, c] of [[2, 2], [2, 6], [6, 2], [6, 6]]) {
    ctx.beginPath(); ctx.arc((c + 0.5) * cell, (r + 0.5) * cell, cell * 0.06, 0, Math.PI * 2); ctx.fill();
  }
  ctx.restore();
  const R = cell * 0.4;
  for (let r = 0; r < 8; r++) for (let c = 0; c < 8; c++) {
    const v = st.board[r][c];
    if (!v) continue;
    drawStone(ctx, (c + 0.5) * cell, (r + 0.5) * cell, R, v === 1 ? 'b' : 'w');
  }
  const lm = st.lastMove;
  if (lm) ring(ctx, (lm.x + 0.5) * cell, (lm.y + 0.5) * cell, R * 1.14, '#ffd98a', Math.max(1.8, cell * 0.05), true);
  if (ui.hintMove && ui.hintMove.x != null) {
    drawHintPoint(ctx, (ui.hintMove.x + 0.5) * cell, (ui.hintMove.y + 0.5) * cell, R * 1.25, '#ffd98a');
  }
}

// ================= 四子棋 =================
function drawConnect4(ctx, layout, snapshot, ui) {
  const { W, H, cell } = layout;
  const st = snapshot.state;
  const g = ctx.createLinearGradient(0, 0, 0, H);
  g.addColorStop(0, '#2e4d7d'); g.addColorStop(1, '#1b3054');
  ctx.fillStyle = g; ctx.fillRect(0, 0, W, H);
  const R = cell * 0.37;
  for (let r = 0; r < 6; r++) for (let c = 0; c < 7; c++) {
    const cx = (c + 0.5) * cell, cy = (r + 0.5) * cell;
    ctx.save();
    ctx.beginPath(); ctx.arc(cx, cy, R, 0, Math.PI * 2);
    ctx.fillStyle = '#0d1a2e'; ctx.fill();
    ctx.lineWidth = Math.max(1.5, cell * 0.05);
    ctx.strokeStyle = 'rgba(140, 182, 235, .42)'; ctx.stroke();
    const ig = ctx.createRadialGradient(cx - R * 0.3, cy - R * 0.3, R * 0.1, cx, cy, R);
    ig.addColorStop(0, 'rgba(0, 0, 0, 0)'); ig.addColorStop(1, 'rgba(0, 0, 0, .45)');
    ctx.beginPath(); ctx.arc(cx, cy, R * 0.93, 0, Math.PI * 2); ctx.fillStyle = ig; ctx.fill();
    const v = st.board[r][c];
    if (v) {
      const cg = ctx.createRadialGradient(cx - R * 0.32, cy - R * 0.36, R * 0.12, cx, cy, R * 0.92);
      if (v === 1) { cg.addColorStop(0, '#ff9c8b'); cg.addColorStop(0.5, '#e2432f'); cg.addColorStop(1, '#8b180f'); }
      else { cg.addColorStop(0, '#8a93a5'); cg.addColorStop(0.5, '#2c3442'); cg.addColorStop(1, '#0a0e16'); }
      ctx.beginPath(); ctx.arc(cx, cy, R * 0.9, 0, Math.PI * 2); ctx.fillStyle = cg; ctx.fill();
      ctx.beginPath(); ctx.ellipse(cx - R * 0.3, cy - R * 0.36, R * 0.26, R * 0.15, -0.6, 0, Math.PI * 2);
      ctx.fillStyle = 'rgba(255, 255, 255, .3)'; ctx.fill();
    }
    ctx.restore();
  }
  const lm = st.lastMove;
  if (lm) ring(ctx, (lm.x + 0.5) * cell, (lm.y + 0.5) * cell, R * 1.04, '#ffe08a', Math.max(2, cell * 0.05), true);
  if (ui.hintMove && ui.hintMove.col != null) {
    const c = ui.hintMove.col;
    let r = 0; while (r < 6 && st.board[r][c] !== 0) r++;
    if (r < 6) drawHintPoint(ctx, (c + 0.5) * cell, (r + 0.5) * cell, R * 1.02, '#ffe08a');
  }
  if (ui.hover && ui.hover.col != null && !st.over) {
    const c = ui.hover.col;
    let r = 0; while (r < 6 && st.board[r][c] !== 0) r++;
    if (r < 6) {
      ctx.save(); ctx.globalAlpha = 0.4;
      ctx.beginPath(); ctx.arc((c + 0.5) * cell, (r + 0.5) * cell, R * 0.9, 0, Math.PI * 2);
      ctx.fillStyle = st.turn === 'r' ? '#ff6b55' : '#5b6b86'; ctx.fill(); ctx.restore();
    }
  }
}

// ================= 斗兽棋 =================
const DS_NAMES = { 1: '鼠', 2: '猫', 3: '狗', 4: '狼', 5: '豹', 6: '虎', 7: '狮', 8: '象' };
function dsWater(r, c) { return r >= 3 && r <= 5 && ((c >= 1 && c <= 2) || (c >= 4 && c <= 5)); }
function dsDen(r, c) { if (r === 8 && c === 3) return 'r'; if (r === 0 && c === 3) return 'b'; return 0; }
function dsTrap(r, c) {
  if ((r === 8 && (c === 2 || c === 4)) || (r === 7 && c === 3)) return 'r';
  if ((r === 0 && (c === 2 || c === 4)) || (r === 1 && c === 3)) return 'b';
  return 0;
}

function drawDouShouQi(ctx, layout, snapshot, ui) {
  const { W, H, cell, ox, oy } = layout;
  const st = snapshot.state;
  wood(ctx, W, H, '#ead9b0', '#d5ba84');
  // 特殊格：河、陷阱、兽穴
  ctx.save();
  for (let r = 0; r < 9; r++) for (let c = 0; c < 7; c++) {
    const x = ox + c * cell, y = oy + r * cell;
    if (dsWater(r, c)) {
      const wg = ctx.createLinearGradient(x, y, x, y + cell);
      wg.addColorStop(0, '#86c8e2'); wg.addColorStop(1, '#4d9cc4');
      ctx.fillStyle = wg; ctx.fillRect(x, y, cell, cell);
    } else if (dsTrap(r, c)) {
      const tc = dsTrap(r, c) === 'r' ? 'rgba(186, 74, 52, .32)' : 'rgba(46, 60, 92, .3)';
      ctx.fillStyle = tc; ctx.fillRect(x, y, cell, cell);
      ctx.strokeStyle = dsTrap(r, c) === 'r' ? 'rgba(150, 46, 30, .55)' : 'rgba(30, 42, 72, .5)';
      ctx.lineWidth = Math.max(1, cell * 0.025);
      for (let k = -1; k < 2; k++) {
        ctx.beginPath(); ctx.moveTo(x + cell * (0.12 + k * 0.34), y + cell * 0.88);
        ctx.lineTo(x + cell * (0.46 + k * 0.34), y + cell * 0.12); ctx.stroke();
      }
    } else if (dsDen(r, c)) {
      ctx.fillStyle = dsDen(r, c) === 'r' ? 'rgba(186, 58, 46, .4)' : 'rgba(40, 54, 86, .38)';
      ctx.fillRect(x, y, cell, cell);
    }
  }
  ctx.fillStyle = 'rgba(18, 72, 104, .55)';
  ctx.font = 'bold ' + Math.round(cell * 0.46) + 'px ' + KAI;
  ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
  ctx.fillText('河', ox + 1.5 * cell, oy + 4.5 * cell);
  ctx.fillText('河', ox + 4.5 * cell, oy + 4.5 * cell);
  for (let r = 0; r < 9; r++) for (let c = 0; c < 7; c++) {
    if (!dsDen(r, c)) continue;
    ctx.fillStyle = dsDen(r, c) === 'r' ? 'rgba(140, 34, 24, .62)' : 'rgba(26, 38, 66, .6)';
    ctx.font = 'bold ' + Math.round(cell * 0.36) + 'px ' + KAI;
    ctx.fillText('穴', ox + (c + 0.5) * cell, oy + (r + 0.5) * cell);
  }
  // 网格
  ctx.strokeStyle = 'rgba(96, 68, 30, .42)';
  ctx.lineWidth = Math.max(1, cell * 0.02);
  for (let r = 0; r <= 9; r++) { ctx.beginPath(); ctx.moveTo(ox, oy + r * cell); ctx.lineTo(ox + 7 * cell, oy + r * cell); ctx.stroke(); }
  for (let c = 0; c <= 7; c++) { ctx.beginPath(); ctx.moveTo(ox + c * cell, oy); ctx.lineTo(ox + c * cell, oy + 9 * cell); ctx.stroke(); }
  ctx.strokeStyle = 'rgba(92, 58, 22, .8)';
  ctx.lineWidth = Math.max(2, cell * 0.05);
  ctx.strokeRect(ox, oy, 7 * cell, 9 * cell);
  ctx.restore();

  const R = cell * 0.42;
  // 上一步起点 / 选中 / 目标
  const last = st.lastMove;
  if (last && last.from) {
    for (const q of [last.from, last.to]) {
      const px = ox + (q[1] + 0.5) * cell, py = oy + (q[0] + 0.5) * cell;
      corners(ctx, px, py, R * 1.08, 'rgba(194, 160, 97, .95)', R * 0.36, 2.4);
    }
  }
  if (ui.selected) {
    const px = ox + (ui.selected.from[1] + 0.5) * cell, py = oy + (ui.selected.from[0] + 0.5) * cell;
    ring(ctx, px, py, R * 1.18, '#c2a061', 3, true);
  }
  if (ui.targets) {
    for (const t of ui.targets) {
      const px = ox + (t.c + 0.5) * cell, py = oy + (t.r + 0.5) * cell;
      if (t.capture) ring(ctx, px, py, R * 1.18, 'rgba(178, 58, 46, .88)', 3, false);
      else {
        ctx.save();
        ctx.beginPath(); ctx.arc(px, py, R * 0.3, 0, Math.PI * 2);
        ctx.fillStyle = 'rgba(178, 58, 46, .72)'; ctx.fill(); ctx.restore();
      }
    }
  }
  // 棋子
  for (let r = 0; r < 9; r++) for (let c = 0; c < 7; c++) {
    const p = st.board[r][c];
    if (!p) continue;
    const isRed = p.charAt(0) === 'r';
    const lv = parseInt(p.charAt(1), 10);
    const cx = ox + (c + 0.5) * cell, cy = oy + (r + 0.5) * cell;
    ctx.save();
    ctx.beginPath(); ctx.arc(cx, cy + R * 0.1, R, 0, Math.PI * 2);
    ctx.fillStyle = 'rgba(40, 24, 8, .28)'; ctx.fill();
    const g = ctx.createRadialGradient(cx - R * 0.3, cy - R * 0.34, R * 0.1, cx, cy, R);
    g.addColorStop(0, '#fffdf4'); g.addColorStop(0.68, '#f4e8cc'); g.addColorStop(1, '#dcc596');
    ctx.beginPath(); ctx.arc(cx, cy, R, 0, Math.PI * 2); ctx.fillStyle = g; ctx.fill();
    ctx.lineWidth = Math.max(1.6, R * 0.11);
    ctx.strokeStyle = isRed ? '#b02a1e' : '#263246'; ctx.stroke();
    ctx.beginPath(); ctx.arc(cx, cy, R * 0.8, 0, Math.PI * 2);
    ctx.lineWidth = 1;
    ctx.strokeStyle = isRed ? 'rgba(176, 42, 30, .5)' : 'rgba(38, 50, 70, .48)'; ctx.stroke();
    ctx.font = 'bold ' + Math.round(R * 1.02) + 'px ' + KAI;
    ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
    ctx.fillStyle = isRed ? '#a8281c' : '#202c3e';
    ctx.fillText(DS_NAMES[lv] || '?', cx, cy + R * 0.06);
    ctx.restore();
  }
  if (ui.hintMove && ui.hintMove.from) {
    const a = { x: ox + (ui.hintMove.from[1] + 0.5) * cell, y: oy + (ui.hintMove.from[0] + 0.5) * cell };
    const b = { x: ox + (ui.hintMove.to[1] + 0.5) * cell, y: oy + (ui.hintMove.to[0] + 0.5) * cell };
    arrow(ctx, a.x, a.y, b.x, b.y, '#c9352a', Math.max(2.5, cell * 0.07));
    drawHintPoint(ctx, a.x, a.y, R * 1.2, '#c9352a');
    drawHintPoint(ctx, b.x, b.y, R * 1.2, '#c9352a');
  }
}

// ================= 中国跳棋 =================
function drawCnCheckers(ctx, layout, snapshot, ui) {
  const { W, H, cell: u } = layout;
  const st = snapshot.state;
  wood(ctx, W, H, '#e9d3a6', '#d2b27a');
  ctx.save();
  for (let r = 0; r < 17; r++) for (let c = 0; c < CN_LEN[r]; c++) {
    const p = cnPoint(layout, r, c);
    ctx.beginPath(); ctx.arc(p.x, p.y, u * 0.45, 0, Math.PI * 2);
    ctx.fillStyle = 'rgba(255, 251, 238, .62)'; ctx.fill();
    ctx.lineWidth = Math.max(0.8, u * 0.035); ctx.strokeStyle = 'rgba(120, 86, 40, .32)'; ctx.stroke();
    if (r <= 3) { ctx.beginPath(); ctx.arc(p.x, p.y, u * 0.42, 0, Math.PI * 2); ctx.fillStyle = 'rgba(186, 58, 46, .1)'; ctx.fill(); }
    else if (r >= 13) { ctx.beginPath(); ctx.arc(p.x, p.y, u * 0.42, 0, Math.PI * 2); ctx.fillStyle = 'rgba(38, 52, 74, .12)'; ctx.fill(); }
  }
  ctx.restore();
  // 棋子
  for (let r = 0; r < 17; r++) for (let c = 0; c < CN_LEN[r]; c++) {
    const v = st.board[r][c];
    if (v === '.' || !v) continue;
    const p = cnPoint(layout, r, c);
    const R = u * 0.34;
    ctx.save();
    ctx.beginPath(); ctx.arc(p.x, p.y + R * 0.14, R, 0, Math.PI * 2);
    ctx.fillStyle = 'rgba(40, 24, 8, .3)'; ctx.fill();
    const g = ctx.createRadialGradient(p.x - R * 0.34, p.y - R * 0.38, R * 0.1, p.x, p.y, R * 1.02);
    if (v === 'r') { g.addColorStop(0, '#ffb3a3'); g.addColorStop(0.45, '#d63c2b'); g.addColorStop(1, '#7e150d'); }
    else { g.addColorStop(0, '#93a0b6'); g.addColorStop(0.45, '#313c4e'); g.addColorStop(1, '#0b1018'); }
    ctx.beginPath(); ctx.arc(p.x, p.y, R, 0, Math.PI * 2); ctx.fillStyle = g; ctx.fill();
    ctx.beginPath(); ctx.ellipse(p.x - R * 0.32, p.y - R * 0.38, R * 0.28, R * 0.16, -0.6, 0, Math.PI * 2);
    ctx.fillStyle = 'rgba(255, 255, 255, .42)'; ctx.fill();
    ctx.restore();
  }
  // 上一手：起点 + 终点角标
  const lm = st.lastMove;
  if (lm && lm.from) {
    const a = cnPoint(layout, lm.from[0], lm.from[1]);
    corners(ctx, a.x, a.y, u * 0.46, 'rgba(194, 160, 97, .95)', u * 0.18, 2.2);
    const lp = lm.path && lm.path.length ? lm.path[lm.path.length - 1] : lm.from;
    const b = cnPoint(layout, lp[0], lp[1]);
    corners(ctx, b.x, b.y, u * 0.46, 'rgba(194, 160, 97, .95)', u * 0.18, 2.2);
  }
  if (ui.selected) {
    const p = cnPoint(layout, ui.selected.from[0], ui.selected.from[1]);
    ring(ctx, p.x, p.y, u * 0.46, '#c2a061', 3, true);
  }
  if (ui.targets) {
    for (const t of ui.targets) {
      const p = cnPoint(layout, t.r, t.c);
      ring(ctx, p.x, p.y, u * 0.44, 'rgba(178, 58, 46, .9)', 2.6, false);
      ctx.save(); ctx.beginPath(); ctx.arc(p.x, p.y, u * 0.12, 0, Math.PI * 2);
      ctx.fillStyle = 'rgba(178, 58, 46, .75)'; ctx.fill(); ctx.restore();
    }
  }
  if (ui.hintMove && ui.hintMove.from) {
    const a = cnPoint(layout, ui.hintMove.from[0], ui.hintMove.from[1]);
    const lp = ui.hintMove.path && ui.hintMove.path.length ? ui.hintMove.path[ui.hintMove.path.length - 1] : ui.hintMove.from;
    const b = cnPoint(layout, lp[0], lp[1]);
    arrow(ctx, a.x, a.y, b.x, b.y, '#c9352a', Math.max(2.5, u * 0.085));
    drawHintPoint(ctx, a.x, a.y, u * 0.46, '#c9352a');
    drawHintPoint(ctx, b.x, b.y, u * 0.46, '#c9352a');
  }
}

// ================= 六种新棋：几何与绘制 =================
export const NM_PTS = [
  [0, 0], [3, 0], [6, 0], [6, 3], [6, 6], [3, 6], [0, 6], [0, 3],
  [1, 1], [3, 1], [5, 1], [5, 3], [5, 5], [3, 5], [1, 5], [1, 3],
  [2, 2], [3, 2], [4, 2], [4, 3], [4, 4], [3, 4], [2, 4], [2, 3],
];
const NM_ADJ = (() => {
  const list = [];
  for (let i = 0; i < 24; i++) list.push([]);
  for (let ring = 0; ring < 3; ring++) {
    for (let i = 0; i < 8; i++) {
      const a = ring * 8 + i, b = ring * 8 + ((i + 1) % 8);
      list[a].push(b); list[b].push(a);
    }
  }
  for (const [a, b] of [[1, 9], [9, 17], [3, 11], [11, 19], [5, 13], [13, 21], [7, 15], [15, 23]]) {
    list[a].push(b); list[b].push(a);
  }
  return list;
})();
const NM_IDX = (() => {
  const m = {};
  NM_PTS.forEach(([r, c], i) => { m[r + ',' + c] = i; });
  return m;
})();
export function nmPointIndex(r, c) {
  const v = NM_IDX[r + ',' + c];
  return v == null ? -1 : v;
}

function distToSeg(px, py, x1, y1, x2, y2) {
  const dx = x2 - x1, dy = y2 - y1;
  const len2 = dx * dx + dy * dy || 1;
  let t = ((px - x1) * dx + (py - y1) * dy) / len2;
  t = Math.max(0, Math.min(1, t));
  return Math.hypot(px - (x1 + dx * t), py - (y1 + dy * t));
}

// 点格棋：边 e 的两端坐标（0..19 横边 r*4+c；20..39 竖边 20+r*5+c）
function dotsEdgeSeg(layout, e) {
  const { ox, oy, cell } = layout;
  if (e < 20) {
    const r = Math.floor(e / 4), c = e % 4;
    return { x1: ox + c * cell, y1: oy + r * cell, x2: ox + (c + 1) * cell, y2: oy + r * cell };
  }
  const k = e - 20, r = Math.floor(k / 5), c = k % 5;
  return { x1: ox + c * cell, y1: oy + r * cell, x2: ox + c * cell, y2: oy + (r + 1) * cell };
}

export function jqCamp(r, c) {
  return ((r === 2 || r === 4 || r === 7 || r === 9) && (c === 1 || c === 3)) || ((r === 3 || r === 8) && c === 2);
}
export function jqHQ(r, c) {
  return (r === 0 || r === 11) && (c === 1 || c === 3);
}
const JQ_NAMES = { S: '司令', J: '军长', Z: '师长', L: '旅长', T: '团长', Y: '营长', N: '连长', P: '排长', G: '工兵', B: '炸弹', D: '地雷', Q: '军旗' };

// 飞行棋环形航线几何：圆角正方形上均匀取 52 个格子
function fxqGeometry(W) {
  const m = W * 0.1, r = W * 0.13;
  const x0 = m, y0 = m, x1 = W - m, y1 = W - m;
  const straight = (x1 - x0) - 2 * r;
  const arc = Math.PI * r / 2;
  const L = 4 * straight + 4 * arc;
  const pathPoint = (s) => {
    let d = ((s % L) + L) % L;
    if (d <= straight) return { x: x0 + r + d, y: y0 };
    d -= straight;
    if (d <= arc) { const a = -Math.PI / 2 + d / arc * (Math.PI / 2); return { x: x1 - r + Math.cos(a) * r, y: y0 + r + Math.sin(a) * r }; }
    d -= arc;
    if (d <= straight) return { x: x1, y: y0 + r + d };
    d -= straight;
    if (d <= arc) { const a = d / arc * (Math.PI / 2); return { x: x1 - r + Math.cos(a) * r, y: y1 - r + Math.sin(a) * r }; }
    d -= arc;
    if (d <= straight) return { x: x1 - r - d, y: y1 };
    d -= straight;
    if (d <= arc) { const a = Math.PI / 2 + d / arc * (Math.PI / 2); return { x: x0 + r + Math.cos(a) * r, y: y1 - r + Math.sin(a) * r }; }
    d -= arc;
    if (d <= straight) return { x: x0, y: y1 - r - d };
    d -= straight;
    const a = Math.PI + d / arc * (Math.PI / 2);
    return { x: x0 + r + Math.cos(a) * r, y: y0 + r + Math.sin(a) * r };
  };
  const cells = [];
  for (let k = 0; k < 52; k++) cells.push(pathPoint(k / 52 * L));
  const cx = W / 2, cy = W / 2;
  const startIdx = [0, 26];
  const home = [[], []], hangar = [[], []];
  for (let ci = 0; ci < 2; ci++) {
    const sc = cells[startIdx[ci]];
    for (let k = 0; k < 6; k++) {
      const t = 0.30 + k * 0.105;
      home[ci].push({ x: sc.x + (cx - sc.x) * t, y: sc.y + (cy - sc.y) * t });
    }
    const hx = sc.x + (cx - sc.x) * 0.2, hy = sc.y + (cy - sc.y) * 0.2;
    const dx = cx - sc.x, dy = cy - sc.y, dl = Math.hypot(dx, dy) || 1;
    const px = -dy / dl, py = dx / dl, sp = W * 0.06, sp2 = W * 0.05;
    hangar[ci] = [
      { x: hx + px * sp + dx / dl * sp2, y: hy + py * sp + dy / dl * sp2 },
      { x: hx - px * sp + dx / dl * sp2, y: hy - py * sp + dy / dl * sp2 },
      { x: hx + px * sp - dx / dl * sp2, y: hy + py * sp - dy / dl * sp2 },
      { x: hx - px * sp - dx / dl * sp2, y: hy - py * sp - dy / dl * sp2 },
    ];
  }
  return { cells, home, hangar, startIdx, cr: W * 0.021, cx, cy };
}

function W_FX_HIT(layout) { return layout.W * 0.052; }

/** 返回 8 架飞机的画布坐标（供命中测试 / 调试 / 自动化测试复用）。 */
export function fxPlanePoints(layout, state) {
  const out = [];
  for (let ci = 0; ci < 2; ci++) for (let i = 0; i < 4; i++) {
    const p = fxPlanePoint(layout, ci, i, state.pos[ci][i]);
    out.push({ ci, i, x: p.x, y: p.y, pos: state.pos[ci][i] });
  }
  return out;
}

function fxPlanePoint(layout, ci, i, pos) {
  const fx = layout.fx;
  if (pos < 0) return fx.hangar[ci][i];
  if (pos <= 49) {
    const p = fx.cells[(fx.startIdx[ci] + pos) % 52];
    return { x: p.x + (i - 1.5) * fx.cr * 0.55, y: p.y + (i % 2 === 0 ? -1 : 1) * fx.cr * 0.35 };
  }
  if (pos <= 55) return fx.home[ci][pos - 50];
  const a = (ci * 4 + i) / 8 * Math.PI * 2;
  return { x: fx.cx + Math.cos(a) * layout.W * 0.052, y: fx.cy + Math.sin(a) * layout.W * 0.052 };
}

function rrect(ctx, x, y, w, h, r) {
  ctx.beginPath();
  ctx.moveTo(x + r, y);
  ctx.lineTo(x + w - r, y);
  ctx.quadraticCurveTo(x + w, y, x + w, y + r);
  ctx.lineTo(x + w, y + h - r);
  ctx.quadraticCurveTo(x + w, y + h, x + w - r, y + h);
  ctx.lineTo(x + r, y + h);
  ctx.quadraticCurveTo(x, y + h, x, y + h - r);
  ctx.lineTo(x, y + r);
  ctx.quadraticCurveTo(x, y, x + r, y);
  ctx.closePath();
}

// ================= 中国军棋 =================
function drawJunqi(ctx, layout, snapshot, ui) {
  const { W, H, cell, ox, oy } = layout;
  const st = snapshot.state;
  wood(ctx, W, H, '#eedcb2', '#d9bf8a');
  ctx.save();
  // 棋盘底格
  rrect(ctx, ox - cell * 0.34, oy - cell * 0.34, cell * 5.68, cell * 12.68, cell * 0.2);
  ctx.fillStyle = 'rgba(255, 250, 232, .35)'; ctx.fill();
  ctx.strokeStyle = 'rgba(92, 58, 22, .85)'; ctx.lineWidth = Math.max(2, cell * 0.045); ctx.stroke();
  // 细网格
  ctx.strokeStyle = 'rgba(96, 66, 28, .3)'; ctx.lineWidth = Math.max(0.8, cell * 0.014);
  for (let r = 0; r <= 12; r++) { ctx.beginPath(); ctx.moveTo(ox, oy + r * cell); ctx.lineTo(ox + 5 * cell, oy + r * cell); ctx.stroke(); }
  for (let c = 0; c <= 5; c++) { ctx.beginPath(); ctx.moveTo(ox + c * cell, oy); ctx.lineTo(ox + c * cell, oy + 12 * cell); ctx.stroke(); }
  // 铁路（粗线）：第 1/5/6/10 行整行
  ctx.strokeStyle = 'rgba(76, 48, 20, .72)';
  ctx.lineWidth = Math.max(2.2, cell * 0.055);
  ctx.lineCap = 'round';
  for (const r of [1, 5, 6, 10]) {
    const y = oy + (r + 0.5) * cell;
    ctx.beginPath(); ctx.moveTo(ox + 0.5 * cell, y); ctx.lineTo(ox + 4.5 * cell, y); ctx.stroke();
  }
  // 铁路：第 0/2/4 列整列（行营处断开）
  for (const c of [0, 2, 4]) {
    let r = 0;
    while (r < 12) {
      if (jqCamp(r, c)) { r++; continue; }
      let r2 = r;
      while (r2 + 1 < 12 && !jqCamp(r2 + 1, c)) r2++;
      if (r2 > r) {
        const x = ox + (c + 0.5) * cell;
        ctx.beginPath(); ctx.moveTo(x, oy + (r + 0.5) * cell); ctx.lineTo(x, oy + (r2 + 0.5) * cell); ctx.stroke();
      }
      r = r2 + 1;
    }
  }
  // 行营（圆圈）与大本营（方框）
  for (let r = 0; r < 12; r++) for (let c = 0; c < 5; c++) {
    const cx = ox + (c + 0.5) * cell, cy = oy + (r + 0.5) * cell;
    if (jqCamp(r, c)) {
      ctx.beginPath(); ctx.arc(cx, cy, cell * 0.4, 0, Math.PI * 2);
      ctx.fillStyle = 'rgba(206, 160, 92, .3)'; ctx.fill();
      ctx.strokeStyle = 'rgba(120, 78, 30, .7)'; ctx.lineWidth = Math.max(1.4, cell * 0.03); ctx.stroke();
      ctx.fillStyle = 'rgba(110, 72, 28, .58)';
      ctx.font = 'bold ' + Math.round(cell * 0.34) + 'px ' + KAI;
      ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
      ctx.fillText('营', cx, cy + 1);
    } else if (jqHQ(r, c)) {
      const redSide = r === 11;
      ctx.save();
      rrect(ctx, cx - cell * 0.44, cy - cell * 0.44, cell * 0.88, cell * 0.88, cell * 0.1);
      ctx.fillStyle = redSide ? 'rgba(190, 60, 44, .16)' : 'rgba(44, 60, 96, .16)'; ctx.fill();
      ctx.strokeStyle = redSide ? 'rgba(160, 44, 30, .68)' : 'rgba(38, 52, 84, .68)';
      ctx.lineWidth = Math.max(1.4, cell * 0.032); ctx.stroke();
      ctx.restore();
    }
  }
  ctx.restore();
  // 上一步 / 选中 / 目标
  const R = cell * 0.4;
  const last = st.lastMove;
  if (last && last.from) {
    for (const q of [last.from, last.to]) {
      const px = ox + (q[1] + 0.5) * cell, py = oy + (q[0] + 0.5) * cell;
      corners(ctx, px, py, R * 1.12, 'rgba(194, 160, 97, .96)', R * 0.34, 2.4);
    }
  }
  if (ui.selected) {
    const px = ox + (ui.selected.from[1] + 0.5) * cell, py = oy + (ui.selected.from[0] + 0.5) * cell;
    ring(ctx, px, py, R * 1.12, '#c2a061', 3, true);
  }
  if (ui.targets) {
    for (const t of ui.targets) {
      const px = ox + (t.c + 0.5) * cell, py = oy + (t.r + 0.5) * cell;
      if (t.capture) ring(ctx, px, py, R * 1.12, 'rgba(178, 58, 46, .9)', 3, false);
      else {
        ctx.save(); ctx.beginPath(); ctx.arc(px, py, R * 0.28, 0, Math.PI * 2);
        ctx.fillStyle = 'rgba(178, 58, 46, .7)'; ctx.fill(); ctx.restore();
      }
    }
  }
  // 棋子
  for (let r = 0; r < 12; r++) for (let c = 0; c < 5; c++) {
    const p = st.board[r][c];
    if (!p) continue;
    const isRed = p.charAt(0) === 'r';
    const label = JQ_NAMES[p.charAt(1)] || '?';
    const cx = ox + (c + 0.5) * cell, cy = oy + (r + 0.5) * cell;
    ctx.save();
    ctx.beginPath(); ctx.arc(cx, cy + R * 0.1, R, 0, Math.PI * 2);
    ctx.fillStyle = 'rgba(40, 24, 8, .28)'; ctx.fill();
    const g = ctx.createRadialGradient(cx - R * 0.3, cy - R * 0.34, R * 0.1, cx, cy, R * 1.02);
    g.addColorStop(0, '#fffdf5'); g.addColorStop(0.68, '#f5e8ca'); g.addColorStop(1, '#d9c08f');
    ctx.beginPath(); ctx.arc(cx, cy, R, 0, Math.PI * 2); ctx.fillStyle = g; ctx.fill();
    ctx.lineWidth = Math.max(1.6, R * 0.09);
    ctx.strokeStyle = isRed ? '#b02a1e' : '#263246'; ctx.stroke();
    ctx.beginPath(); ctx.arc(cx, cy, R * 0.83, 0, Math.PI * 2);
    ctx.lineWidth = 1; ctx.strokeStyle = isRed ? 'rgba(176, 42, 30, .42)' : 'rgba(38, 50, 70, .42)'; ctx.stroke();
    ctx.font = 'bold ' + Math.round(R * 0.66) + 'px ' + KAI;
    ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
    ctx.fillStyle = isRed ? '#a8281c' : '#202c3e';
    // 两字名分上下两字居中排：直接整词绘制（字号按两字宽收缩）
    const size = label.length > 1 ? R * 0.62 : R * 1.0;
    ctx.font = 'bold ' + Math.round(size) + 'px ' + KAI;
    ctx.fillText(label, cx, cy + R * 0.04);
    ctx.restore();
  }
  if (ui.hintMove && ui.hintMove.from) {
    const a = { x: ox + (ui.hintMove.from[1] + 0.5) * cell, y: oy + (ui.hintMove.from[0] + 0.5) * cell };
    const b = { x: ox + (ui.hintMove.to[1] + 0.5) * cell, y: oy + (ui.hintMove.to[0] + 0.5) * cell };
    arrow(ctx, a.x, a.y, b.x, b.y, '#c9352a', Math.max(2.5, cell * 0.07));
    drawHintPoint(ctx, a.x, a.y, R * 1.15, '#c9352a');
    drawHintPoint(ctx, b.x, b.y, R * 1.15, '#c9352a');
  }
}

// ================= 飞行棋 =================
function drawFeixingqi(ctx, layout, snapshot, ui) {
  const { W, H, fx } = layout;
  const st = snapshot.state;
  const g = ctx.createLinearGradient(0, 0, W, H);
  g.addColorStop(0, '#f6ead2'); g.addColorStop(1, '#e2cda2');
  ctx.fillStyle = g; ctx.fillRect(0, 0, W, H);
  // 航线
  for (let k = 0; k < 52; k++) {
    const p = fx.cells[k];
    ctx.save();
    ctx.beginPath(); ctx.arc(p.x, p.y, fx.cr * 1.3, 0, Math.PI * 2);
    ctx.fillStyle = k % 4 === 0 ? 'rgba(190, 58, 46, .22)' : (k % 4 === 2 ? 'rgba(46, 66, 108, .2)' : 'rgba(255, 252, 240, .8)');
    ctx.fill();
    ctx.lineWidth = Math.max(1, W * 0.0022); ctx.strokeStyle = 'rgba(120, 90, 48, .45)'; ctx.stroke();
    ctx.restore();
  }
  // 归航跑道
  for (let ci = 0; ci < 2; ci++) for (let k = 0; k < 6; k++) {
    const p = fx.home[ci][k];
    ctx.save(); ctx.beginPath(); ctx.arc(p.x, p.y, fx.cr * 1.12, 0, Math.PI * 2);
    ctx.fillStyle = ci === 0 ? 'rgba(200, 64, 48, .26)' : 'rgba(46, 62, 96, .24)'; ctx.fill();
    ctx.strokeStyle = ci === 0 ? 'rgba(178, 50, 36, .55)' : 'rgba(44, 60, 90, .55)';
    ctx.lineWidth = Math.max(1, W * 0.002); ctx.stroke(); ctx.restore();
  }
  // 中央终点
  ctx.save();
  ctx.beginPath(); ctx.arc(fx.cx, fx.cy, W * 0.112, 0, Math.PI * 2);
  ctx.fillStyle = 'rgba(255, 250, 238, .92)'; ctx.fill();
  ctx.strokeStyle = 'rgba(150, 110, 60, .6)'; ctx.lineWidth = Math.max(1.5, W * 0.003); ctx.stroke();
  ctx.restore();
  // 停机坪
  for (let ci = 0; ci < 2; ci++) for (let i = 0; i < 4; i++) {
    const p = fx.hangar[ci][i];
    ctx.save(); ctx.beginPath(); ctx.arc(p.x, p.y, fx.cr * 1.45, 0, Math.PI * 2);
    ctx.fillStyle = ci === 0 ? 'rgba(190, 60, 45, .14)' : 'rgba(46, 62, 96, .13)'; ctx.fill();
    ctx.strokeStyle = 'rgba(120, 90, 48, .4)'; ctx.lineWidth = 1; ctx.setLineDash([3, 3]); ctx.stroke();
    ctx.restore();
  }
  // 飞机
  for (let ci = 0; ci < 2; ci++) for (let i = 0; i < 4; i++) {
    const p = fxPlanePoint(layout, ci, i, st.pos[ci][i]);
    const movable = ui && ui.legalPieces && ui.legalPieces[ci] && ui.legalPieces[ci][i];
    ctx.save();
    if (movable) {
      ctx.beginPath(); ctx.arc(p.x, p.y, fx.cr * 1.85, 0, Math.PI * 2);
      ctx.fillStyle = 'rgba(255, 208, 90, .6)'; ctx.fill();
    }
    ctx.beginPath(); ctx.arc(p.x, p.y + fx.cr * 0.2, fx.cr, 0, Math.PI * 2);
    ctx.fillStyle = 'rgba(40, 24, 8, .25)'; ctx.fill();
    const pg = ctx.createRadialGradient(p.x - fx.cr * 0.3, p.y - fx.cr * 0.35, fx.cr * 0.1, p.x, p.y, fx.cr * 1.05);
    if (ci === 0) { pg.addColorStop(0, '#ff9d8c'); pg.addColorStop(0.5, '#d84433'); pg.addColorStop(1, '#8a1d12'); }
    else { pg.addColorStop(0, '#93a4c2'); pg.addColorStop(0.5, '#3f5273'); pg.addColorStop(1, '#141d2c'); }
    ctx.beginPath(); ctx.arc(p.x, p.y, fx.cr, 0, Math.PI * 2); ctx.fillStyle = pg; ctx.fill();
    ctx.lineWidth = Math.max(1, W * 0.0025); ctx.strokeStyle = 'rgba(255, 246, 224, .92)'; ctx.stroke();
    ctx.fillStyle = '#fff6e0'; ctx.font = 'bold ' + Math.round(fx.cr * 1.15) + 'px ' + SANS;
    ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
    ctx.fillText(String(i + 1), p.x, p.y + fx.cr * 0.06);
    ctx.restore();
  }
  // 骰子点数
  if (st.dice > 0) {
    const s = W * 0.115;
    ctx.save();
    rrect(ctx, fx.cx - s / 2, fx.cy - s / 2, s, s, s * 0.18);
    ctx.fillStyle = '#fffaf0'; ctx.fill();
    ctx.strokeStyle = 'rgba(150, 110, 60, .85)'; ctx.lineWidth = Math.max(1.5, W * 0.004); ctx.stroke();
    ctx.fillStyle = '#3a2a16'; ctx.font = 'bold ' + Math.round(s * 0.62) + 'px ' + SANS;
    ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
    ctx.fillText(String(st.dice), fx.cx, fx.cy + s * 0.03);
    ctx.restore();
  } else if (st.status !== 'over') {
    ctx.save(); ctx.fillStyle = 'rgba(90, 64, 30, .5)'; ctx.font = 'bold ' + Math.round(W * 0.048) + 'px ' + KAI;
    ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
    ctx.fillText('掷骰前行', fx.cx, fx.cy);
    ctx.restore();
  }
  if (ui.hintMove && ui.hintMove.piece != null && st.dice > 0) {
    const ci = st.turn === 'r' ? 0 : 1;
    const p = fxPlanePoint(layout, ci, ui.hintMove.piece, st.pos[ci][ui.hintMove.piece]);
    ring(ctx, p.x, p.y, fx.cr * 2.0, '#c9352a', Math.max(2, W * 0.004), true);
  }
}

// ================= 九子棋 =================
function drawNineMens(ctx, layout, snapshot, ui) {
  const { W, H, cell, ox, oy } = layout;
  const st = snapshot.state;
  wood(ctx, W, H, '#efe0bf', '#dcc592');
  const P = (i) => ({ x: ox + NM_PTS[i][1] * cell, y: oy + NM_PTS[i][0] * cell });
  // 棋盘线
  ctx.save();
  ctx.strokeStyle = 'rgba(92, 60, 24, .8)'; ctx.lineWidth = Math.max(2, cell * 0.055); ctx.lineCap = 'round';
  const seen = {};
  for (let i = 0; i < 24; i++) for (const j of NM_ADJ[i]) {
    const key = i < j ? i + '-' + j : j + '-' + i;
    if (seen[key]) continue; seen[key] = 1;
    const a = P(i), b = P(j);
    ctx.beginPath(); ctx.moveTo(a.x, a.y); ctx.lineTo(b.x, b.y); ctx.stroke();
  }
  // 棋位
  for (let i = 0; i < 24; i++) {
    const p = P(i);
    ctx.beginPath(); ctx.arc(p.x, p.y, cell * 0.15, 0, Math.PI * 2);
    ctx.fillStyle = 'rgba(255, 250, 236, .85)'; ctx.fill();
    ctx.strokeStyle = 'rgba(92, 60, 24, .7)'; ctx.lineWidth = Math.max(1, cell * 0.03); ctx.stroke();
  }
  ctx.restore();
  // 上一步
  const lm = st.lastMove;
  if (lm) {
    if (lm.from) { const a = P(NM_PTS.findIndex(([r, c]) => r === lm.from[0] && c === lm.from[1])); corners(ctx, a.x, a.y, cell * 0.42, 'rgba(194, 160, 97, .95)', cell * 0.15, 2); }
    if (lm.to) { const b = P(NM_PTS.findIndex(([r, c]) => r === lm.to[0] && c === lm.to[1])); corners(ctx, b.x, b.y, cell * 0.42, 'rgba(194, 160, 97, .95)', cell * 0.15, 2); }
    if (lm.remove) {
      const c2 = P(NM_PTS.findIndex(([r, c]) => r === lm.remove[0] && c === lm.remove[1]));
      ring(ctx, c2.x, c2.y, cell * 0.44, 'rgba(178, 58, 46, .9)', 2.4, false);
    }
  }
  if (ui.selected) {
    const idx = NM_PTS.findIndex(([r, c]) => r === ui.selected.from[0] && c === ui.selected.from[1]);
    if (idx >= 0) { const p = P(idx); ring(ctx, p.x, p.y, cell * 0.44, '#c2a061', 3, true); }
  }
  if (ui.targets) {
    for (const t of ui.targets) {
      const p = { x: ox + t.c * cell, y: oy + t.r * cell };
      if (t.capture) ring(ctx, p.x, p.y, cell * 0.44, 'rgba(178, 58, 46, .9)', 3, false);
      else { ctx.save(); ctx.beginPath(); ctx.arc(p.x, p.y, cell * 0.16, 0, Math.PI * 2); ctx.fillStyle = 'rgba(178, 58, 46, .72)'; ctx.fill(); ctx.restore(); }
    }
  }
  // 棋子
  const R = cell * 0.34;
  for (let i = 0; i < 24; i++) {
    const v = st.board[i];
    if (v !== 'r' && v !== 'b') continue;
    const p = P(i);
    ctx.save();
    ctx.beginPath(); ctx.arc(p.x, p.y + R * 0.16, R, 0, Math.PI * 2);
    ctx.fillStyle = 'rgba(40, 24, 8, .3)'; ctx.fill();
    const g = ctx.createRadialGradient(p.x - R * 0.34, p.y - R * 0.38, R * 0.1, p.x, p.y, R * 1.02);
    if (v === 'r') { g.addColorStop(0, '#ffb3a3'); g.addColorStop(0.45, '#d63c2b'); g.addColorStop(1, '#7e150d'); }
    else { g.addColorStop(0, '#93a0b6'); g.addColorStop(0.45, '#313c4e'); g.addColorStop(1, '#0b1018'); }
    ctx.beginPath(); ctx.arc(p.x, p.y, R, 0, Math.PI * 2); ctx.fillStyle = g; ctx.fill();
    ctx.beginPath(); ctx.ellipse(p.x - R * 0.32, p.y - R * 0.38, R * 0.28, R * 0.16, -0.6, 0, Math.PI * 2);
    ctx.fillStyle = 'rgba(255, 255, 255, .42)'; ctx.fill();
    ctx.restore();
  }
  // 提示
  if (ui.hintMove) {
    if (ui.hintMove.x != null) {
      const p = { x: ox + ui.hintMove.x * cell, y: oy + ui.hintMove.y * cell };
      drawHintPoint(ctx, p.x, p.y, cell * 0.42, '#c9352a');
    } else if (ui.hintMove.from) {
      const a = { x: ox + ui.hintMove.from[1] * cell, y: oy + ui.hintMove.from[0] * cell };
      const b = { x: ox + ui.hintMove.to[1] * cell, y: oy + ui.hintMove.to[0] * cell };
      arrow(ctx, a.x, a.y, b.x, b.y, '#c9352a', Math.max(2.5, cell * 0.07));
      drawHintPoint(ctx, a.x, a.y, cell * 0.42, '#c9352a');
      drawHintPoint(ctx, b.x, b.y, cell * 0.42, '#c9352a');
    }
  }
}

// ================= 播棋 =================
function drawMancala(ctx, layout, snapshot, ui) {
  const { W, H, ox, oy, sw, pitW, pitH, gap, pad } = layout;
  const st = snapshot.state;
  // 木底
  const bg = ctx.createLinearGradient(0, 0, 0, H);
  bg.addColorStop(0, '#8a5a30'); bg.addColorStop(0.5, '#6e4422'); bg.addColorStop(1, '#53301a');
  ctx.fillStyle = bg; ctx.fillRect(0, 0, W, H);
  const leftStore = { x: ox, y: oy, w: sw, h: 2 * pitH + gap };
  const rightStore = { x: W - ox - sw, y: oy, w: sw, h: 2 * pitH + gap };
  const pitRect = (r, c) => ({ x: ox + sw + c * pitW + pitW * 0.07, y: oy + (r === 0 ? 0 : pitH + gap), w: pitW * 0.86, h: pitH });
  // 挖坑
  const hole = (x, y, w, h) => {
    ctx.save();
    rrect(ctx, x, y, w, h, Math.min(w, h) * 0.3);
    const hg = ctx.createLinearGradient(0, y, 0, y + h);
    hg.addColorStop(0, '#3d2411'); hg.addColorStop(0.5, '#5b371c'); hg.addColorStop(1, '#7a4d28');
    ctx.fillStyle = hg; ctx.fill();
    ctx.strokeStyle = 'rgba(255, 224, 170, .32)'; ctx.lineWidth = 1.4; ctx.stroke();
    ctx.restore();
  };
  hole(leftStore.x, leftStore.y, leftStore.w, leftStore.h);
  hole(rightStore.x, rightStore.y, rightStore.w, rightStore.h);
  for (let r = 0; r < 2; r++) for (let c = 0; c < 6; c++) {
    const p = pitRect(r, c);
    hole(p.x, p.y, p.w, p.h);
  }
  // 石子
  const drawStones = (count, cx, cy, maxR, seed) => {
    if (count <= 0) return;
    const n = Math.min(count, 36);
    const gold = seed % 2 === 0;
    for (let k = 0; k < n; k++) {
      // 同心环排布
      const rr = k === 0 ? 0 : (k <= 6 ? 1 : (k <= 18 ? 2 : 3));
      const idxInRing = rr === 0 ? 0 : (rr === 1 ? k - 1 : (rr === 2 ? k - 7 : k - 19));
      const cap = rr === 0 ? 1 : rr * 6;
      const ang = (idxInRing / Math.max(1, cap)) * Math.PI * 2 + (seed % 5);
      const rad = rr === 0 ? 0 : maxR * (rr / 3.4);
      const x = cx + Math.cos(ang) * rad, y = cy + Math.sin(ang) * rad;
      const sr = Math.max(2, maxR * 0.19);
      ctx.beginPath(); ctx.arc(x, y + sr * 0.25, sr, 0, Math.PI * 2); ctx.fillStyle = 'rgba(10, 4, 0, .45)'; ctx.fill();
      const sg = ctx.createRadialGradient(x - sr * 0.3, y - sr * 0.3, sr * 0.1, x, y, sr);
      if (gold) { sg.addColorStop(0, '#fff3c4'); sg.addColorStop(0.5, '#ecc057'); sg.addColorStop(1, '#9c6c22'); }
      else { sg.addColorStop(0, '#e8f6ff'); sg.addColorStop(0.5, '#6fb6e8'); sg.addColorStop(1, '#1f5c8c'); }
      ctx.beginPath(); ctx.arc(x, y, sr, 0, Math.PI * 2); ctx.fillStyle = sg; ctx.fill();
    }
    if (count > 36) {
      ctx.save(); ctx.fillStyle = '#fff8e6'; ctx.font = 'bold ' + Math.round(maxR * 0.6) + 'px ' + SANS;
      ctx.textAlign = 'center'; ctx.textBaseline = 'middle'; ctx.fillText('×' + count, cx, cy); ctx.restore();
    }
  };
  // 每坑石子（黑方上行 r=0，红方下行 r=1）
  for (let r = 0; r < 2; r++) for (let c = 0; c < 6; c++) {
    const p = pitRect(r, c);
    const n = st.board[r][c];
    drawStones(n, p.x + p.w / 2, p.y + p.h / 2, Math.min(p.w, p.h) * 0.4, r * 6 + c);
  }
  // 红仓（右）黑仓（左）
  drawStones(st.store.r, rightStore.x + rightStore.w / 2, rightStore.y + rightStore.h / 2, Math.min(rightStore.w, rightStore.h) * 0.26, 0);
  drawStones(st.store.b, leftStore.x + leftStore.w / 2, leftStore.y + leftStore.h / 2, Math.min(leftStore.w, leftStore.h) * 0.26, 1);
  // 仓数字
  ctx.save();
  ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
  ctx.fillStyle = 'rgba(255, 246, 224, .92)';
  ctx.font = 'bold ' + Math.round(pitH * 0.3) + 'px ' + SANS;
  ctx.fillText(String(st.store.r), rightStore.x + rightStore.w / 2, rightStore.y - pad * 0.35);
  ctx.fillText(String(st.store.b), leftStore.x + leftStore.w / 2, leftStore.y - pad * 0.35);
  // 侧标
  ctx.font = 'bold ' + Math.round(pitH * 0.2) + 'px ' + KAI;
  ctx.fillStyle = 'rgba(255, 240, 210, .55)';
  ctx.fillText('红仓', rightStore.x + rightStore.w / 2, rightStore.y + rightStore.h + pad * 0.55);
  ctx.fillText('黑仓', leftStore.x + leftStore.w / 2, leftStore.y + leftStore.h + pad * 0.55);
  ctx.restore();
  // 上一步坑位高亮
  const lm = st.lastMove;
  if (lm) {
    const p = pitRect(lm.y, lm.x);
    ring(ctx, p.x + p.w / 2, p.y + p.h / 2, Math.min(p.w, p.h) * 0.48, 'rgba(230, 180, 100, .9)', 2.4, true);
  }
  // 提示
  if (ui.hintMove && ui.hintMove.x != null) {
    const p = pitRect(ui.hintMove.y, ui.hintMove.x);
    drawHintPoint(ctx, p.x + p.w / 2, p.y + p.h / 2, Math.min(p.w, p.h) * 0.48, '#ffb07a');
  }
  // 可选坑提示（当前方可点）
  if (ui.legalPits) {
    for (const [r, c] of ui.legalPits) {
      const p = pitRect(r, c);
      ctx.save(); ctx.strokeStyle = 'rgba(255, 214, 140, .85)'; ctx.lineWidth = 2; ctx.setLineDash([5, 4]);
      rrect(ctx, p.x + 1.5, p.y + 1.5, p.w - 3, p.h - 3, Math.min(p.w, p.h) * 0.3); ctx.stroke(); ctx.restore();
    }
  }
}

// ================= 点格棋 =================
function drawDots(ctx, layout, snapshot, ui) {
  const { W, H, cell, ox, oy } = layout;
  const st = snapshot.state;
  const bg = ctx.createLinearGradient(0, 0, 0, H);
  bg.addColorStop(0, '#f8f1e0'); bg.addColorStop(1, '#efe2c6');
  ctx.fillStyle = bg; ctx.fillRect(0, 0, W, H);
  ctx.save();
  ctx.strokeStyle = 'rgba(100, 72, 36, .16)'; ctx.lineWidth = 1;
  rrect(ctx, ox - cell * 0.35, oy - cell * 0.35, 4 * cell + cell * 0.7, 4 * cell + cell * 0.7, cell * 0.12); ctx.stroke();
  ctx.restore();
  // 已占方格
  for (let r = 0; r < 4; r++) for (let c = 0; c < 4; c++) {
    const v = st.boxes[r][c];
    if (!v) continue;
    ctx.fillStyle = v === 1 ? 'rgba(196, 58, 44, .28)' : 'rgba(44, 58, 96, .26)';
    ctx.fillRect(ox + c * cell, oy + r * cell, cell, cell);
    ctx.save();
    ctx.fillStyle = v === 1 ? 'rgba(150, 36, 24, .75)' : 'rgba(30, 42, 74, .75)';
    ctx.font = 'bold ' + Math.round(cell * 0.42) + 'px ' + KAI;
    ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
    ctx.fillText(v === 1 ? '红' : '黑', ox + (c + 0.5) * cell, oy + (r + 0.5) * cell);
    ctx.restore();
  }
  // 边
  for (let e = 0; e < 40; e++) {
    const drawn = e < 20 ? st.h[Math.floor(e / 4)][e % 4] : st.v[Math.floor((e - 20) / 5)][(e - 20) % 5];
    if (!drawn) continue;
    const s = dotsEdgeSeg(layout, e);
    ctx.save();
    ctx.strokeStyle = e === st.lastEdge ? '#e0a83c' : 'rgba(70, 46, 20, .86)';
    ctx.lineWidth = Math.max(3, cell * 0.085); ctx.lineCap = 'round';
    if (e === st.lastEdge) { ctx.shadowColor = 'rgba(224, 168, 60, .8)'; ctx.shadowBlur = 10; }
    ctx.beginPath(); ctx.moveTo(s.x1, s.y1); ctx.lineTo(s.x2, s.y2); ctx.stroke();
    ctx.restore();
  }
  // 提示边
  if (ui.hintMove && ui.hintMove.edge != null) {
    const s = dotsEdgeSeg(layout, ui.hintMove.edge);
    ctx.save();
    ctx.strokeStyle = 'rgba(201, 53, 42, .85)'; ctx.lineWidth = Math.max(3, cell * 0.07); ctx.setLineDash([6, 5]);
    ctx.beginPath(); ctx.moveTo(s.x1, s.y1); ctx.lineTo(s.x2, s.y2); ctx.stroke();
    ctx.restore();
  }
  // 点
  for (let r = 0; r < 5; r++) for (let c = 0; c < 5; c++) {
    const x = ox + c * cell, y = oy + r * cell;
    ctx.save();
    ctx.beginPath(); ctx.arc(x, y, Math.max(3, cell * 0.085), 0, Math.PI * 2);
    ctx.fillStyle = '#4a3218'; ctx.fill();
    ctx.beginPath(); ctx.arc(x - cell * 0.02, y - cell * 0.02, Math.max(1, cell * 0.03), 0, Math.PI * 2);
    ctx.fillStyle = 'rgba(255, 240, 210, .5)'; ctx.fill();
    ctx.restore();
  }
  // 比分
  ctx.save();
  ctx.font = 'bold ' + Math.round(cell * 0.3) + 'px ' + SANS;
  ctx.textAlign = 'left'; ctx.textBaseline = 'middle';
  ctx.fillStyle = '#b23a2e'; ctx.fillText('红 ' + st.score.r, ox * 0.4, oy - cell * 0.18);
  ctx.textAlign = 'right';
  ctx.fillStyle = '#2c3a5c'; ctx.fillText(st.score.b + ' 黑', W - ox * 0.4, oy - cell * 0.18);
  ctx.restore();
}

// ================= 井字棋 =================
function drawTicTacToe(ctx, layout, snapshot, ui) {
  const { W, H, cell, ox, oy } = layout;
  const st = snapshot.state;
  const bg = ctx.createLinearGradient(0, 0, W, H);
  bg.addColorStop(0, '#f6ecd4'); bg.addColorStop(1, '#e7d4ac');
  ctx.fillStyle = bg; ctx.fillRect(0, 0, W, H);
  // 格线
  ctx.save();
  ctx.strokeStyle = 'rgba(84, 52, 20, .82)'; ctx.lineWidth = Math.max(3, cell * 0.045); ctx.lineCap = 'round';
  for (let i = 1; i < 3; i++) {
    ctx.beginPath(); ctx.moveTo(ox + i * cell, oy + cell * 0.06); ctx.lineTo(ox + i * cell, oy + 3 * cell - cell * 0.06); ctx.stroke();
    ctx.beginPath(); ctx.moveTo(ox + cell * 0.06, oy + i * cell); ctx.lineTo(ox + 3 * cell - cell * 0.06, oy + i * cell); ctx.stroke();
  }
  ctx.restore();
  // 上一步
  if (st.lastMove) {
    const p = st.lastMove;
    ctx.save();
    ctx.strokeStyle = 'rgba(194, 160, 97, .95)'; ctx.lineWidth = 2.4;
    corners(ctx, ox + (p.x + 0.5) * cell, oy + (p.y + 0.5) * cell, cell * 0.4, 'rgba(194, 160, 97, .95)', cell * 0.14, 2.4);
    ctx.restore();
  }
  // 棋子
  const R = cell * 0.3;
  for (let r = 0; r < 3; r++) for (let c = 0; c < 3; c++) {
    const v = st.board[r][c];
    if (!v) continue;
    const x = ox + (c + 0.5) * cell, y = oy + (r + 0.5) * cell;
    ctx.save();
    ctx.lineCap = 'round';
    if (v === 1) {
      ctx.strokeStyle = '#c0392b'; ctx.lineWidth = Math.max(4, R * 0.34);
      ctx.beginPath(); ctx.moveTo(x - R, y - R); ctx.lineTo(x + R, y + R);
      ctx.moveTo(x + R, y - R); ctx.lineTo(x - R, y + R); ctx.stroke();
    } else {
      ctx.strokeStyle = '#2c3542'; ctx.lineWidth = Math.max(4, R * 0.34);
      ctx.beginPath(); ctx.arc(x, y, R * 0.92, 0, Math.PI * 2); ctx.stroke();
    }
    ctx.restore();
  }
  if (ui.hintMove && ui.hintMove.x != null) {
    const x = ox + (ui.hintMove.x + 0.5) * cell, y = oy + (ui.hintMove.y + 0.5) * cell;
    drawHintPoint(ctx, x, y, cell * 0.36, '#c9352a');
  }
}

export function drawBoard(canvas, snapshot, ui) {
  const gameId = snapshot.game;
  const W = Math.max(240, Math.round(canvas.clientWidth || 560));
  const layout = getLayout(gameId, W);
  layout.state = snapshot.state;
  const dpr = Math.min(window.devicePixelRatio || 1, 2.5);
  canvas.style.height = layout.H + 'px';
  canvas.width = Math.round(layout.W * dpr);
  canvas.height = Math.round(layout.H * dpr);
  const ctx = canvas.getContext('2d');
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  ctx.clearRect(0, 0, layout.W, layout.H);
  const flip = !!(ui && ui.flip);
  if (flip) {
    ctx.save();
    ctx.translate(0, layout.H);
    ctx.scale(1, -1);
  }
  if (gameId === 'gomoku') drawGomoku(ctx, layout, snapshot, ui);
  else if (gameId === 'go') drawGo(ctx, layout, snapshot, ui);
  else if (gameId === 'xiangqi') drawXiangqi(ctx, layout, snapshot, ui, flip);
  else if (gameId === 'chess') drawChess(ctx, layout, snapshot, ui, flip);
  else if (gameId === 'draughts') drawDraughts(ctx, layout, snapshot, ui, flip);
  else if (gameId === 'reversi') drawReversi(ctx, layout, snapshot, ui);
  else if (gameId === 'connect4') drawConnect4(ctx, layout, snapshot, ui);
  else if (gameId === 'doushouqi') drawDouShouQi(ctx, layout, snapshot, ui);
  else if (gameId === 'cncheckers') drawCnCheckers(ctx, layout, snapshot, ui);
  else if (gameId === 'junqi') drawJunqi(ctx, layout, snapshot, ui);
  else if (gameId === 'feixingqi') drawFeixingqi(ctx, layout, snapshot, ui);
  else if (gameId === 'ninemens') drawNineMens(ctx, layout, snapshot, ui);
  else if (gameId === 'mancala') drawMancala(ctx, layout, snapshot, ui);
  else if (gameId === 'dots') drawDots(ctx, layout, snapshot, ui);
  else if (gameId === 'tictactoe') drawTicTacToe(ctx, layout, snapshot, ui);
  else drawDraughts(ctx, layout, snapshot, ui, flip);
  if (flip) ctx.restore();
  return layout;
}
