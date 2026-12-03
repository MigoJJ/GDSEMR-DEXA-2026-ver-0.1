@echo off
REM =====================================================================
REM  GDSEMR-DEXA-2026 : Windows Firewall Port 8080 Opener
REM  다른 컴퓨터(진료실/판독실)에서 웹 접속이 가능하도록 윈도우 방화벽에
REM  8080 포트 인바운드 허용 규칙을 추가합니다.
REM =====================================================================

>nul 2>&1 "%SYSTEMROOT%\system32\cacls.exe" "%SYSTEMROOT%\system32\config\system"
if '%errorlevel%' NEQ '0' (
    echo [안내] 관리자 권한이 필요합니다.
    echo 이 파일을 마우스 우클릭한 뒤 "관리자 권한으로 실행"을 선택해 주세요.
    echo.
    pause
    exit /b 1
)

echo [1/2] 윈도우 방화벽에 GDSEMR-DEXA 8080 포트 허용 규칙을 등록합니다...
netsh advfirewall firewall add rule name="GDSEMR-DEXA-Web-8080" dir=in action=allow protocol=TCP localport=8080

if '%errorlevel%' EQU '0' (
    echo.
    echo =====================================================================
    echo  [성공] 윈도우 방화벽 8080 포트가 성공적으로 허용되었습니다!
    echo  이제 다른 컴퓨터(진료실 PC)에서 웹 브라우저로 접속할 수 있습니다.
    echo =====================================================================
) else (
    echo.
    echo [오류] 방화벽 규칙 등록에 실패했습니다. 관리자 권한 여부를 확인하세요.
)

echo.
pause
