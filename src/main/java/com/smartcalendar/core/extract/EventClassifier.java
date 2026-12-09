package com.smartcalendar.core.extract;

import com.smartcalendar.core.model.EventType;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Đoán loại sự kiện từ từ khóa gần cụm ngày giờ nhất. */
public final class EventClassifier {

    private static Pattern kw(String alternatives) {
        return Pattern.compile("(?<!\\p{L})(?:" + alternatives + ")(?!\\p{L})",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    private static final EventType[] ORDER = {EventType.THI, EventType.DEADLINE, EventType.HOP, EventType.HOC};
    private static final Pattern[] PATTERNS = {
            kw("kỳ thi|thi|kiểm tra|bảo vệ|vấn đáp"),
            kw("hạn nộp|hạn chót|hạn cuối|deadline|nộp|hạn"),
            kw("họp|sinh hoạt|seminar"),
            kw("học bù|buổi học|học|lớp|giảng")
    };

    /** from/to: vị trí cụm ngày trong câu. Từ khóa nào gần nhất thì thắng; hòa thì theo thứ tự THI > DEADLINE > HỌP > HỌC. */
    public EventType classify(String sentence, int from, int to) {
        EventType best = EventType.KHAC;
        int bestDist = Integer.MAX_VALUE;
        for (int i = 0; i < PATTERNS.length; i++) {
            Matcher m = PATTERNS[i].matcher(sentence);
            while (m.find()) {
                int d = m.end() <= from ? from - m.end() : (m.start() >= to ? m.start() - to : 0);
                if (d < bestDist) {
                    bestDist = d;
                    best = ORDER[i];
                }
            }
        }
        return best;
    }
}
