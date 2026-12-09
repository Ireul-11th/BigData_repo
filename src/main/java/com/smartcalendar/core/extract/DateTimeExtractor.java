package com.smartcalendar.core.extract;

import com.smartcalendar.core.extract.VietnameseDateRules.DateHit;
import com.smartcalendar.core.extract.VietnameseDateRules.TimeHit;
import com.smartcalendar.core.model.Event;
import com.smartcalendar.core.model.EventType;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Điểm vào của bộ trích xuất: văn bản -> danh sách sự kiện.
 * Không giữ trạng thái ngoài nên gọi an toàn trong hàm map() của Hadoop.
 */
public class DateTimeExtractor {
    private static final Pattern SENTENCE_SPLIT = Pattern.compile("(?<=[.!?;])\\s+|\\R");
    private static final LocalTime DEFAULT_START = LocalTime.of(8, 0);
    private static final LocalTime DEFAULT_DEADLINE = LocalTime.of(23, 0);

    private final VietnameseDateRules rules = new VietnameseDateRules(new PeriodTimeTable());
    private final EventClassifier classifier = new EventClassifier();

    /**
     * @param text      nội dung văn bản
     * @param published ngày đăng/gửi văn bản (mốc để tính ngày tương đối)
     * @param sourceId  mã văn bản gốc
     */
    public List<Event> extract(String text, LocalDate published, String sourceId) {
        List<Event> out = new ArrayList<>();
        if (text == null || text.isBlank()) return out;

        String normalized = Normalizer.normalize(text, Normalizer.Form.NFC).replace('\u00A0', ' ');
        for (String raw : SENTENCE_SPLIT.split(normalized)) {
            String sentence = raw.trim();
            if (sentence.isEmpty()) continue;

            List<DateHit> dates = rules.findDates(sentence, published);
            if (dates.isEmpty()) continue;
            List<TimeHit> times = rules.findTimes(sentence);

            for (DateHit d : dates) {
                TimeHit t = nearest(times, d);
                EventType type = classifier.classify(sentence, d.start, d.end);
                if (type == EventType.KHAC && t != null && t.period) type = EventType.HOC;

                LocalDateTime start;
                LocalDateTime end;
                if (t != null) {
                    start = d.date.atTime(t.from);
                    end = t.to != null ? d.date.atTime(t.to) : start.plusMinutes(type.defaultDurationMin);
                    if (!end.isAfter(start)) end = start.plusMinutes(type.defaultDurationMin);
                } else {
                    start = d.date.atTime(type == EventType.DEADLINE ? DEFAULT_DEADLINE : DEFAULT_START);
                    end = start.plusMinutes(type.defaultDurationMin);
                }

                Event ev = new Event(shorten(sentence, 90), type, start, end);
                ev.description = sentence;
                ev.source = sourceId;
                ev.reminderOffsets = type.defaultReminderList();
                out.add(ev);
            }
        }
        return out;
    }

    private static TimeHit nearest(List<TimeHit> times, DateHit d) {
        TimeHit best = null;
        int bestDist = Integer.MAX_VALUE;
        for (TimeHit t : times) {
            int dist = t.start >= d.end ? t.start - d.end : (t.end <= d.start ? d.start - t.end : 0);
            if (dist < bestDist) {
                bestDist = dist;
                best = t;
            }
        }
        return best;
    }

    private static String shorten(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }
}
