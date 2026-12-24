@echo off
chcp 65001 >nul
cd /d %~dp0
echo 正在启动校园博客系统 v1.1.0（MySQL + 后端 + 前端）...
docker compose up --build -d
if errorlevel 1 (
  echo 启动失败：请确认已安装并启动 Docker Desktop。
  pause
  exit /b 1
)
echo.
echo 启动完成，等待服务就绪后访问：
echo   前端：http://localhost
echo   后端：http://localhost:8080
echo 测试账号：admin / zhangwei / lili，密码均为 123456
echo 停止服务：docker compose down
pause
