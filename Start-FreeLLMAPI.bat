@echo off
title FreeLLMAPI Server
cd /d C:\tools\freellmapi
echo Starting FreeLLMAPI on http://localhost:3001 ...
node server\dist\index.js
