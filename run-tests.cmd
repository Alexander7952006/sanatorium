@echo off
rem Запуск всех тестов с отчётом покрытия JaCoCo (mvn clean verify).
rem Двойной щелчок по файлу или запуск из терминала. В конце: BUILD SUCCESS - всё прошло,
rem BUILD FAILURE - упал тест или покрыто меньше 80 процентов строк.
rem После успешной сборки открывается отчёт target\site\jacoco\index.html
rem Чужая настройка кодировки (например, -Dfile.encoding=IBM866) мешает Maven найти папку .m2
rem в пути с русскими буквами, поэтому она сбрасывается.
set "JAVA_TOOL_OPTIONS="
set "MVN=%USERPROFILE%\.m2\wrapper\dists\apache-maven-3.9.16-bin\5grr65jo27hi51sujmtcldfovl\apache-maven-3.9.16\bin\mvn.cmd"
if not exist "%MVN%" set "MVN=mvn"
cd /d "%~dp0"
call "%MVN%" -B clean verify
if not errorlevel 1 if not defined NO_PAUSE start "" "target\site\jacoco\index.html"
if not defined NO_PAUSE pause
