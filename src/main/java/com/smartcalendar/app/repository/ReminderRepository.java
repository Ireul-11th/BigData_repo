package com.smartcalendar.app.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.TreeSet;

import static com.smartcalendar.app.repository.Database.ts;

public class ReminderRepository {

    /** Một mốc nhắc đã đến hạn, kèm thông tin sự kiện để hiện thông báo. */
    public static final class Due {
        public long id;
        public long eventId;
        public int offsetMin;
        public LocalDateTime fireAt;
        public String title;
        public LocalDateTime start;
        public LocalDateTime end;

        /** Nhắc bù: thời điểm cần nhắc đã trôi qua hơn 2 phút (máy tắt, ứng dụng đóng...). */
        public boolean late(LocalDateTime now) {
            return fireAt.isBefore(now.minusMinutes(2));
        }
    }

    private static final String BASE =
            "SELECT r.id, r.event_id, r.offset_min, COALESCE(r.snoozed_to, r.fire_at) AS fire, e.title, e.start_time, e.end_time "
                    + "FROM reminders r JOIN events e ON e.id = r.event_id "
                    + "WHERE r.fired = 0 AND e.deleted_at IS NULL AND e.archived = 0 AND e.status = 'UPCOMING' AND e.end_time > ? ";

    private final Database db;

    public ReminderRepository(Database db) {
        this.db = db;
    }

    /** Thay toàn bộ mốc nhắc của sự kiện. Mốc đã quá hạn lúc tạo thì đánh dấu đã phát để không nhắc ồ ạt. */
    public void replaceForEvent(long eventId, List<Integer> offsets, LocalDateTime start) {
        db.exec("DELETE FROM reminders WHERE event_id=?", eventId);
        LocalDateTime now = LocalDateTime.now();
        for (int off : new TreeSet<>(offsets)) {
            LocalDateTime fire = start.minusMinutes(off);
            db.exec("INSERT INTO reminders(event_id, offset_min, fire_at, fired) VALUES (?,?,?,?)",
                    eventId, off, ts(fire), fire.isBefore(now) ? 1 : 0);
        }
    }

    public List<Due> due(LocalDateTime now) {
        return db.query(BASE + "AND COALESCE(r.snoozed_to, r.fire_at) <= ? ORDER BY fire",
                this::map, ts(now), ts(now));
    }

    public Due nextDue(LocalDateTime now) {
        List<Due> l = db.query(BASE + "AND COALESCE(r.snoozed_to, r.fire_at) > ? ORDER BY fire LIMIT 1",
                this::map, ts(now), ts(now));
        return l.isEmpty() ? null : l.get(0);
    }

    public List<Integer> offsetsOf(long eventId) {
        return db.query("SELECT offset_min FROM reminders WHERE event_id=? ORDER BY offset_min DESC",
                rs -> rs.getInt(1), eventId);
    }

    public void markFired(long id) {
        db.exec("UPDATE reminders SET fired=1 WHERE id=?", id);
    }

    public void snooze(long id, LocalDateTime to) {
        db.exec("UPDATE reminders SET snoozed_to=?, fired=0 WHERE id=?", ts(to), id);
    }

    public void deleteForEvent(long eventId) {
        db.exec("DELETE FROM reminders WHERE event_id=?", eventId);
    }

    private Due map(java.sql.ResultSet rs) throws java.sql.SQLException {
        Due d = new Due();
        d.id = rs.getLong(1);
        d.eventId = rs.getLong(2);
        d.offsetMin = rs.getInt(3);
        d.fireAt = Database.parse(rs.getString(4));
        d.title = rs.getString(5);
        d.start = Database.parse(rs.getString(6));
        d.end = Database.parse(rs.getString(7));
        return d;
    }
}
