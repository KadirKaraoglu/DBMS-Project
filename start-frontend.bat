@echo off
title SHSU Airlines - Local Server
echo ========================================================
echo   Starting SHSU Airlines Frontend Server (No-Cache)
echo   Address: http://localhost:5500
echo ========================================================
cd /d "C:\repos\DBMS-Project"
timeout /t 1 >nul
start http://localhost:5500
python serve.py
pause
