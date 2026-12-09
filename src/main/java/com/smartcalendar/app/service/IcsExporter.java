package com.smartcalendar.app.service;

import com.smartcalendar.core.model.Event;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

public final class IcsExporter {
    private static final DateTimeFormatter UTC = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");

    private IcsExporter() {}

    public static void export(List<Event> events, Path file) throws IOException {
        StringBuilder sb = new StringBuilder();
        line(sb, "BEGIN:VCALENDAR");
        line(sb, "VERSION:2.0");
        line(sb, "PRODID:-//SmartCalendar//Big_Data_Schedule//VI");
        line(sb, "CALSCALE:GREGORIAN");
        String stamp = utc(LocalDateTime.now());
        for (Event e : events) {
            line(sb, "BEGIN:VEVENT");
            line(sb, "UID:sc-" + e.id + "@smartcalendar.local");
            line(sb, "DTSTAMP:" + stamp);
            line(sb, "DTSTART:" + utc(e.start));
            line(sb, "DTEND:" + utc(e.end));
            line(sb, "SUMMARY:" + esc(e.title));
            if (e.description != null && !e.description.isEmpty()) line(sb, "DESCRIPTION:" + esc(e.description));
            line(sb, "CATEGORIES:" + esc(e.type.label));
            for (int off : e.reminderOffsets) {
                line(sb, "BEGIN:VALARM");
                line(sb, "ACTION:DISPLAY");
                line(sb, "DESCRIPTION:" + esc("Nhắc: " + e.title));
                line(sb, "TRIGGER:-PT" + off + "M");
                line(sb, "END:VALARM");
            }
            line(sb, "END:VEVENT");
        }
        line(sb, "END:VCALENDAR");
        Files.write(file, sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static String utc(LocalDateTime t) {
        return t.atZone(ZoneId.systemDefault()).withZoneSameInstant(ZoneOffset.UTC).format(UTC);
    }

    private static String esc(String s) {
        return s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,")
                .replace("\r", "").replace("\n", "\\n");
    }

    private static void line(StringBuilder sb, String s) {
        sb.append(s).append("\r\n");
    }
}
