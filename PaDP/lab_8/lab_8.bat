@echo off
chcp 65001 >nul
setlocal

cd /d D:\Python\OmGTU_IV_course\PaDP\lab_8\lab8-akka
call mvn clean package -DskipTests -Dfile.encoding=UTF-8
cd ..
java -jar lab8-akka\target\lab8-akka-1.0-SNAPSHOT.jar ..\lab_3\spring-framework-main 8
pause
