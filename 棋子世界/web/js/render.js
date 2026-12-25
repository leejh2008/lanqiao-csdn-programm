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

export function drawBoard(canvas, snapshot, ui) {
  const gameId = snapshot.game;
  const W = Math.max(240, Math.round(canvas.clientWidth || 560));
  const layout = getLayout(gameId, W);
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
  else drawDraughts(ctx, layout, snapshot, ui, flip);
  if (flip) ctx.restore();
  return layout;
}
