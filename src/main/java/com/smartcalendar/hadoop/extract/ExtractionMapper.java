package com.smartcalendar.hadoop.extract;

import com.smartcalendar.core.extract.DateTimeExtractor;
import com.smartcalendar.core.model.Event;
import org.apache.hadoop.io.LongWritable;
import org.apache.hadoop.io.NullWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Mapper;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

public class ExtractionMapper extends Mapper<LongWritable, Text, NullWritable, Text> {
    private final DateTimeExtractor extractor = new DateTimeExtractor();
    private final Text out = new Text();

    @Override
    protected void map(LongWritable key, Text value, Context ctx) throws IOException, InterruptedException {
        String[] f = value.toString().split("\t", 3);
        if (f.length < 3) {
            ctx.getCounter("extract", "bad_lines").increment(1);
            return;
        }
        LocalDate published;
        try {
            published = LocalDate.parse(f[1].trim());
        } catch (DateTimeParseException e) {
            ctx.getCounter("extract", "bad_lines").increment(1);
            return;
        }
        ctx.getCounter("extract", "docs").increment(1);
        for (Event ev : extractor.extract(f[2], published, f[0])) {
            out.set(ev.toTsv());
            ctx.write(NullWritable.get(), out);
            ctx.getCounter("extract", "events").increment(1);
        }
    }
}
