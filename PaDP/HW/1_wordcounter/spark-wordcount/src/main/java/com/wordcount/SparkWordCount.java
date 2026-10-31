package com.wordcount;

import org.apache.spark.SparkConf;
import org.apache.spark.api.java.JavaPairRDD;
import org.apache.spark.api.java.JavaRDD;
import org.apache.spark.api.java.JavaSparkContext;
import scala.Tuple2;
import java.util.Arrays;

public class SparkWordCount {
    public static void main(String[] args) {
        if (args.length < 2) {
            System.err.println("Usage: SparkWordCount <input_path> <output_path>");
            System.exit(1);
        }

        SparkConf conf = new SparkConf().setAppName("Spark Sorted Word Count").setMaster("spark://spark-master:7077");
        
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

            JavaPairRDD<String, Integer> sortedCounts = counts
                .mapToPair(tuple -> new Tuple2<>(tuple._2(), tuple._1()))
                .sortByKey(false)
                .mapToPair(tuple -> new Tuple2<>(tuple._2(), tuple._1()));

            sortedCounts.saveAsTextFile(args[1]);
            System.out.println("Sorted Word Count completed successfully!");
        }
    }
}
