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
  echo 请先安装 Cloudflare.cloudflared（winget install Cloudflare.cloudflared），安装完成后重新双击本脚本。
  pause
  exit /b 1
)
echo [棋子世界] 备用脚本：启动棋子世界时已自动建立公网隧道，通常不需要手动运行本脚本。
echo 仅在自动隧道失败、或想单独指定端口时使用。
echo 正在为 http://127.0.0.1:%PORT% 建立公网隧道，请稍候...
echo.
"%CF%" tunnel --url http://127.0.0.1:%PORT% --no-autoupdate
pause
