package com.smartcalendar.core.conflict;

import com.smartcalendar.core.model.Event;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

public final class ConflictDetector {
    private ConflictDetector() {}

    /** Trùng khi hai khoảng [start, end) chồng nhau. Nối tiếp (end == start) không tính là trùng. */
    public static boolean overlaps(Event a, Event b) {
        return a.start.isBefore(b.end) && b.start.isBefore(a.end);
    }

    public static long overlapMinutes(Event a, Event b) {
        LocalDateTime s = a.start.isAfter(b.start) ? a.start : b.start;
        LocalDateTime e = a.end.isBefore(b.end) ? a.end : b.end;
        return Math.max(0, Duration.between(s, e).toMinutes());
    }

    /** Các sự kiện đang có mà candidate chồng lên (bỏ qua chính nó, sự kiện đã xóa/lưu trữ/hoàn thành). */
    public static List<Event> findConflicts(Event candidate, Collection<Event> existing) {
        List<Event> result = new ArrayList<>();
        for (Event e : existing) {
            if (candidate.id != 0 && candidate.id == e.id) continue;
            if (e.deletedAt != null || e.archived || e.done) continue;
            if (overlaps(candidate, e)) result.add(e);
        }
        return result;
    }

    /** Tìm mọi cặp trùng trong một tập (dùng cho Job 3). Sắp xếp rồi quét: O(n log n + số cặp). */
    public static List<Event[]> findAllPairs(List<Event> events) {
        List<Event> sorted = new ArrayList<>(events);
        sorted.sort(Comparator.comparing((Event e) -> e.start));
        List<Event[]> pairs = new ArrayList<>();
        for (int i = 0; i < sorted.size(); i++) {
            Event a = sorted.get(i);
            for (int j = i + 1; j < sorted.size() && sorted.get(j).start.isBefore(a.end); j++) {
                pairs.add(new Event[]{a, sorted.get(j)});
            }
        }
        return pairs;
    }
}
