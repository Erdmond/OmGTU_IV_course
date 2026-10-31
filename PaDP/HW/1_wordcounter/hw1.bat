@echo off
chcp 65001 >nul
setlocal

cd /d D:\Python\OmGTU_IV_course\PaDP\HW\1_wordcounter

echo Сборка проекта...
cd spark-wordcount
call mvn clean package -DskipTests -Dfile.encoding=UTF-8
cd ..

echo Запуск контейнеров...
docker-compose up -d

echo Ожидание готовности NameNode...
:wait_hadoop
for /f "tokens=*" %%i in ('docker inspect -f "{{.State.Health.Status}}" namenode') do set HEALTH=%%i
if not "%HEALTH%"=="healthy" (
    timeout /t 3 /nobreak
    goto wait_hadoop
)

echo Подготовка данных и очистка старых результатов...
docker cp spark-wordcount\input.txt namenode:/tmp/input.txt
docker exec namenode hdfs dfs -mkdir -p /user/root/input
docker exec namenode hdfs dfs -put -f /tmp/input.txt /user/root/input/
docker exec namenode hdfs dfs -rm -r -f /user/root/output_spark
docker exec namenode hdfs dfs -rm -r -f /user/root/output_hadoop
docker exec namenode hdfs dfs -rm -r -f /user/root/output_hadoop_temp

echo Запуск Spark...
docker cp spark-wordcount\target\spark-wordcount-1.0-SNAPSHOT.jar spark-master:/tmp/spark-wordcount.jar
docker exec spark-master /spark/bin/spark-submit --class com.wordcount.SparkWordCount --master spark://spark-master:7077 /tmp/spark-wordcount.jar hdfs://namenode:9000/user/root/input hdfs://namenode:9000/user/root/output_spark

echo Запуск Hadoop...
docker cp spark-wordcount\target\spark-wordcount-1.0-SNAPSHOT.jar namenode:/tmp/hadoop-wordcount.jar
docker exec namenode hadoop jar /tmp/hadoop-wordcount.jar com.wordcount.HadoopWordCount hdfs://namenode:9000/user/root/input hdfs://namenode:9000/user/root/output_hadoop

echo.
echo [ SPARK ]
docker exec namenode hdfs dfs -cat /user/root/output_spark/part-*
echo.
echo [ HADOOP ]
docker exec namenode hdfs dfs -cat /user/root/output_hadoop/part-*

pause
docker-compose down
