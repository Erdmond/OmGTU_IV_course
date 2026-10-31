package com.wordcount;

import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.IntWritable;
import org.apache.hadoop.io.LongWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.Mapper;
import org.apache.hadoop.mapreduce.Reducer;
import org.apache.hadoop.mapreduce.lib.input.FileInputFormat;
import org.apache.hadoop.mapreduce.lib.output.FileOutputFormat;

import java.io.IOException;

public class HadoopWordCount {
    public static class TokenizerMapper extends Mapper<Object, Text, Text, IntWritable> {
        private final static IntWritable one = new IntWritable(1);
        private Text word = new Text();

        public void map(Object key, Text value, Context context) throws IOException, InterruptedException {
            String line = value.toString().toLowerCase();
            String clean = line.replaceAll("[^a-zа-яё0-9\\s]", "");
            String[] tokens = clean.split("\\s+");
            for (String token : tokens) {
                if (!token.isEmpty()) {
                    word.set(token);
                    context.write(word, one);
                }
            }
        }
    }

    public static class IntSumReducer extends Reducer<Text, IntWritable, Text, IntWritable> {
        private IntWritable result = new IntWritable();

        public void reduce(Text key, Iterable<IntWritable> values, Context context) throws IOException, InterruptedException {
            int sum = 0;
            for (IntWritable val : values) {
                sum += val.get();
            }
            result.set(sum);
            context.write(key, result);
        }
    }

    public static class SortMapper extends Mapper<LongWritable, Text, IntWritable, Text> {
        private Text word = new Text();
        private IntWritable negCount = new IntWritable();

        public void map(LongWritable key, Text value, Context context) throws IOException, InterruptedException {
            String line = value.toString();
            int lastTab = line.lastIndexOf('\t');
            if (lastTab > 0) {
                String w = line.substring(0, lastTab);
                int c = Integer.parseInt(line.substring(lastTab + 1).trim());
                word.set(w);
                negCount.set(-c);
                context.write(negCount, word);
            }
        }
    }

    public static class SortReducer extends Reducer<IntWritable, Text, Text, IntWritable> {
        private IntWritable posCount = new IntWritable();

        public void reduce(IntWritable key, Iterable<Text> values, Context context) throws IOException, InterruptedException {
            posCount.set(-key.get());
            for (Text word : values) {
                context.write(word, posCount);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("Usage: HadoopWordCount <input> <output>");
            System.exit(2);
        }

        Path tempPath = new Path(args[1] + "_temp");
        Path finalPath = new Path(args[1]);

        Configuration conf = new Configuration();

        Job job1 = Job.getInstance(conf, "Hadoop Word Count (Step 1)");
        job1.setJarByClass(HadoopWordCount.class);
        job1.setMapperClass(TokenizerMapper.class);
        job1.setCombinerClass(IntSumReducer.class);
        job1.setReducerClass(IntSumReducer.class);
        job1.setOutputKeyClass(Text.class);
        job1.setOutputValueClass(IntWritable.class);
        FileInputFormat.addInputPath(job1, new Path(args[0]));
        FileOutputFormat.setOutputPath(job1, tempPath);
        
        if (!job1.waitForCompletion(true)) {
            System.exit(1);
        }

        Job job2 = Job.getInstance(conf, "Hadoop Word Count Sort (Step 2)");
        job2.setJarByClass(HadoopWordCount.class);
        job2.setMapperClass(SortMapper.class);
        job2.setReducerClass(SortReducer.class);
        job2.setMapOutputKeyClass(IntWritable.class);
        job2.setMapOutputValueClass(Text.class);
        job2.setOutputKeyClass(Text.class);
        job2.setOutputValueClass(IntWritable.class);
        FileInputFormat.addInputPath(job2, tempPath);
        FileOutputFormat.setOutputPath(job2, finalPath);

        boolean success = job2.waitForCompletion(true);
        
        if (success) {
            tempPath.getFileSystem(conf).delete(tempPath, true);
        }
        
        System.exit(success ? 0 : 1);
    }
}
