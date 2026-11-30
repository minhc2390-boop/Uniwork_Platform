@echo off
chcp 65001 > nul
echo ========================================================
echo   Dang khoi dong UniWork Platform (Spring Boot)...
echo ========================================================

set "MVN_PATH=C:\Users\KHANH\.m2\wrapper\dists\apache-maven-3.10.0\2aaba761688b1a6ea5a46e7e5f4d5406ed7a75ee8da95e5e3079863a23461c9b\bin\mvn.cmd"

where mvn >nul 2>nul
if %errorlevel% equ 0 (
    echo [INFO] Su dung lenh mvn he thong...
    mvn spring-boot:run
) else (
    if exist "%MVN_PATH%" (
        echo [INFO] Su dung Maven tai .m2...
        "%MVN_PATH%" spring-boot:run
    ) else (
        echo [ERROR] Khong tim thay Maven!
        pause
    )
)
pause
