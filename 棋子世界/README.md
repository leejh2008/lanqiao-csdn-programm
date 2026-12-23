# 棋子世界 · 五方棋境

一款以 **Java 为服务端核心** 的多棋种对弈软件：五子棋、中国象棋、国际象棋、围棋（19 路）、国际跳棋（8×8）。浏览器打开链接即可对弈，支持 **联网对战、人机对战、同屏双人**，每种棋都有完整规则、AI 提示与分棋种计时。

![首页](screenshots/home.png)

## 功能一览

| 能力 | 说明 |
|---|---|
| 五种棋完整规则 | 合法走子校验、胜负判定、和棋判定全部在 Java 服务端完成 |
| 联网对战 | 创建房间生成链接 / 6 位房间码，对方打开即入座；断线刷新自动重连 |
| 人机对战 | 简单 / 普通 / 困难三档；玩家可选执先手或后手 |
| 同屏双人 | 一台设备轮流落子，不需要网络 |
| AI 提示 | 服务端计算建议着法并在棋盘上标出；**联网时需对方同意** |
| 分棋种计时 | 象棋 / 国象 / 跳棋 / 五子棋：总时 10 分钟 + 每步 5 秒；围棋：总时 15 分钟 + 3 次 30 秒读秒；超时判负 |
| 实时同步 | SSE 长连接推送，落子、回合、计时、结果、申请弹窗即时到达 |
| 对局操作 | 提示、悔棋（联网需对方同意）、求和、认输、停一手（围棋）、再来一局、棋谱记录 |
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

Windows 也可以双击 `启动棋子世界.bat`。启动后控制台会打印：

```
本机访问：http://localhost:8080
局域网访问：http://192.168.x.x:8080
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

### 跨外网访问

保持 Java 服务窗口不要关闭，双击 `开公网隧道.bat`（需要本机安装 cloudflared）。等十几秒，黑窗口出现：

```
https://xxxx-xxxx.trycloudflare.com
```

把这个地址发给对方即可，任何网络（4G/5G、其他 WiFi）都能打开。

- 如果服务端口不是 8080，把端口作为参数传给脚本：`开公网隧道.bat 8081`。
- 临时隧道地址每次启动都会变，关闭黑窗口即断开；刚生成时可能需要等 1–2 分钟 DNS 才生效。
- 同一 WiFi 下直接用控制台打印的 `http://192.168.x.x:8080` 更快。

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

### 规则与计时速查

| 棋种 | 先手 | 计时 | 胜负与和棋 |
|---|---|---|---|
| 五子棋 | 黑 | 10 分 + 每步 5 秒 | 五连即胜；棋盘下满和棋 |
| 中国象棋 | 红 | 10 分 + 每步 5 秒 | 将死 / 困毙判负；60 回合无吃子、三次重复局面和棋 |
| 国际象棋 | 白 | 10 分 + 每步 5 秒 | 王车易位、吃过路兵、升变；将死判负；逼和、三次重复、50 回合、子力不足和棋 |
| 围棋 | 黑 | 15 分 + 3 次 30 秒读秒 | 19 路，中国规则数子，贴目 7.5；提子、禁入点、打劫；双方连续停一手后数子 |
| 国际跳棋 | 黑 | 10 分 + 每步 5 秒 | 8×8 英式跳棋，吃子必吃、可连跳、升王；对方无子可走判负；40 回合无吃子、三次重复和棋 |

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
│   │   ├── Xiangqi.java          中国象棋规则 + AI
│   │   ├── Chess.java            国际象棋规则 + AI
│   │   ├── Go.java               围棋规则 + AI
│   │   └── Draughts.java         国际跳棋规则 + AI
│   └── server/
│       ├── Room.java             房间状态与快照
│       ├── RoomManager.java      房间管理、状态机、计时、AI 调度、SSE 广播
│       ├── SseClient.java        SSE 消息队列
│       └── Server.java           HTTP 接口 + 静态资源 + SSE 推送
├── web/                          前端（原生 HTML / CSS / ES Module + Canvas）
│   ├── index.html
│   ├── css/style.css
│   └── js/{main,home,game,render,net,ui,games}.js
├── tests/                        规则 / 服务端 / 浏览器端到端测试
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
