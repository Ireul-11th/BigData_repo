package com.smartcalendar.core.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Event {
    public long id;
    public String title = "";
    public String description = "";
    public EventType type = EventType.KHAC;
    public LocalDateTime start;
    public LocalDateTime end;
    public Priority priority = Priority.MEDIUM;
    public String source = "manual";
    public boolean done;
    public boolean pinned;
    public boolean archived;
    public LocalDateTime deletedAt;
    public List<Integer> reminderOffsets = new ArrayList<>();

    public Event() {}

    public Event(String title, EventType type, LocalDateTime start, LocalDateTime end) {
        this.title = title;
        this.type = type;
        this.start = start;
        this.end = end;
        this.priority = type.defaultPriority;
    }

    /** Một dòng TSV: nguồn, bắt đầu, kết thúc, loại, ưu tiên, tiêu đề. Dùng làm đầu ra của job Hadoop. */
    public String toTsv() {
        return String.join("\t", clean(source), start.toString(), end.toString(),
                type.name(), priority.name(), clean(title));
    }

    public static Event fromTsv(String line) {
        return fromFields(line.split("\t", 6), 0);
    }

    public static Event fromFields(String[] f, int o) {
        Event e = new Event();
        e.source = f[o];
        e.start = LocalDateTime.parse(f[o + 1]);
        e.end = LocalDateTime.parse(f[o + 2]);
        e.type = EventType.valueOf(f[o + 3]);
        e.priority = Priority.valueOf(f[o + 4]);
        e.title = f[o + 5];
        return e;
    }

    private static String clean(String s) {
        return s == null ? "" : s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
    }
}
