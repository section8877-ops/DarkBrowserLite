@echo off
chcp 65001 >nul
cd /d "%~dp0"

echo [1/2] 변경된 파일을 GitHub으로 올립니다...
git add .
git commit -m "DarkBrowser Lite v3.0"
git push

if %errorlevel% neq 0 (
    echo.
    echo [오류] 업로드에 실패했습니다. 위 메시지를 확인하세요.
    pause
    exit /b %errorlevel%
)

echo.
echo [2/2] 완료! GitHub Actions 페이지를 엽니다.
start https://github.com/section8877-ops/DarkBrowserLite/actions
pause
