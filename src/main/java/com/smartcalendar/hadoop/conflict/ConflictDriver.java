package com.smartcalendar.hadoop.conflict;

import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.conf.Configured;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.lib.input.FileInputFormat;
import org.apache.hadoop.mapreduce.lib.output.FileOutputFormat;
import org.apache.hadoop.util.Tool;
import org.apache.hadoop.util.ToolRunner;

/** Job 3: hadoop jar <jar> com.smartcalendar.hadoop.conflict.ConflictDriver <events-dir> <output> */
public class ConflictDriver extends Configured implements Tool {

    @Override
    public int run(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("Usage: ConflictDriver <input> <output>");
            return 2;
        }
        Job job = Job.getInstance(getConf(), "smartcalendar-conflicts");
        job.setJarByClass(ConflictDriver.class);
        job.setMapperClass(ConflictMapper.class);
        job.setReducerClass(ConflictReducer.class);
        job.setOutputKeyClass(Text.class);
        job.setOutputValueClass(Text.class);
        FileInputFormat.addInputPath(job, new Path(args[0]));
        FileOutputFormat.setOutputPath(job, new Path(args[1]));
        return job.waitForCompletion(true) ? 0 : 1;
    }

    public static void main(String[] args) throws Exception {
        System.exit(ToolRunner.run(new Configuration(), new ConflictDriver(), args));
    }
}
