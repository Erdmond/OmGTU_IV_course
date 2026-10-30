package com.wordcount;
import org.apache.spark.SparkConf;
import org.apache.spark.api.java.JavaPairRDD;
import org.apache.spark.api.java.JavaRDD;
import org.apache.spark.api.java.JavaSparkContext;
import scala.Tuple2;
import java.util.Arrays;
import java.util.List;

public class SparkWordCount {
    public static void main(String[] args) {
        if (args.length < 1) {
            System.err.println("Usage: SparkWordCount <input_path>");
            System.exit(1);
        }

        SparkConf conf = new SparkConf().setAppName("Spark Word Count Medium").setMaster("local[*]");
        
        try (JavaSparkContext sc = new JavaSparkContext(conf)) {
            JavaRDD<String> lines = sc.textFile(args[0]);

            JavaPairRDD<String, Integer> counts = lines
                .flatMap(line -> {
                    String lower = line.toLowerCase();
                    String clean = lower.replaceAll("[^a-zа-яё0-9\\s]", "");
                    return Arrays.asList(clean.split("\\s+")).iterator();
                })
                .filter(word -> !word.isEmpty())
                .mapToPair(word -> new Tuple2<>(word, 1))
                .reduceByKey(Integer::sum);

            JavaPairRDD<Integer, String> swapped = counts.mapToPair(tuple -> new Tuple2<>(tuple._2(), tuple._1()));
            JavaPairRDD<Integer, String> sorted = swapped.sortByKey(false);
            List<Tuple2<Integer, String>> top10 = sorted.take(10);

            System.out.println("Топ-10 частых слов");
            for (Tuple2<Integer, String> result : top10) {
                System.out.println(result._2() + ": " + result._1());
            }
        }
    }
}
