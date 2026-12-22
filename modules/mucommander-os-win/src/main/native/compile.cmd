@echo off
setlocal
for /f "usebackq tokens=*" %%i in (`"%ProgramFiles(x86)%\Microsoft Visual Studio\Installer\vswhere.exe" -latest -products * -property installationPath`) do set "VS=%%i"
if not defined VS exit /b 1
call "%VS%\Common7\Tools\VsDevCmd.bat" -no_logo -arch=%1
if errorlevel 1 exit /b 1
cl /nologo /std:c++20 /EHsc /O2 /MT /DUNICODE /D_UNICODE "%~dp0Share.cpp" /Fe:AmberShare.exe /link /SUBSYSTEM:WINDOWS windowsapp.lib user32.lib
