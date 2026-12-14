
@echo off
title ReSort Server Launcher

cd /d "%~dp0\.."

echo =================================
echo       ReSort Server Launcher
echo =================================
echo.

echo Starting FastAPI...
start "ReSort API" powershell -NoExit -Command "Set-Location -LiteralPath '%CD%'; py -m uvicorn main:app --host 0.0.0.0 --port 8000"

echo.
echo Waiting for API to become ready...

start "Cloudflare Tunnel" powershell -NoExit -Command "$ready = $false; for ($i = 0; $i -lt 60; $i++) { try { $r = Invoke-WebRequest -Uri 'http://127.0.0.1:8000/health' -TimeoutSec 2; if ($r.StatusCode -eq 200) { $ready = $true; break } } catch {}; Start-Sleep -Seconds 1 }; if ($ready) { Write-Host 'API is ready! Starting Cloudflare Tunnel...'; cloudflared tunnel --url http://localhost:8000 } else { Write-Host 'API failed to start. Check the FastAPI window.'; Read-Host 'Press Enter to close' }"

echo.
echo ReSort startup commands launched.
pause
