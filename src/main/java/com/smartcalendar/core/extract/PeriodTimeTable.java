package com.smartcalendar.core.extract;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

/** Quy đổi "tiết học" sang giờ thực tế. */
public final class PeriodTimeTable {
    private static final int PERIOD_MINUTES = 50;
    private final Map<Integer, LocalTime> starts = new HashMap<>();

    public PeriodTimeTable() {
        Properties p = new Properties();
        try (InputStream in = PeriodTimeTable.class.getResourceAsStream("/period-timetable.properties")) {
            if (in != null) p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // dùng bảng mặc định bên dưới
        }
        for (String key : p.stringPropertyNames()) {
            if (!key.startsWith("period.")) continue;
            try {
                starts.put(Integer.parseInt(key.substring(7)), LocalTime.parse(p.getProperty(key).trim()));
            } catch (RuntimeException ignored) {
                // bỏ dòng sai
            }
        }
        if (starts.isEmpty()) {
            String[] def = {"07:00", "07:50", "08:40", "09:30", "10:20", "11:10",
                    "13:00", "13:50", "14:40", "15:30", "16:20", "17:10"};
            for (int i = 0; i < def.length; i++) starts.put(i + 1, LocalTime.parse(def[i]));
        }
    }

    public Optional<LocalTime> startOf(int period) {
        return Optional.ofNullable(starts.get(period));
    }

    public Optional<LocalTime> endOf(int period) {
        return startOf(period).map(t -> t.plusMinutes(PERIOD_MINUTES));
    }
}
