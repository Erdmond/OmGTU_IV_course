package com.lab7;

import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.Mapper;
import org.apache.hadoop.mapreduce.Reducer;
import org.apache.hadoop.mapreduce.lib.input.FileInputFormat;
import org.apache.hadoop.mapreduce.lib.output.FileOutputFormat;

import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Lab7 {

    public static class InheritanceMapper extends Mapper<Object, Text, Text, Text> {
        private static final Pattern PATTERN = Pattern.compile(
                "(?:class|interface)\\s+(\\w+)(?:<[^>]+>)?(?:\\s+extends\\s+([\\w]+(?:\\s*,\\s*[\\w]+)*))?(?:\\s+implements\\s+([\\w]+(?:\\s*,\\s*[\\w]+)*))?"
        );
        private final Text outKey = new Text();
        private final Text outValue = new Text();

        @Override
        protected void map(Object key, Text value, Context context) throws IOException, InterruptedException {
            String line = value.toString().replaceAll("//.*", "").replaceAll("\"[^\"]*\"", "\"\"");
            Matcher m = PATTERN.matcher(line);
            
            if (m.find()) {
                String child = m.group(1);
                String ext = m.group(2);
                String impl = m.group(3);

                if (ext != null) {
                    for (String parent : ext.split(",")) {
                        outKey.set(parent.trim());
                        outValue.set(child);
                        context.write(outKey, outValue);
                    }
                }
                if (impl != null) {
                    for (String parent : impl.split(",")) {
                        outKey.set(parent.trim());
                        outValue.set(child);
                        context.write(outKey, outValue);
                    }
                }
            }
        }
    }

    public static class InheritanceReducer extends Reducer<Text, Text, Text, Text> {
        private final Text result = new Text();

        @Override
        protected void reduce(Text key, Iterable<Text> values, Context context) throws IOException, InterruptedException {
            StringBuilder children = new StringBuilder("[");
            boolean first = true;
            for (Text val : values) {
                if (!first) children.append(", ");
                children.append(val.toString());
                first = false;
            }
            children.append("]");
            result.set(children.toString());
            context.write(key, result);
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            System.err.println("Usage: Lab7 <input_hdfs_dir> <output_hdfs_dir>");
            System.exit(2);
        }

        Configuration conf = new Configuration();
        Job job = Job.getInstance(conf, "Inheritance Index");
        job.setJarByClass(Lab7.class);
        
        job.setMapperClass(InheritanceMapper.class);
        job.setReducerClass(InheritanceReducer.class);
        job.setNumReduceTasks(1); // Явно указываем 1 редьюсер
        
        job.setOutputKeyClass(Text.class);
        job.setOutputValueClass(Text.class);

        FileInputFormat.addInputPath(job, new Path(args[0]));
        FileOutputFormat.setOutputPath(job, new Path(args[1]));

        System.exit(job.waitForCompletion(true) ? 0 : 1);
    }
}
