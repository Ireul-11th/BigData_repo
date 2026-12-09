package com.smartcalendar.app.service;

import com.smartcalendar.app.repository.ReminderRepository;

import java.time.LocalDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Bộ nhắc chạy nền, mỗi phút quét một lần.
 * Lần quét đầu tiên (lúc mở ứng dụng) cũng bắt luôn các mốc đã lỡ => nhắc bù.
 */
public class ReminderService {
    private final ReminderRepository repo;
    private final Consumer<ReminderRepository.Due> onDue;
    private final ScheduledExecutorService ses = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "reminder-scheduler");
        t.setDaemon(true);
        return t;
    });

    public ReminderService(ReminderRepository repo, Consumer<ReminderRepository.Due> onDue) {
        this.repo = repo;
        this.onDue = onDue;
    }

    public void start() {
        ses.scheduleAtFixedRate(this::tick, 0, 1, TimeUnit.MINUTES);
    }

    public void stop() {
        ses.shutdownNow();
    }

    void tick() {
        try {
            for (ReminderRepository.Due d : repo.due(LocalDateTime.now())) {
                repo.markFired(d.id);
                onDue.accept(d);       // callback tự chuyển sang luồng giao diện
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
