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
echo 提示：保持本窗口不要关闭；跨外网请再双击“开公网隧道.bat”。
echo.
java -jar "棋子世界.jar" %1
pause
