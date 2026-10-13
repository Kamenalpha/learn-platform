@echo off
rem One-click full verification (same steps as .github/workflows/verify.yml).
rem Results: deliverables\ci\verify-result.txt and verify-*.log
setlocal
cd /d "%~dp0..\.."
set "OUT=%CD%\deliverables\ci"
set "RES=%OUT%\verify-result.txt"
if not exist "%OUT%" mkdir "%OUT%"
if exist "E:\JDK\jdk-17.0.12\bin\java.exe" set "JAVA_HOME=E:\JDK\jdk-17.0.12"
if defined JAVA_HOME set "PATH=%JAVA_HOME%\bin;%PATH%"

set "MVN="
for %%I in (mvn.cmd) do set "MVN=%%~$PATH:I"
if not defined MVN if defined MAVEN_HOME if exist "%MAVEN_HOME%\bin\mvn.cmd" set "MVN=%MAVEN_HOME%\bin\mvn.cmd"
if not defined MVN for /d %%D in ("C:\Program Files\JetBrains\IntelliJ IDEA*") do if exist "%%~D\plugins\maven\lib\maven3\bin\mvn.cmd" set "MVN=%%~D\plugins\maven\lib\maven3\bin\mvn.cmd"

set "PY=python"
if exist "%CD%\.venv\Scripts\python.exe" set "PY=%CD%\.venv\Scripts\python.exe"

> "%RES%" echo started=%DATE% %TIME%
for /f %%B in ('git rev-parse --abbrev-ref HEAD') do >> "%RES%" echo branch=%%B
for /f %%C in ('git rev-parse --short HEAD') do >> "%RES%" echo commit=%%C
>> "%RES%" echo java_home=%JAVA_HOME%
>> "%RES%" echo mvn=%MVN%

echo [1/4] layout check ...
"%PY%" scripts\release\check_layout.py > "%OUT%\verify-layout.log" 2>&1
>> "%RES%" echo layout=%ERRORLEVEL%

echo [2/4] backend: clean target + mvn -o test package ...
if not defined MVN goto nomvn
rem maven-clean-plugin is not in the offline repo, so remove target dirs by hand (same effect as clean)
if exist "api\target" rmdir /s /q "api\target"
if exist "services\target" rmdir /s /q "services\target"
if exist "target" rmdir /s /q "target"
call "%MVN%" -o -B test package > "%OUT%\verify-backend.log" 2>&1
>> "%RES%" echo backend=%ERRORLEVEL%
goto front
:nomvn
>> "%RES%" echo backend=SKIP_MVN_NOT_FOUND

:front
cd /d "%~dp0..\..\clientview"
echo [3/4] frontend: npm test ...
call npm test > "%OUT%\verify-front-test.log" 2>&1
>> "%RES%" echo front_test=%ERRORLEVEL%
echo [4/4] frontend: npm run build ...
call npm run build > "%OUT%\verify-front-build.log" 2>&1
>> "%RES%" echo front_build=%ERRORLEVEL%

>> "%RES%" echo finished=%DATE% %TIME%
echo.
type "%RES%"
echo.
echo Done. (0 = pass). You can close this window.
pause
