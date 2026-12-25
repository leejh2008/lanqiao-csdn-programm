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
  reversi: {
    id: 'reversi', name: '黑白棋', en: 'REVERSI',
    desc: '八八棋盘，落子夹住对方棋子即可翻面。无子可下自动跳过，子多者胜。',
    tags: ['8×8', '黑先', '夹子翻转'],
    first: 'b', second: 'w',
    rules: '黑先白后；落子后横、竖、斜方向被夹住的对方棋子全部翻面；轮到的一方无子可下自动跳过；双方都无子可下时子多者胜，相同为和。',
    preview: 'gp-reversi',
  },
  connect4: {
    id: 'connect4', name: '四子棋', en: 'CONNECT FOUR',
    desc: '七列六行，选一列落子到最下方。横、竖、斜先连成四子者胜。',
    tags: ['7×6', '红先', '四连即胜'],
    first: 'r', second: 'b',
    rules: '红先黑后；每次选一列落子，棋子落在该列最下方空位；横、竖、斜任意方向先连成四子者胜；棋盘下满判和。',
    preview: 'gp-connect4',
  },
  doushouqi: {
    id: 'doushouqi', name: '斗兽棋', en: 'JUNGLE',
    desc: '象狮虎豹狼狗猫鼠八兽相斗，大吃小、鼠吃象，跳过小河直捣兽穴。',
    tags: ['7×9', '红先', '入穴即胜'],
    first: 'r', second: 'b',
    rules: '红先黑后；每步横竖走一格，大吃小、同级可互吃，鼠可吃象、象不能吃鼠；只有鼠能下河，狮虎可横竖跳河（河中有鼠阻挡）；敌子走入己方陷阱后任意可吃；进入对方兽穴、吃光对方或对方无子可动者胜；连续 60 回合无吃子判和。',
    preview: 'gp-doushouqi',
  },
  cncheckers: {
    id: 'cncheckers', name: '中国跳棋', en: 'CHINESE CHECKERS',
    desc: '六角星棋盘，走一步或连续跳子，先把十枚棋子全部送进对面营地者胜。',
    tags: ['六角星', '红先', '连跳'],
    first: 'r', second: 'b',
    rules: '红先黑后；每回合把一枚棋子走到相邻空位，或跳过相邻棋子落到对称空位并可连续跳；先把 10 枚棋子全部送进对面三角营地者胜；对方无子可走判负。',
    preview: 'gp-cncheckers',
  },
};

export const GAME_ORDER = ['gomoku', 'xiangqi', 'chess', 'go', 'draughts', 'reversi', 'connect4', 'doushouqi', 'cncheckers'];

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
