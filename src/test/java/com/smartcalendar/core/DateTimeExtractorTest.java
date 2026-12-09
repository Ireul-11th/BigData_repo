package com.smartcalendar.core;

import com.smartcalendar.core.extract.DateTimeExtractor;
import com.smartcalendar.core.model.Event;
import com.smartcalendar.core.model.EventType;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DateTimeExtractorTest {
    private static final LocalDate PUBLISHED = LocalDate.of(2026, 10, 11);
    private final DateTimeExtractor ex = new DateTimeExtractor();

    @Test
    void absoluteDeadline() {
        List<Event> r = ex.extract("Sinh viên nộp báo cáo trước 17h ngày 15/10.", PUBLISHED, "d1");
        assertEquals(1, r.size());
        assertEquals(EventType.DEADLINE, r.get(0).type);
        assertEquals(LocalDateTime.of(2026, 10, 15, 17, 0), r.get(0).start);
    }

    @Test
    void weekdayNextWeekWithPeriod() {
        List<Event> r = ex.extract("Lịch thi Java vào sáng thứ Tư tuần sau, tiết 1-2.", PUBLISHED, "d2");
        assertEquals(1, r.size());
        assertEquals(EventType.THI, r.get(0).type);
        assertEquals(LocalDateTime.of(2026, 10, 14, 7, 0), r.get(0).start);
        assertEquals(LocalDateTime.of(2026, 10, 14, 8, 40), r.get(0).end);
    }

    @Test
    void tomorrowAfternoon() {
        List<Event> r = ex.extract("Họp nhóm ngày mai lúc 5 giờ chiều.", PUBLISHED, "d3");
        assertEquals(1, r.size());
        assertEquals(EventType.HOP, r.get(0).type);
        assertEquals(LocalDateTime.of(2026, 10, 12, 17, 0), r.get(0).start);
    }

    @Test
    void relativeDatesUsePublishedDateNotToday() {
        List<Event> a = ex.extract("Họp ngày mai lúc 9h.", LocalDate.of(2025, 1, 10), "a");
        assertEquals(LocalDate.of(2025, 1, 11), a.get(0).start.toLocalDate());
    }

    @Test
    void textWithoutDateGivesNothing() {
        assertTrue(ex.extract("Chúc các bạn học tốt.", PUBLISHED, "d4").isEmpty());
    }
}
