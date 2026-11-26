package com.lab9;

import org.apache.spark.SparkConf;
import org.apache.spark.api.java.JavaPairRDD;
import org.apache.spark.api.java.JavaRDD;
import org.apache.spark.api.java.JavaSparkContext;
import scala.Tuple2;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public class Lab9 {

    private static final Pattern PATTERN = Pattern.compile(
            "(?:class|interface)\\s+(\\w+)(?:<[^>]+>)?(?:\\s+extends\\s+([\\w]+(?:\\s*,\\s*[\\w]+)*))?(?:\\s+implements\\s+([\\w]+(?:\\s*,\\s*[\\w]+)*))?"
    );

    public static void main(String[] args) {
        if (args.length < 1) {
            System.err.println("Использование: Lab9 <input_directory>");
            System.exit(1);
        }

        SparkConf conf = new SparkConf().setAppName("Lab9-Spark").setMaster("local[*]");
        JavaSparkContext sc = new JavaSparkContext(conf);

        List<String> allFileContents = new ArrayList<>();
        try (Stream<Path> paths = Files.walk(Paths.get(args[0]))) {
            paths.filter(p -> p.toString().endsWith(".java"))
                 .forEach(p -> {
                     try {
                         String content = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
                         allFileContents.add(content);
                     } catch (IOException e) {
                         System.err.println("Ошибка чтения файла: " + p);
                     }
                 });
        } catch (IOException e) {
            System.err.println("Ошибка обхода директории: " + args[0]);
            System.exit(1);
        }

        JavaRDD<String> fileContents = sc.parallelize(allFileContents);

        JavaPairRDD<String, String> pairs = fileContents.flatMapToPair(content -> {
            List<Tuple2<String, String>> list = new ArrayList<>();
            String clean = content.replaceAll("/\\*[\\s\\S]*?\\*/", " ")
                                  .replaceAll("//.*", "")
                                  .replaceAll("\"[^\"]*\"", "\"\"");
            
            Matcher m = PATTERN.matcher(clean);
            while (m.find()) {
                String child = m.group(1);
                String ext = m.group(2);
                String impl = m.group(3);

                if (ext != null) {
                    for (String parent : ext.split(",")) list.add(new Tuple2<>(parent.trim(), child));
                }
                if (impl != null) {
                    for (String parent : impl.split(",")) list.add(new Tuple2<>(parent.trim(), child));
                }
            }
            return list.iterator();
        });

        JavaPairRDD<String, Iterable<String>> grouped = pairs.groupByKey();

        JavaPairRDD<String, String> formatted = grouped.mapValues(values -> {
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            for (String v : values) {
                if (!first) sb.append(", ");
                sb.append(v);
                first = false;
            }
            sb.append("]");
            return sb.toString();
        });

        List<Tuple2<String, String>> result = formatted.collect();

        for (Tuple2<String, String> t : result) {
            System.out.println(t._1() + " -> " + t._2());
        }

        System.out.println("\nВсего родительских классов: " + result.size());
        System.out.println("Всего наследников: " + pairs.count());

        sc.stop();
    }
}
