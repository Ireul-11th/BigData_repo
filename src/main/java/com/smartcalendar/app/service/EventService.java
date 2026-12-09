package com.smartcalendar.app.service;

import com.smartcalendar.app.AppConfig;
import com.smartcalendar.app.repository.EventRepository;
import com.smartcalendar.app.repository.ReminderRepository;
import com.smartcalendar.core.conflict.ConflictDetector;
import com.smartcalendar.core.model.Event;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class EventService {
    private final EventRepository events;
    private final ReminderRepository reminders;
    private final AppConfig cfg;

    public EventService(EventRepository events, ReminderRepository reminders, AppConfig cfg) {
        this.events = events;
        this.reminders = reminders;
        this.cfg = cfg;
    }

    private void normalize(Event e) {
        if (e.end == null || !e.end.isAfter(e.start)) {
            e.end = e.start.plusMinutes(cfg.durationDefault(e.type));
        }
    }

    /** Các sự kiện đang có mà e chồng lên (rỗng nếu không trùng). */
    public List<Event> conflictsOf(Event e) {
        normalize(e);
        return ConflictDetector.findConflicts(e, events.between(e.start, e.end));
    }

    /** Thêm mới (id == 0) hoặc cập nhật, đồng thời tạo lại mốc nhắc. Việc hỏi người dùng khi trùng lịch nằm ở tầng giao diện. */
    public long save(Event e) {
        normalize(e);
        if (e.id == 0) e.id = events.insert(e);
        else events.update(e);
        if (e.done) reminders.deleteForEvent(e.id);
        else reminders.replaceForEvent(e.id, e.reminderOffsets, e.start);
        return e.id;
    }

    public void delete(long id) {
        events.softDelete(id, LocalDateTime.now());
        reminders.deleteForEvent(id);           // xóa sự kiện thì hủy luôn nhắc nhở đang chờ
    }

    public void complete(long id) {
        events.setDone(id, true);
        reminders.deleteForEvent(id);
    }

    public void restore(long id) {
        Event e = events.find(id);
        if (e == null) return;
        events.restore(id);
        reminders.replaceForEvent(id, cfg.reminderDefaults(e.type), e.start);
    }

    public void deleteForever(long id) {
        events.deleteForever(id);
    }

    public List<Event> week(LocalDate monday) {
        return events.between(monday.atStartOfDay(), monday.plusDays(7).atStartOfDay());
    }

    public List<Event> upcoming24h() {
        LocalDateTime now = LocalDateTime.now();
        return events.upcoming(now, now.plusHours(24));
    }

    public int upcomingCount() {
        return events.notEndedFrom(LocalDateTime.now()).size();
    }

    public List<Event> allActive() {
        return events.allActive();
    }

    public List<Event> allActiveWithReminders() {
        List<Event> list = events.allActive();
        for (Event e : list) e.reminderOffsets = reminders.offsetsOf(e.id);
        return list;
    }

    public List<Event> trash() {
        return events.trash();
    }

    public List<Integer> offsetsOf(long eventId) {
        return reminders.offsetsOf(eventId);
    }

    public String nextReminderText() {
        ReminderRepository.Due d = reminders.nextDue(LocalDateTime.now());
        if (d == null) return "Không có nhắc nhở sắp tới";
        boolean today = d.fireAt.toLocalDate().equals(LocalDate.now());
        String when = d.fireAt.format(DateTimeFormatter.ofPattern(today ? "HH:mm" : "dd/MM HH:mm"));
        return "Nhắc kế tiếp: " + when + " " + d.title;
    }
}
