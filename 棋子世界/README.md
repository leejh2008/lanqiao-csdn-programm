# 棋子世界 · 九方棋境

一款以 **Java 为服务端核心** 的多棋种对弈软件：五子棋、中国象棋、国际象棋、围棋（19 路）、国际跳棋（8×8）、黑白棋、四子棋、斗兽棋、中国跳棋（六角星两人版）、中国军棋（明棋）、飞行棋、九子棋、播棋、点格棋、井字棋，共十五种。浏览器打开链接即可对弈，支持 **联网对战、人机对战、同屏双人**，每种棋都有完整规则、AI 提示与分棋种计时。

> **在线对局**：<https://qizishijie.onrender.com>（Render 免费实例，15 分钟无访问会休眠，首次打开约 30–60 秒唤醒）  
> **项目展示页**：<https://qizishijie.pages.dev>

![首页](screenshots/home.png)

## 功能一览

| 能力 | 说明 |
|---|---|
| 十五种棋完整规则 | 合法走子校验、胜负判定、和棋判定全部在 Java 服务端完成 |
| 查看规则 | 对局页顶栏与右侧「对局操作」都有「查看规则」按钮，随时弹出本棋种完整规则弹窗 |
| 联网对战 | 创建房间生成链接 / 6 位房间码，对方打开即入座；断线刷新自动重连 |
| 人机对战 | 简单 / 普通 / 困难三档；玩家可选执先手或后手 |
| 同屏双人 | 一台设备轮流落子，不需要网络 |
| AI 提示 | 服务端计算建议着法并在棋盘上标出；**联网时需对方同意** |
| 对局时长 | 由发起人在开局设置中选择：5 / 10 / 15 / 30 / 60 分钟（围棋 15 / 30 / 60 分钟）；棋类每步 +5 秒，围棋 3 次 30 秒读秒 |
| 单步限时 | 每步最多思考 **90 秒**，超过判负（围棋读秒阶段按每步 30 秒）；每步第 30 / 60 秒弹窗 + 铃声提醒，状态栏实时显示本步已用与剩余时间 |
| 背景音乐 | 默认开启、默认音量 20%；对局页右下角「音乐」小窗可开关与调音量（手动关闭后会记住），轻柔古筝循环由浏览器实时合成，无需音频文件；浏览器限制自动播放时，首次点击 / 触摸页面即自动响起 |
| 实时同步 | SSE 长连接推送，落子、回合、计时、结果、申请弹窗即时到达 |
| 将军提示 | 象棋 / 国际象棋被将军时，棋盘正中弹出泼墨大字「将军」（金红毛笔字 + 刀光 + 印章 + 棋盘震动，字号随棋盘大小缩放），同时高亮被将棋子 |
| 吃子记录 | 象棋 / 国际象棋 / 围棋 / 国际跳棋 / 斗兽棋 / 中国军棋在对局页右侧分两栏记录「我方被吃 / 对方被吃」（同屏显示红黑方），上一步被吃掉的棋子放大 + 金圈高亮并标「上一步 +N」；悔棋、重开会同步回退 |
| 互动 | 联网对局支持「催一催」（15 秒冷却，对方收到铃声 + 提示）与简易聊天（快捷短语 + 输入框，最近 40 条随对局同步） |
| 对局操作 | 提示、悔棋（联网需对方同意）、求和、催一催、认输、停一手（围棋）、再来一局、棋谱记录 |
| 响应式界面 | 国风宣纸 + 木纹棋盘，适配桌面与手机竖屏 |

## 截图

| 五子棋（联网 + 提示红圈） | 中国象棋 |
|---|---|
| ![五子棋](screenshots/gomoku.png) | ![中国象棋](screenshots/xiangqi.png) |

| 国际象棋 | 围棋 |
|---|---|
| ![国际象棋](screenshots/chess.png) | ![围棋](screenshots/go.png) |

| 国际跳棋 | 人机象棋 |
|---|---|
| ![国际跳棋](screenshots/draughts.png) | ![人机象棋](screenshots/ai-xiangqi.png) |

| 手机 · 五子棋 | 手机 · 中国象棋 |
|---|---|
| ![手机五子棋](screenshots/mobile-gomoku.png) | ![手机象棋](screenshots/mobile-xiangqi.png) |

## 快速开始

环境要求：**JDK / JRE 8 或以上**（服务端只用 JDK 自带 `HttpServer`，零第三方依赖）。

### 方式一：直接运行 jar（推荐）

```bash
java -jar 棋子世界.jar
```

Windows 也可以双击 `启动棋子世界.bat`。启动后控制台会打印本机与局域网地址，并在约 10–20 秒后自动打印公网地址：

```
本机访问：http://localhost:8080
局域网访问：http://192.168.x.x:8080
公网地址：https://xxxx-ip-0-0-0-0.tunnelmole.net   （自动建立，无需手动开隧道）
```

端口默认 8080，被占用时自动往后试到 8090。

### 方式二：从源码编译运行

Windows：

```bat
dir /s /b src\*.java > sources.txt
javac --release 8 -encoding UTF-8 -d classes @sources.txt
java -cp classes qizishijie.Main
```

Git Bash / Linux / macOS：

```bash
javac --release 8 -encoding UTF-8 -d classes $(find src -name "*.java")
java -cp classes qizishijie.Main
```

> 以上编译运行命令都要在 `棋子世界` 根目录下执行（网页静态资源 `web/` 按当前工作目录查找，在别的目录启动会 404）。

### 方式三：用 VS Code 运行（无需 IDEA）

1. 安装 JDK 8 或以上（推荐 Eclipse Temurin 17 / Microsoft OpenJDK），装完终端执行 `java -version` 能出版本号；
2. VS Code 打开 `棋子世界` 整个文件夹（不要只打开 `src`）；
3. 只想运行：终端里执行 `java -jar 棋子世界.jar`（仓库内 jar 为最新构建，也可直接双击 `启动棋子世界.bat`）；
4. 想从源码运行 / 调试：在扩展商店安装 **Extension Pack for Java**，打开 `src/qizishijie/Main.java` 点 `main` 上方的 Run；
5. 想让自动隧道优先用较快的 tunnelmole：装 Node.js 后在 `tools/tunnelmole` 里执行 `npm install`；不装也能运行，会自动退回后面的隧道。

### 静态展示页（Cloudflare Pages，可选）

`pages/` 目录是项目的纯静态展示页（国风封面、十五种棋介绍、桌面与手机截图、功能说明，不依赖后端），可直接托管到 Cloudflare Pages 等静态平台：

| 设置项 | 填写 |
|---|---|
| 根目录（Root directory） | `棋子世界` |
| 构建命令（Build command） | 留空 |
| 输出目录（Build output directory） | `pages` |
| 生产分支（Production branch） | `main` |

> Cloudflare Pages 只托管静态文件：完整对局（房间、计时、AI、提示、联机同步）仍由运行中的 Java 服务提供，展示页内已注明这一点；在线入口以服务启动后显示的地址为准。

### 部署到云平台（固定网址，随时可玩）

项目自带 `Dockerfile`，可以部署到支持 Docker 的云平台，获得一个固定的 HTTPS 网址，不必再开本机隧道：

- 以 **Render 免费 Web Service** 为例：用 GitHub 登录 Render → New → Web Service → 选本仓库 → 填下表的设置 → Create Web Service，等 3–8 分钟构建完成，得到 `https://<名称>.onrender.com`；
- 镜像内已用 `--no-tunnel` 启动（平台自带 HTTPS 域名），邀请链接会自动使用当前域名；
- 免费实例限制：15 分钟无流量会休眠，下次打开需约 1 分钟唤醒；休眠或重启后内存里的房间会丢失；国内访问速度视线路而定。

| Render 设置项 | 填写 |
|---|---|
| Name | `qizishijie`（决定二级域名） |
| Region | `Singapore` |
| Branch | `main` |
| Root Directory | `qizishijie-cloud` |
| Runtime | `Docker` |
| Dockerfile Path | `./Dockerfile` |
| Health Check Path | `/api/health` |
| Instance Type | `Free` |

> Render 的 Root Directory 只接受英文、数字和 `-_./ `，不能填中文目录，所以仓库根放了英文部署目录 `qizishijie-cloud/`（内含 `Dockerfile` 与 `app.jar` 副本，构建上下文就是该目录）。`棋子世界/Dockerfile` 保留给支持中文目录或可自定构建上下文的平台使用。

> 同一个 `Dockerfile` 也可用于 Koyeb、Northflank 等容器平台；JVM 参数已限制为 256 MB 堆以适配 512 MB 免费实例。

### 跨外网访问（全自动，无需手动开隧道）

启动服务后会自动建立公网隧道，**不需要再双击 `开公网隧道.bat`**：

1. 控制台约 10–20 秒后打印「公网地址」；
2. 首页顶部也会出现「公网入口」条，点【复制】即可发给对方；
3. 联网房间的邀请链接和「复制邀请链接」按钮会自动使用公网地址。

按以下顺序自动尝试，谁先成功用谁：

| 顺序 | 服务 | 说明 |
|---|---|---|
| 1 | tunnelmole（本地 Node 客户端） | `https://xxx-ip-x-x-x-x.tunnelmole.net`，HTTPS、无提示页、无需点 Enter；需本机装有 Node.js 且已安装 `tools/tunnelmole` 依赖，没有则自动跳过 |
| 2 | cloudflared 快速隧道 | `https://xxx.trycloudflare.com`，HTTPS、无提示页；但共享宽带 / 校园网出口 IP 容易被 Cloudflare 限流（429），会自动跳过 |
| 3 | pinggy.io（SSH） | `https://xxx.free.pinggy.net`，对方**首次打开需点一次 Enter site**；免费隧道约 60 分钟后自动重连并更换网址 |
| 4 | localhost.run（SSH） | 最后兜底，免费线路较慢 |

- 启用 tunnelmole 需要在 `tools/tunnelmole` 下安装依赖（仓库不收录 `node_modules`）：`cd tools/tunnelmole && npm install`（国内可加 `--registry=https://registry.npmmirror.com`）；未安装或无 Node.js 时自动跳过。
- 使用 pinggy 时，邀请链接下方会写明「首次打开需点一次 Enter site」，对方点一下即可进入。
- 同一 WiFi 下直接用控制台打印的 `http://192.168.x.x:8080` 更快，不依赖隧道。
- 只想本机 / 局域网玩：`java -jar 棋子世界.jar --no-tunnel`（或设环境变量 `QZ_NO_TUNNEL=1`）。
- 启动时如果自动隧道失败，可稍后重启程序重试；`开公网隧道.bat` 保留作为手动备用（需要 cloudflared，默认 8080，可传端口参数）。
- 状态接口 `GET /api/health` 会返回 `tunnel.status / url / provider / note`，前端据此显示公网入口。
- 免费隧道地址不固定：重启服务、断网或隧道服务回收后都会换新地址，以控制台或「邀请对局」里显示的为准。

## 怎么玩

1. 首页点任意棋种的「开始对弈」，弹出开局设置。
2. 选择模式：
   - **联网对战**：填昵称 → 创建房间 → 复制邀请链接发给对方 → 对方打开输入昵称入座 → 房主先手。
   - **人机对战**：选难度（简单 / 普通 / 困难）和执子（先手 / 后手）→ 开始。
   - **同屏双人**：同一台设备轮流落子。
3. 对局中：
   - 点棋子选中，再点目标位置落子（跳棋可连跳，按落点依次点击；国际象棋兵到底线会弹出升变选择）。
   - **提示**：轮到你时点击，棋盘上会出现朱红色标记 / 箭头。联网时对方会收到确认弹窗，同意后才显示。
   - **悔棋**：联网时向对方发申请；人机模式会一次撤回你和 AI 的各一手。
   - **认输 / 求和 / 再来一局**：按提示确认即可。
   - **催一催**（联网）：对方回合时点击，对方会收到铃声与“催你落子”提示；同一房间 15 秒内只能催一次。
   - **对局聊天**（联网）：右侧聊天框点快捷短语或输入文字（最多 60 字）发送，对方实时收到；输入框未聚焦时标题处显示未读条数。

### 规则与计时速查

> 发起人开局时可选总时长（默认棋类 10 分钟、围棋 15 分钟）；所有棋种每步最多思考 90 秒，超时判负，每步第 30 / 60 秒有弹窗与铃声提醒。

| 棋种 | 先手 | 计时 | 胜负与和棋 |
|---|---|---|---|
| 五子棋 | 黑 | 10 分 + 每步 5 秒 | 五连即胜；棋盘下满和棋 |
| 中国象棋 | 红 | 10 分 + 每步 5 秒 | 将死 / 困毙判负；**长将**：同一方连续长将循环第 3 次弹窗警告、第 5 次判负（互相长将时先发起方判负）；60 回合无吃子、普通三次重复局面和棋 |
| 国际象棋 | 白 | 10 分 + 每步 5 秒 | 王车易位、吃过路兵、升变；将死判负；逼和、三次重复、50 回合、子力不足和棋 |
| 围棋 | 黑 | 15 分 + 3 次 30 秒读秒 | 19 路，中国规则数子，贴目 7.5；提子、禁入点、打劫；三次重复局面（三劫循环等）判和；双方连续停一手后数子 |
| 国际跳棋 | 黑 | 10 分 + 每步 5 秒 | 8×8 英式跳棋，吃子必吃、可连跳、升王；对方无子可走判负；40 回合无吃子、三次重复和棋 |
| 黑白棋 | 黑 | 10 分 + 每步 5 秒 | 8×8，落子夹住对方棋子即翻面；无子可下自动跳过；双方都无子可下时子多者胜，相同和棋 |
| 四子棋 | 红 | 10 分 + 每步 5 秒 | 7 列 × 6 行，选列落子到最下方；横、竖、斜四连即胜；棋盘下满和棋 |
| 斗兽棋 | 红 | 10 分 + 每步 5 秒 | 7 列 × 9 行，象狮虎豹狼狗猫鼠大吃小、同级可互吃、鼠吃象；只有鼠能下河，狮虎可跳河（河中有鼠阻挡）；踏入对方陷阱任意可吃；进对方兽穴、吃光对方或对方无子可动胜；连续 60 回合无吃子和棋 |
| 中国跳棋 | 红 | 10 分 + 每步 5 秒 | 六角星 121 格两人版，走一步或连跳；先把 10 子全部送入对面营地者胜；对方无子可走判负 |
| 中国军棋 | 红 | 10 分 + 每步 5 秒 | 5 列 × 12 行明棋，双方各 25 子固定摆放；普通格走一格，铁路（行营处断开）直线滑行，工兵铁路可拐弯；行营内棋子不可被攻击、大本营内棋子不可再动；大吃小、同级同归于尽；炸弹同归于尽，工兵挖雷、他子碰雷同归于尽；夺旗即胜、对方无子可动亦胜；200 半回合无吃子判和 |
| 飞行棋 | 红 | 10 分 + 每步 5 秒 | 双人各 4 机；掷骰 1-6：6 可起飞或前进 6 格，掷 6 后再掷一次；52 格环形航线走 50 格进入 6 格归航道再到终点，超出终点不可走；落点同格击落对方飞机回停机坪；四机全到终点者胜 |
| 九子棋 | 红 | 10 分 + 每步 5 秒 | 7×7 网格取 24 棋位（三层方环）；先各摆 9 子，再沿连线走一格；剩 3 子可飞任意空位；成三子一线（磨坊）吃对方一子（对方全在磨坊才可拆）；对方不足 3 子或无子可动负；50 回合无吃子判和 |
| 播棋 | 红 | 10 分 + 每步 5 秒 | 两行各 6 坑、每坑 4 颗，两侧计分仓；选己方非空坑沿环播撒（过己仓落子、跳对方仓）；落己仓连走；落己方空坑且对面坑有子则连收两坑；一方清空即结算，仓多者胜 |
| 点格棋 | 红 | 10 分 + 每步 5 秒 | 5×5 点围成 4×4 格、40 条边；轮流画相邻边，围完某格第四条边者占地并继续；全部画完占格多者胜，8:8 和棋 |
| 井字棋 | 红 | 10 分 + 每步 5 秒 | 3×3，横竖斜三连即胜；下满无三连和棋 |

## 项目结构

```
棋子世界/
├── src/qizishijie/
│   ├── Main.java                 启动入口（端口探测、打印访问地址）
│   ├── core/
│   │   ├── Game.java             棋种统一接口
│   │   ├── GameException.java    非法着法异常
│   │   ├── Games.java            棋种注册表
│   │   ├── Clock.java            计时器（加秒制 / 读秒制）
│   │   └── Json.java             极简 JSON 读写
│   ├── games/
│   │   ├── Gomoku.java           五子棋规则 + AI
│   │   ├── Reversi.java          黑白棋规则 + AI
│   │   ├── Connect4.java         四子棋规则 + AI
│   │   ├── DouShouQi.java        斗兽棋规则 + AI
│   │   ├── CnCheckers.java       中国跳棋规则 + AI
│   │   ├── Junqi.java            中国军棋（明棋）规则 + AI
│   │   ├── Feixingqi.java        飞行棋规则 + AI
│   │   ├── NineMens.java         九子棋规则 + AI
│   │   ├── Mancala.java          播棋规则 + AI
│   │   ├── DotsAndBoxes.java     点格棋规则 + AI
│   │   ├── TicTacToe.java        井字棋规则 + AI
│   │   ├── Xiangqi.java          中国象棋规则 + AI
│   │   ├── Chess.java            国际象棋规则 + AI
│   │   ├── Go.java               围棋规则 + AI
│   │   └── Draughts.java         国际跳棋规则 + AI
│   └── server/
│       ├── Room.java             房间状态与快照
│       ├── RoomManager.java      房间管理、状态机、计时、AI 调度、SSE 广播
│       ├── SseClient.java        SSE 消息队列
│       ├── Tunnel.java           启动时自动建立公网隧道（tunnelmole → cloudflared → pinggy → localhost.run）
│       └── Server.java           HTTP 接口 + 静态资源 + SSE 推送
├── web/                          前端（原生 HTML / CSS / ES Module + Canvas）
│   ├── index.html
│   ├── css/style.css
│   └── js/{main,home,game,render,net,ui,games,share,music}.js
├── tests/                        规则 / 服务端 / 浏览器端到端测试
├── tools/tunnelmole/             首选隧道客户端（package.json，依赖需 npm install）
├── pages/                        纯静态展示页（Cloudflare Pages 输出目录）
├── screenshots/                  界面截图
├── 开发日志-棋子世界.md
├── 启动棋子世界.bat
├── 开公网隧道.bat
└── 棋子世界.jar
```

## 测试

```bash
# 1) 规则引擎与 AI（perft、特殊规则、终局判定）
javac --release 8 -encoding UTF-8 -d classes $(find src -name "*.java") tests/TestGames.java
java -cp classes TestGames

# 2) 服务端联网 / 提示授权 / 悔棋 / AI 应招（先启动服务在 18080 端口）
java -cp classes qizishijie.Main 18080
node tests/server_test.mjs

# 3) 浏览器端到端（首页 → 同屏落子 → 提示 → 悔棋 → 联网加入 → 授权弹窗 → 认输）
node tests/browser_test.mjs
```

## 说明

- 原有五子棋项目（`JAVA01/src/Game`、`GameOnline`）**未做任何修改**；本项目为独立目录，规则、AI、房间与计时全部用 Java 重新实现。
- 服务端状态保存在内存中，房间 2 小时无活动自动清理；重启服务后房间会失效。
- 源码仓库：<https://github.com/leejh2008/lanqiao-csdn-programm>（`棋子世界/` 目录）。
