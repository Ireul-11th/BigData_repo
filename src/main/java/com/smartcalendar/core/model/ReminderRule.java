package com.smartcalendar.core.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** Tiện ích cho "mốc nhắc": số phút trước khi sự kiện bắt đầu. */
public final class ReminderRule {
    private ReminderRule() {}

    public static LocalDateTime fireAt(LocalDateTime start, int offsetMin) {
        return start.minusMinutes(offsetMin);
    }

    public static String label(int offsetMin) {
        if (offsetMin % 1440 == 0) return "Trước " + (offsetMin / 1440) + " ngày";
        if (offsetMin % 60 == 0) return "Trước " + (offsetMin / 60) + " giờ";
        return "Trước " + offsetMin + " phút";
    }

    /** "1440, 180, 30" -> [1440, 180, 30]; bỏ qua giá trị sai. */
    public static List<Integer> parse(String csv) {
        List<Integer> out = new ArrayList<>();
        if (csv == null) return out;
        for (String part : csv.split(",")) {
            try {
                int v = Integer.parseInt(part.trim());
                if (v > 0 && !out.contains(v)) out.add(v);
            } catch (NumberFormatException ignored) {
                // bỏ qua
            }
        }
        return out;
    }

    public static String join(List<Integer> offsets) {
        return offsets.stream().map(String::valueOf).collect(Collectors.joining(","));
    }
}
