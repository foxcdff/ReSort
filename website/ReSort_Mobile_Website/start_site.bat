@echo off
title ReSort Mobile Website
cd /d "%~dp0"
echo ReSort mobile website
echo.
echo Open this address on the same Wi-Fi network:
echo http://YOUR-PC-IP:5500
echo.
echo To find your PC IP, run ipconfig and look for IPv4 Address.
echo.
py -m http.server 5500 --bind 0.0.0.0
pause
