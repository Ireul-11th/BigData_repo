package com.smartcalendar.app;

import com.smartcalendar.app.repository.Database;
import com.smartcalendar.app.repository.EventRepository;
import com.smartcalendar.app.repository.ReminderRepository;
import com.smartcalendar.core.model.Event;
import com.smartcalendar.core.model.EventType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReminderServiceTest {
    @TempDir
    Path dir;
    private EventRepository events;
    private ReminderRepository reminders;
    private long eventId;
    private LocalDateTime now;

    @BeforeEach
    void setUp() {
        Database db = new Database(dir.resolve("t.db"));
        events = new EventRepository(db);
        reminders = new ReminderRepository(db);
        now = LocalDateTime.now().withNano(0);

        Event e = new Event("Thi Java", EventType.THI, now.plusMinutes(30), now.plusMinutes(120));
        eventId = events.insert(e);
        // mốc 60 phút đã quá hạn lúc tạo => tự đánh dấu đã phát; mốc 10 phút sẽ kích hoạt sau 20 phút nữa
        reminders.replaceForEvent(eventId, Arrays.asList(60, 10), e.start);
    }

    @Test
    void nothingDueYet() {
        assertTrue(reminders.due(now).isEmpty());
    }

    @Test
    void dueAtTheRightTimeThenFiredOnce() {
        List<ReminderRepository.Due> due = reminders.due(now.plusMinutes(25));
        assertEquals(1, due.size());
        assertEquals(10, due.get(0).offsetMin);

        reminders.markFired(due.get(0).id);
        assertTrue(reminders.due(now.plusMinutes(25)).isEmpty());
    }

    @Test
    void snoozeMovesTheReminder() {
        ReminderRepository.Due d = reminders.due(now.plusMinutes(25)).get(0);
        reminders.snooze(d.id, now.plusMinutes(40));
        assertTrue(reminders.due(now.plusMinutes(25)).isEmpty());
        assertEquals(1, reminders.due(now.plusMinutes(41)).size());
    }

    @Test
    void missedReminderIsCaughtUpOnRestart() {
        // "mở lại ứng dụng" lúc 26 phút sau: mốc 10 phút đã lỡ nhưng sự kiện chưa kết thúc => vẫn nhắc bù
        List<ReminderRepository.Due> due = reminders.due(now.plusMinutes(26));
        assertEquals(1, due.size());
        assertTrue(due.get(0).late(now.plusMinutes(26)));
    }
}
