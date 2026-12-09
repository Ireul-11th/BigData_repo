package com.smartcalendar.hadoop.conflict;

import com.smartcalendar.core.conflict.ConflictDetector;
import com.smartcalendar.core.model.Event;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Reducer;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Mỗi ngày: so sánh các sự kiện, xuất mỗi cặp trùng: ngày, số phút trùng, sự kiện A, sự kiện B (đều dạng TSV). */
public class ConflictReducer extends Reducer<Text, Text, Text, Text> {

    @Override
    protected void reduce(Text day, Iterable<Text> values, Context ctx) throws IOException, InterruptedException {
        List<Event> events = new ArrayList<>();
        for (Text t : values) {
            try {
                events.add(Event.fromTsv(t.toString()));   // Hadoop dùng lại đối tượng Text nên đọc ngay
            } catch (RuntimeException ignored) {
                // bỏ dòng hỏng
            }
        }
        for (Event[] p : ConflictDetector.findAllPairs(events)) {
            long minutes = ConflictDetector.overlapMinutes(p[0], p[1]);
            ctx.write(day, new Text(minutes + "\t" + p[0].toTsv() + "\t" + p[1].toTsv()));
        }
    }
}
