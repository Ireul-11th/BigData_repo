package com.smartcalendar.hadoop.extract;

import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.conf.Configured;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.NullWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.lib.input.CombineTextInputFormat;
import org.apache.hadoop.mapreduce.lib.input.FileInputFormat;
import org.apache.hadoop.mapreduce.lib.output.FileOutputFormat;
import org.apache.hadoop.util.Tool;
import org.apache.hadoop.util.ToolRunner;

/** Job 1 (map-only): hadoop jar <jar> com.smartcalendar.hadoop.extract.ExtractionDriver <input> <output> */
public class ExtractionDriver extends Configured implements Tool {

    @Override
    public int run(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("Usage: ExtractionDriver <input> <output>");
            return 2;
        }
        Job job = Job.getInstance(getConf(), "smartcalendar-extract");
        job.setJarByClass(ExtractionDriver.class);
        job.setMapperClass(ExtractionMapper.class);
        job.setNumReduceTasks(0);

        job.setInputFormatClass(CombineTextInputFormat.class);     // tránh small files problem
        CombineTextInputFormat.setMaxInputSplitSize(job, 128L * 1024 * 1024);

        job.setOutputKeyClass(NullWritable.class);
        job.setOutputValueClass(Text.class);
        FileInputFormat.addInputPath(job, new Path(args[0]));
        FileOutputFormat.setOutputPath(job, new Path(args[1]));
        return job.waitForCompletion(true) ? 0 : 1;
    }

    public static void main(String[] args) throws Exception {
        System.exit(ToolRunner.run(new Configuration(), new ExtractionDriver(), args));
    }
}
