package com.smartcalendar.app;

import com.smartcalendar.core.model.EventType;
import com.smartcalendar.core.model.ReminderRule;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Properties;

/** Cấu hình: mặc định trong resources/config.properties, người dùng ghi đè ở ~/.smartcalendar/config.properties. */
public final class AppConfig {
    private static final Path DIR = Paths.get(System.getProperty("user.home"), ".smartcalendar");
    private final Properties props = new Properties();

    public AppConfig() {
        try (InputStream in = AppConfig.class.getResourceAsStream("/config.properties")) {
            if (in != null) props.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // dùng giá trị mặc định trong code
        }
        try {
            Files.createDirectories(DIR.resolve("exports"));
            Files.createDirectories(DIR.resolve("logs"));
            Path user = DIR.resolve("config.properties");
            if (Files.exists(user)) {
                try (Reader r = Files.newBufferedReader(user, StandardCharsets.UTF_8)) {
                    props.load(r);
                }
            }
        } catch (IOException ignored) {
            // bỏ qua
        }
    }

    public static Path dir() {
        return DIR;
    }

    public String get(String key, String def) {
        return props.getProperty(key, def);
    }

    public int getInt(String key, int def) {
        try {
            return Integer.parseInt(props.getProperty(key, "").trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public boolean getBool(String key, boolean def) {
        String v = props.getProperty(key);
        return v == null ? def : Boolean.parseBoolean(v.trim());
    }

    public void set(String key, String value) {
        props.setProperty(key, value);
    }

    public void save() throws IOException {
        Files.createDirectories(DIR);
        try (Writer w = Files.newBufferedWriter(DIR.resolve("config.properties"), StandardCharsets.UTF_8)) {
            props.store(w, "Smart Calendar");
        }
    }

    public List<Integer> reminderDefaults(EventType t) {
        return ReminderRule.parse(props.getProperty("reminder.default." + t.name(), ""));
    }

    public int durationDefault(EventType t) {
        return getInt("duration.default." + t.name(), t.defaultDurationMin);
    }
}
