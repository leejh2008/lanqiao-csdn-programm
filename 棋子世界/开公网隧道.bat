@echo off
chcp 65001 >nul
set PORT=%1
if "%PORT%"=="" set PORT=8080
set "CF="
where cloudflared >nul 2>nul && set "CF=cloudflared"
if not defined CF if exist "C:\Program Files (x86)\cloudflared\cloudflared.exe" set "CF=C:\Program Files (x86)\cloudflared\cloudflared.exe"
if not defined CF if exist "C:\Program Files\cloudflared\cloudflared.exe" set "CF=C:\Program Files\cloudflared\cloudflared.exe"
if not defined CF (
  echo [棋子世界] 未找到 cloudflared。
  echo 请先在 PowerShell 执行：winget install Cloudflare.cloudflared
  echo 安装完成后重新双击本脚本。
  pause
  exit /b 1
)
echo [棋子世界] 正在为 http://127.0.0.1:%PORT% 建立公网隧道，请稍候...
echo 看到 https://xxxx.trycloudflare.com 后复制发给对方；保持本窗口不要关闭。
echo 如果服务端口不是 8080，请用：开公网隧道.bat 端口号
echo.
"%CF%" tunnel --url http://127.0.0.1:%PORT% --no-autoupdate
pause
