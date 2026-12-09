package com.smartcalendar.hadoop.stats;

import com.smartcalendar.core.model.Event;
import com.smartcalendar.core.model.EventType;
import org.apache.hadoop.io.IntWritable;
import org.apache.hadoop.io.LongWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Mapper;

import java.io.IOException;

/** Đọc dòng TSV của Job 1, xuất các khóa: DAY|ngày, TYPE|loại, DEADLINE_DAY|ngày. */
public class StatsMapper extends Mapper<LongWritable, Text, Text, IntWritable> {
    private static final IntWritable ONE = new IntWritable(1);
    private final Text key = new Text();

    @Override
    protected void map(LongWritable k, Text v, Context ctx) throws IOException, InterruptedException {
        Event e;
        try {
            e = Event.fromTsv(v.toString());
        } catch (RuntimeException ex) {
            ctx.getCounter("stats", "bad_lines").increment(1);
            return;
        }
        String day = e.start.toLocalDate().toString();
        emit(ctx, "DAY|" + day);
        emit(ctx, "TYPE|" + e.type.name());
        if (e.type == EventType.DEADLINE) emit(ctx, "DEADLINE_DAY|" + day);
    }

    private void emit(Context ctx, String k) throws IOException, InterruptedException {
        key.set(k);
        ctx.write(key, ONE);
    }
}
