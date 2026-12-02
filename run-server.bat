@echo off
call build.bat
if %ERRORLEVEL% neq 0 exit /b %ERRORLEVEL%
java -cp "bin;lib\mysql-connector-j-9.7.0.jar" com.eservices.web.EServicesServer
