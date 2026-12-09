package com.smartcalendar.app;

import com.smartcalendar.app.repository.Database;
import com.smartcalendar.app.repository.EventRepository;
import com.smartcalendar.app.repository.ReminderRepository;
import com.smartcalendar.app.service.CleanupService;
import com.smartcalendar.core.model.Event;
import com.smartcalendar.core.model.EventType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CleanupServiceTest {
    @TempDir
    Path dir;
    private EventRepository events;
    private CleanupService cleanup;
    private final LocalDateTime now = LocalDateTime.now().withNano(0);

    @BeforeEach
    void setUp() {
        Database db = new Database(dir.resolve("t.db"));
        events = new EventRepository(db);
        ReminderRepository reminders = new ReminderRepository(db);
        AppConfig cfg = new AppConfig();
        cfg.set("cleanup.policy", "TRASH");      // chỉ đổi trong bộ nhớ, không lưu ra file
        cfg.set("cleanup.keepDays", "1");
        cfg.set("trash.keepDays", "7");
        cleanup = new CleanupService(events, reminders, cfg);
    }

    private long add(String title, LocalDateTime start, boolean pinned) {
        Event e = new Event(title, EventType.KHAC, start, start.plusHours(1));
        e.pinned = pinned;
        return events.insert(e);
    }

    @Test
    void movesOldEventsToTrashAndKeepsOthers() {
        add("cũ", now.minusDays(3), false);
        add("cũ nhưng ghim", now.minusDays(3), true);
        add("sắp tới", now.plusDays(2), false);

        assertEquals(1, cleanup.run(now));
        assertEquals(1, events.trash().size());
        assertEquals("cũ", events.trash().get(0).title);
        assertEquals(2, events.allActive().size());     // sự kiện ghim và sự kiện sắp tới còn nguyên
    }

    @Test
    void trashIsEmptiedAfterKeepDays() {
        add("cũ", now.minusDays(3), false);
        cleanup.run(now);
        cleanup.run(now.plusDays(8));                   // thùng rác giữ 7 ngày
        assertEquals(0, events.trash().size());
    }
}
