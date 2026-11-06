@echo off
chcp 65001 >nul
setlocal

cd /d D:\Python\OmGTU_IV_course\PaDP\lab_7

echo [1/6] Сборка проекта...
cd lab7-hadoop
call mvn clean package -DskipTests -Dfile.encoding=UTF-8
cd ..

echo [2/6] Запуск контейнеров...
docker-compose up -d

echo [3/6] Ожидание готовности NameNode...
:wait_hadoop
for /f "tokens=*" %%i in ('docker inspect -f "{{.State.Health.Status}}" namenode 2^>nul') do set HEALTH=%%i
if not "%HEALTH%"=="healthy" (
    timeout /t 3 /nobreak >nul
    goto wait_hadoop
)

echo [4/6] Подготовка HDFS и загрузка данных...
docker exec namenode hdfs dfsadmin -safemode leave
docker cp input_data namenode:/tmp/input_data
docker exec namenode hdfs dfs -rm -r -f /user/root/input_data
docker exec namenode hdfs dfs -rm -r -f /user/root/output_lab7
docker exec namenode hdfs dfs -mkdir -p /user/root/input_data
rem Копируем КАЖДЫЙ файл из папки, а не саму папку
for /f %%f in ('dir /b /s input_data\*.java') do (
    docker exec namenode hdfs dfs -put -f /tmp/input_data/%%~nxf /user/root/input_data/
)

echo [5/6] Запуск Hadoop MapReduce...
docker cp lab7-hadoop\target\lab7-hadoop-1.0-SNAPSHOT.jar namenode:/tmp/lab7.jar
docker exec namenode hadoop jar /tmp/lab7.jar com.lab7.Lab7 hdfs://namenode:9000/user/root/input_data hdfs://namenode:9000/user/root/output_lab7

echo.
echo [6/6] Результат выполнения:
docker exec namenode hdfs dfs -cat /user/root/output_lab7/part-*

echo.
pause
docker-compose down
