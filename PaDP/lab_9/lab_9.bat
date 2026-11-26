@echo off
chcp 65001 >nul

cd /d D:\Python\OmGTU_IV_course\PaDP\lab_9\lab9-spark
call mvn clean package -DskipTests -Dfile.encoding=UTF-8
cd ..
java --add-opens=java.base/sun.nio.ch=ALL-UNNAMED ^
     --add-opens=java.base/java.lang=ALL-UNNAMED ^
     --add-opens=java.base/java.util=ALL-UNNAMED ^
     --add-opens=java.base/java.lang.reflect=ALL-UNNAMED ^
     -jar lab9-spark\target\lab9-spark-1.0-SNAPSHOT.jar ..\lab_3\spring-framework-main
pause
