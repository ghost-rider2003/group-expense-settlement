@echo off
title Claude Code + FreeLLMAPI Auto-Installer

echo ============================================
echo  1. Checking Git and Node.js...
echo ============================================
where git >nul 2>nul
if errorlevel 1 (
    echo Installing Git...
    call winget install --id Git.Git -e --accept-source-agreements --accept-package-agreements
) else (
    echo Git is already installed.
)

where node >nul 2>nul
if errorlevel 1 (
    echo Installing Node.js LTS...
    call winget install --id OpenJS.NodeJS.LTS -e --accept-source-agreements --accept-package-agreements
) else (
    echo Node.js is already installed.
)

:: Refresh PATH for this session so git, node, npm, and claude work immediately
set "PATH=%PATH%;C:\Program Files\nodejs;C:\Program Files\Git\cmd;%APPDATA%\npm;%USERPROFILE%\.local\bin"

where node >nul 2>nul
if errorlevel 1 (
    echo [ERROR] Node.js not found in PATH. Please close this window, reopen it, and run again.
    pause
    exit /b 1
)

echo.
echo ============================================
echo  2. Installing Claude Code...
echo ============================================
call npm install -g @anthropic-ai/claude-code

echo.
echo ============================================
echo  3. Setting up FreeLLMAPI in C:\tools\freellmapi...
echo ============================================
if not exist "C:\tools" mkdir "C:\tools"
if not exist "C:\tools\freellmapi" (
    call git clone https://github.com/tashfeenahmed/freellmapi.git C:\tools\freellmapi
) else (
    echo FreeLLMAPI folder already exists, skipping clone.
)

cd /d C:\tools\freellmapi
call npm install

if not exist ".env" (
    echo Generating .env with ENCRYPTION_KEY...
    call node -e "const fs=require('fs'),c=require('crypto'); let env=fs.existsSync('.env.example')?fs.readFileSync('.env.example','utf8'):''; env=env.replace(/^ENCRYPTION_KEY=.*$/m,'').replace(/^PORT=.*$/m,''); env=env.trim()+'\nENCRYPTION_KEY='+c.randomBytes(32).toString('hex')+'\nPORT=3001\n'; fs.writeFileSync('.env', env);"
) else (
    echo .env already exists, keeping existing configuration.
)

echo Building FreeLLMAPI...
call npm run build

echo.
echo ============================================
echo  4. Creating Desktop Shortcut (Start-FreeLLMAPI.bat)...
echo ============================================
(
echo @echo off
echo title FreeLLMAPI Server
echo cd /d C:\tools\freellmapi
echo echo Starting FreeLLMAPI on http://localhost:3001 ...
echo node server\dist\index.js
echo pause
) > "%USERPROFILE%\Desktop\Start-FreeLLMAPI.bat"

echo.
echo ============================================
echo  5. Launching FreeLLMAPI Dashboard...
echo ============================================
start "FreeLLMAPI Server" /d "C:\tools\freellmapi" cmd /k "node server\dist\index.js"
timeout /t 4 /nobreak >nul
start http://localhost:3001

echo.
echo ============================================
echo  ACTION REQUIRED IN BROWSER:
echo  1. Add at least one free provider key (Gemini, Groq, OpenRouter, etc.)
echo  2. Create and copy your Unified API Key from the dashboard.
echo ============================================
echo.
set /p UNIFIED_KEY="Paste your Unified API Key here and press Enter: "

if "%UNIFIED_KEY%"=="" (
    echo [SKIPPED] No key entered. Run this later:
    echo npx freellmapi setup-claude --url http://localhost:3001 --api-key YOUR_KEY
    pause
    exit /b 0
)

echo.
echo ============================================
echo  6. Connecting Claude Code to FreeLLMAPI...
echo ============================================
call npx -y freellmapi setup-claude --url http://localhost:3001 --api-key %UNIFIED_KEY%

echo.
echo ============================================
echo  SETUP COMPLETE!
echo  - Keep the "FreeLLMAPI Server" window open.
echo  - Open a new CMD in any project folder and type: claude
echo ============================================
pause