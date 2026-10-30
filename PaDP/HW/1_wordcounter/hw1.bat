cd /d D:\Python\OmGTU_IV_course\PaDP\HW\1_wordcounter\spark-wordcount
call mvn clean package -DskipTests
call spark-submit --class com.wordcount.SparkWordCount --master local[*] target\spark-wordcount-1.0-SNAPSHOT.jar input.txt
pause
