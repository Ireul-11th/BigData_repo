package com.smartcalendar.hadoop.conflict;

import com.smartcalendar.core.model.Event;
import org.apache.hadoop.io.LongWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Mapper;

import java.io.IOException;
import java.time.LocalDate;

/** Gom sự kiện theo ngày: khóa = ngày, giá trị = dòng TSV của sự kiện. */
public class ConflictMapper extends Mapper<LongWritable, Text, Text, Text> {
    private final Text day = new Text();

    @Override
    protected void map(LongWritable key, Text value, Context ctx) throws IOException, InterruptedException {
        Event e;
        try {
            e = Event.fromTsv(value.toString());
        } catch (RuntimeException ex) {
            ctx.getCounter("conflict", "bad_lines").increment(1);
            return;
        }
        LocalDate last = e.end.minusNanos(1).toLocalDate();   // sự kiện qua nửa đêm thì gửi cả hai ngày
        for (LocalDate d = e.start.toLocalDate(); !d.isAfter(last); d = d.plusDays(1)) {
            day.set(d.toString());
            ctx.write(day, value);
        }
    }
}
