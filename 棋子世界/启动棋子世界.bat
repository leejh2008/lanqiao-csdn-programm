@echo off
chcp 65001 >nul
cd /d "%~dp0"
where java >nul 2>nul
if errorlevel 1 (
  echo [棋子世界] 未找到 java。请先安装 JDK/JRE 8 或以上，并把 java 加入 PATH。
  pause
  exit /b 1
)
echo [棋子世界] 正在启动服务，请稍候...
echo 启动后会自动打开浏览器进入游戏；公网入口约 10-20 秒自动就绪，可在页面「邀请对局」中复制。
echo 保持本窗口不要关闭；关闭窗口即停止服务。
echo.
java -jar "棋子世界.jar" %1
pause
