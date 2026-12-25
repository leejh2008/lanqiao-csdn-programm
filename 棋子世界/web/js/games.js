// 棋种元信息（前端展示用）
export const GAMES = {
  gomoku: {
    id: 'gomoku', name: '五子棋', en: 'GOMOKU',
    desc: '15×15 棋盘，无禁手。横、竖、斜任意方向先连成五子者胜。',
    tags: ['15×15', '黑先', '五连即胜'],
    first: 'b', second: 'w',
    rules: '黑先白后，轮流落子；横、竖、两条斜线任意方向连成五子即胜；棋盘下满判和。',
    preview: 'gp-gomoku',
  },
  xiangqi: {
    id: 'xiangqi', name: '中国象棋', en: 'XIANGQI',
    desc: '楚河汉界，九宫之内。马走日、象走田、炮隔子打，将死或困毙即负。',
    tags: ['9×10', '红先', '将死 / 困毙'],
    first: 'r', second: 'b',
    rules: '红先黑后；马腿、象眼、炮架、将帅照面均按标准规则；将死或困毙判负；长将 3 次警告、再长将 2 次判负；60 回合无吃子或普通三次重复局面判和。',
    preview: 'gp-xiangqi',
  },
  chess: {
    id: 'chess', name: '国际象棋', en: 'CHESS',
    desc: '王车易位、吃过路兵、底线升变，完整的国际象棋规则与和棋判定。',
    tags: ['8×8', '白先', '完整规则'],
    first: 'w', second: 'b',
    rules: '白先黑后；支持王车易位、吃过路兵、升变；将死判负，逼和、三次重复、50 回合、子力不足判和。',
    preview: 'gp-chess',
  },
  go: {
    id: 'go', name: '围棋', en: 'GO',
    desc: '十九路棋盘，中国规则数子，贴目 7.5。提子、禁入点、打劫一应俱全。',
    tags: ['19 路', '黑先', '贴目 7.5'],
    first: 'b', second: 'w',
    rules: '黑先，双方交替落子；可停一手，双方连续停一手后数子（子 + 空），白贴 7.5 目；打劫需隔一手再提。',
    preview: 'gp-go',
  },
  draughts: {
    id: 'draughts', name: '国际跳棋', en: 'DRAUGHTS',
    desc: '8×8 英式跳棋：吃子必吃、连跳升王，一子换多子的计算乐趣。',
    tags: ['8×8', '黑先', '必吃 / 连跳'],
    first: 'b', second: 'w',
    rules: '黑先；兵斜向前走，吃子必吃、可连跳；到最后一排升王，王可前后走；对方无子可走判负，40 回合无吃子或三次重复判和。',
    preview: 'gp-draughts',
  },
};

export const GAME_ORDER = ['gomoku', 'xiangqi', 'chess', 'go', 'draughts'];

export function colorLabel(color) {
  if (color === 'b') return '黑方';
  if (color === 'w') return '白方';
  if (color === 'r') return '红方';
  return '';
}

export function colorShort(color) {
  if (color === 'b') return '黑';
  if (color === 'w') return '白';
  if (color === 'r') return '红';
  return '';
}

export function levelLabel(level) {
  if (level === 'easy') return '简单';
  if (level === 'hard') return '困难';
  return '普通';
}

export function modeLabel(mode) {
  if (mode === 'online') return '联网对战';
  if (mode === 'ai') return '人机对战';
  return '同屏双人';
}
