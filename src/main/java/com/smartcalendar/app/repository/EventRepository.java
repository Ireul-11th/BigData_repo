package com.smartcalendar.app.repository;

import com.smartcalendar.core.model.Event;
import com.smartcalendar.core.model.EventType;
import com.smartcalendar.core.model.Priority;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

import static com.smartcalendar.app.repository.Database.ts;

public class EventRepository {
    private static final String COLS =
            "id,title,description,type,start_time,end_time,priority,source,status,pinned,archived,deleted_at";
    private static final String ACTIVE = "deleted_at IS NULL AND archived=0";
    private final Database db;

    public EventRepository(Database db) {
        this.db = db;
    }

    public long insert(Event e) {
        return db.insert("INSERT INTO events(title,description,type,start_time,end_time,priority,source,status,pinned,archived)"
                        + " VALUES (?,?,?,?,?,?,?,?,?,?)",
                e.title, e.description, e.type.name(), ts(e.start), ts(e.end), e.priority.level,
                e.source, e.done ? "DONE" : "UPCOMING", e.pinned ? 1 : 0, e.archived ? 1 : 0);
    }

    public void update(Event e) {
        db.exec("UPDATE events SET title=?,description=?,type=?,start_time=?,end_time=?,priority=?,status=?,pinned=? WHERE id=?",
                e.title, e.description, e.type.name(), ts(e.start), ts(e.end), e.priority.level,
                e.done ? "DONE" : "UPCOMING", e.pinned ? 1 : 0, e.id);
    }

    public Event find(long id) {
        List<Event> l = list("WHERE id=?", id);
        return l.isEmpty() ? null : l.get(0);
    }

    /** Sự kiện đang hoạt động có khoảng thời gian chồng với [from, to). */
    public List<Event> between(LocalDateTime from, LocalDateTime to) {
        return list("WHERE " + ACTIVE + " AND start_time < ? AND end_time > ? ORDER BY start_time", ts(to), ts(from));
    }

    /** Sắp tới: chưa hoàn thành, bắt đầu trong [from, to). */
    public List<Event> upcoming(LocalDateTime from, LocalDateTime to) {
        return list("WHERE " + ACTIVE + " AND status='UPCOMING' AND start_time >= ? AND start_time < ? ORDER BY start_time",
                ts(from), ts(to));
    }

    /** Chưa hoàn thành và chưa kết thúc tính từ thời điểm from. */
    public List<Event> notEndedFrom(LocalDateTime from) {
        return list("WHERE " + ACTIVE + " AND status='UPCOMING' AND end_time > ? ORDER BY start_time", ts(from));
    }

    public List<Event> allActive() {
        return list("WHERE " + ACTIVE + " ORDER BY start_time");
    }

    public List<Event> trash() {
        return list("WHERE deleted_at IS NOT NULL ORDER BY deleted_at DESC");
    }

    /** Ứng viên để dọn: đã kết thúc trước cutoff, không ghim. */
    public List<Event> endedBefore(LocalDateTime cutoff) {
        return list("WHERE " + ACTIVE + " AND pinned=0 AND end_time < ?", ts(cutoff));
    }

    public void softDelete(long id, LocalDateTime when) {
        db.exec("UPDATE events SET deleted_at=? WHERE id=?", ts(when), id);
    }

    public void restore(long id) {
        db.exec("UPDATE events SET deleted_at=NULL, archived=0 WHERE id=?", id);
    }

    public void archive(long id) {
        db.exec("UPDATE events SET archived=1 WHERE id=?", id);
    }

    public void setDone(long id, boolean done) {
        db.exec("UPDATE events SET status=? WHERE id=?", done ? "DONE" : "UPCOMING", id);
    }

    public void deleteForever(long id) {
        db.exec("DELETE FROM events WHERE id=?", id);
    }

    public int purgeTrashBefore(LocalDateTime cutoff) {
        return db.exec("DELETE FROM events WHERE deleted_at IS NOT NULL AND deleted_at < ?", ts(cutoff));
    }

    private List<Event> list(String where, Object... args) {
        return db.query("SELECT " + COLS + " FROM events " + where, this::map, args);
    }

    private Event map(ResultSet rs) throws SQLException {
        Event e = new Event();
        e.id = rs.getLong("id");
        e.title = rs.getString("title");
        String d = rs.getString("description");
        e.description = d == null ? "" : d;
        e.type = EventType.valueOf(rs.getString("type"));
        e.start = Database.parse(rs.getString("start_time"));
        e.end = Database.parse(rs.getString("end_time"));
        e.priority = Priority.fromLevel(rs.getInt("priority"));
        e.source = rs.getString("source");
        e.done = "DONE".equals(rs.getString("status"));
        e.pinned = rs.getInt("pinned") == 1;
        e.archived = rs.getInt("archived") == 1;
        String del = rs.getString("deleted_at");
        e.deletedAt = del == null ? null : Database.parse(del);
        return e;
    }
}
