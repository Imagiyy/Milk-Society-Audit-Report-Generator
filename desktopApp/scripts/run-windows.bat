@echo off
title MPCS Audit Report Generator (Desktop v1.4.1)
where java >nul 2>nul
if %errorlevel% neq 0 (
    echo Java 17 or newer is required to run MPCS Audit Desktop.
    echo Download Temurin JDK/JRE 17+ from https://adoptium.net/
    pause
    exit /b 1
)
start "" javaw -jar "%~dp0milk-audit-desktop-1.4.1.jar"
