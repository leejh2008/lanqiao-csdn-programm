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
  junqi: {
    id: 'junqi', name: '中国军棋', en: 'JUNQI',
    desc: '五列十二行军棋，司令军长逐级厮杀，工兵挖雷、炸弹同归于尽，夺旗即胜。',
    tags: ['5×12', '红先', '夺旗 / 明棋'],
    first: 'r', second: 'b',
    rules: '红先黑后，双方各 25 子（明棋，全部可见）；普通格每步走一格，铁路（第 1/5/6/10 行与第 0/2/4 列，行营处断开）可沿直线滑行任意格，工兵在铁路上可拐弯；进入行营的棋子不可被攻击；进入大本营的棋子不能再移动；地雷与军旗不能移动；大吃小、同级同归于尽；炸弹与任何棋子相遇同归于尽；地雷只能由工兵挖掉，其他棋子碰雷同归于尽；夺得对方军旗即胜，对方无子可动亦胜；连续 200 半回合无吃子判和。',
    preview: 'gp-junqi',
  },
  feixingqi: {
    id: 'feixingqi', name: '飞行棋', en: 'AERO CHESS',
    desc: '掷骰子起飞，绕 52 格航线前进，落在敌方飞机上将其击落，四机先到终点者胜。',
    tags: ['2 人', '红先', '掷骰 / 击落'],
    first: 'r', second: 'b',
    rules: '红先，双方各 4 架飞机停在停机坪；每回合先掷骰子（1-6 点）：掷出 6 可让一架飞机起飞到起点，也可让在途飞机前进 6 格；掷出 6 走完后可再掷一次；飞机沿 52 格环形航线前进，走满 50 格后进入自己的 6 格归航跑道，再走满 6 格到达终点，点数超出终点时该机不能走；落在对方飞机所在的航线上可将其击落回停机坪；四架飞机全部到达终点者胜。',
    preview: 'gp-feixingqi',
  },
  ninemens: {
    id: 'ninemens', name: '九子棋', en: "NINE MEN'S MORRIS",
    desc: '三层方环二十四个棋位，摆子成三线成磨坊即可吃子，磨光对手或困死对手者胜。',
    tags: ['24 棋位', '红先', '成三吃子'],
    first: 'r', second: 'b',
    rules: '红先；开局双方轮流在 24 个棋位摆子各 9 枚；摆完后轮流沿连线走一步到相邻空位；一方只剩 3 枚棋子时可飞到任意空位；下成三子一线（磨坊）即可吃掉对方一子，对方棋子全部在磨坊内时才可拆磨坊；对方棋子不足 3 枚或无子可动者负；连续 50 回合无吃子判和。',
    preview: 'gp-ninemens',
  },
  mancala: {
    id: 'mancala', name: '播棋', en: 'MANCALA',
    desc: '两行十二坑四十八颗宝石，抓一把沿环播撒，落进己仓可连走，落空坑可收对面一坑。',
    tags: ['2×6 坑', '红先', '收子 / 连走'],
    first: 'r', second: 'b',
    rules: '红方在下方一行、黑方在上方一行，每坑开局 4 颗；红先；轮到方选自己一行的非空坑，拿起全部石子沿环形逐坑播撒（经过自己的仓时落一颗，跳过对方仓）；最后一颗落在自己仓里可再走一步；最后一颗落在自己一行的空坑、且正对面坑里有石子时，把该颗与对面一坑全部收进自己仓；一方一行全空时对局结束，剩余石子归各自仓，仓中石子多者胜。',
    preview: 'gp-mancala',
  },
  dots: {
    id: 'dots', name: '点格棋', en: 'DOTS & BOXES',
    desc: '四乘四方格四十条边，轮流连线，谁把方格第四条边画完谁占地，占格多者胜。',
    tags: ['4×4 格', '红先', '围格得分'],
    first: 'r', second: 'b',
    rules: '红先；5×5 个点围成 4×4 个方格，共 40 条边；双方轮流在相邻两点之间画一条边；谁把某个方格的第四条边画完，谁就占据该格并可立即继续画；40 条边全部画完后，占格多者胜，8 : 8 和棋。',
    preview: 'gp-dots',
  },
  tictactoe: {
    id: 'tictactoe', name: '井字棋', en: 'TIC-TAC-TOE',
    desc: '三乘三入门经典，横竖斜先连成三子者胜。',
    tags: ['3×3', '红先', '三连即胜'],
    first: 'r', second: 'b',
    rules: '红先黑后；轮流在 3×3 棋盘的空格落子；横、竖、斜任意方向先连成三子者胜；棋盘下满无三连判和。',
    preview: 'gp-tictactoe',
  },
};

export const GAME_ORDER = ['gomoku', 'xiangqi', 'chess', 'go', 'draughts', 'reversi', 'connect4', 'doushouqi', 'cncheckers', 'junqi', 'feixingqi', 'ninemens', 'mancala', 'dots', 'tictactoe'];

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
