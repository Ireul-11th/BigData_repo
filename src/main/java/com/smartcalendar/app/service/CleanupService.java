package com.smartcalendar.app.service;

import com.smartcalendar.app.AppConfig;
import com.smartcalendar.app.repository.EventRepository;
import com.smartcalendar.app.repository.ReminderRepository;
import com.smartcalendar.core.model.Event;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Tự dọn sự kiện đã qua: chạy lúc khởi động và mỗi 24 giờ. Không đụng vào sự kiện được ghim. */
public class CleanupService {
    private final EventRepository events;
    private final ReminderRepository reminders;
    private final AppConfig cfg;
    private final ScheduledExecutorService ses = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "cleanup");
        t.setDaemon(true);
        return t;
    });

    public CleanupService(EventRepository events, ReminderRepository reminders, AppConfig cfg) {
        this.events = events;
        this.reminders = reminders;
        this.cfg = cfg;
    }

    /** @return số sự kiện đã xử lý */
    public int run(LocalDateTime now) {
        String policy = cfg.get("cleanup.policy", "TRASH");
        int keepDays = cfg.getInt("cleanup.keepDays", 1);
        int trashDays = cfg.getInt("trash.keepDays", 7);

        List<Event> old = events.endedBefore(now.minusDays(keepDays));
        for (Event e : old) {
            reminders.deleteForEvent(e.id);        // hủy nhắc nhở đang chờ
            switch (policy) {
                case "ARCHIVE":
                    events.archive(e.id);
                    break;
                case "DELETE":
                    events.deleteForever(e.id);
                    break;
                default:
                    events.softDelete(e.id, now);  // vào thùng rác
            }
        }
        events.purgeTrashBefore(now.minusDays(trashDays));
        return old.size();
    }

    public void start(Runnable afterRun) {
        ses.scheduleAtFixedRate(() -> {
            try {
                if (run(LocalDateTime.now()) > 0) afterRun.run();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }, 0, 24, TimeUnit.HOURS);
    }
}
