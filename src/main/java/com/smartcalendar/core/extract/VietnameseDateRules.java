package com.smartcalendar.core.extract;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Bộ luật regex nhận diện ngày, giờ, thứ, tiết học trong câu tiếng Việt. */
public final class VietnameseDateRules {

    public static final class DateHit {
        public final int start, end;
        public final LocalDate date;

        DateHit(int start, int end, LocalDate date) {
            this.start = start;
            this.end = end;
            this.date = date;
        }
    }

    public static final class TimeHit {
        public final int start, end;
        public final LocalTime from;
        public final LocalTime to;      // null nếu chỉ có một mốc giờ
        public final boolean period;    // true nếu đến từ "tiết ..."

        TimeHit(int start, int end, LocalTime from, LocalTime to, boolean period) {
            this.start = start;
            this.end = end;
            this.from = from;
            this.to = to;
            this.period = period;
        }
    }

    private static final int F = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    // "ngày 15 tháng 10 (năm 2026)"
    private static final Pattern DATE_TEXT = Pattern.compile(
            "ngày\\s+(\\d{1,2})\\s+tháng\\s+(\\d{1,2})(?:\\s+năm\\s+(\\d{4}))?", F);
    // 15/10/2026, 15-10-2026, 15.10.2026
    private static final Pattern DATE_FULL = Pattern.compile(
            "(?<![\\d/.\\-])(\\d{1,2})[/.\\-](\\d{1,2})[/.\\-](\\d{4})(?![\\d/])", F);
    // (ngày) 15/10 hoặc 15/10/26
    private static final Pattern DATE_SLASH = Pattern.compile(
            "(?:ngày\\s+)?(?<![\\d/.\\-])(\\d{1,2})/(\\d{1,2})(?:/(\\d{4}|\\d{2}))?(?![\\d/])", F);
    // thứ Hai, thứ 4, chủ nhật, CN (+ "tuần sau/tới/này/trước")
    private static final Pattern WEEKDAY = Pattern.compile(
            "(?<!\\p{L})(?:thứ\\s*(hai|ba|tư|bốn|năm|sáu|bảy|[2-7])|(chủ\\s*nhật|cn))(?![\\p{L}\\d])"
                    + "(?:\\s*tuần\\s*(sau|tới|này|trước))?", F);
    private static final Pattern DAY_WORD = Pattern.compile(
            "(?<!\\p{L})(hôm\\s+nay|ngày\\s+mai|ngày\\s+kia|ngày\\s+mốt"
                    + "|(?:sáng|trưa|chiều|tối)\\s+mai|(?:sáng|trưa|chiều|tối)\\s+nay)(?!\\p{L})", F);
    private static final Pattern END_WEEK = Pattern.compile(
            "(?<!\\p{L})cuối\\s+tuần(?:\\s+này)?(?!\\p{L})", F);

    // 17h, 17h30, 17:30, 5 giờ chiều
    private static final Pattern TIME = Pattern.compile(
            "(?<![\\d/:.])(\\d{1,2})(?:\\s*(?:h|giờ)(?!\\p{L})(?:\\s?(\\d{2})(?![\\d/]))?|:(\\d{2})(?!\\d))"
                    + "(?:\\s*(sáng|trưa|chiều|tối)(?!\\p{L}))?", F);
    // tiết 3-5, tiết 1
    private static final Pattern PERIOD = Pattern.compile(
            "(?<!\\p{L})tiết\\s*(\\d{1,2})(?:\\s*(?:-|–|đến)\\s*(\\d{1,2}))?", F);

    private final PeriodTimeTable periods;

    public VietnameseDateRules(PeriodTimeTable periods) {
        this.periods = periods;
    }

    public List<DateHit> findDates(String s, LocalDate published) {
        List<DateHit> hits = new ArrayList<>();

        Matcher m = DATE_TEXT.matcher(s);
        while (m.find()) add(hits, m.start(), m.end(), absolute(published, m.group(1), m.group(2), m.group(3)));

        m = DATE_FULL.matcher(s);
        while (m.find()) add(hits, m.start(), m.end(), absolute(published, m.group(1), m.group(2), m.group(3)));

        m = DATE_SLASH.matcher(s);
        while (m.find()) add(hits, m.start(), m.end(), absolute(published, m.group(1), m.group(2), m.group(3)));

        m = WEEKDAY.matcher(s);
        while (m.find()) {
            DayOfWeek dow = m.group(2) != null ? DayOfWeek.SUNDAY : weekday(m.group(1));
            if (dow == null) continue;
            add(hits, m.start(), m.end(), RelativeDateResolver.weekday(published, dow, m.group(3)));
        }

        m = DAY_WORD.matcher(s);
        while (m.find()) add(hits, m.start(), m.end(), RelativeDateResolver.dayWord(published, m.group(1)));

        m = END_WEEK.matcher(s);
        while (m.find()) add(hits, m.start(), m.end(), RelativeDateResolver.endOfWeek(published));

        hits.sort(Comparator.comparingInt(h -> h.start));
        return hits;
    }

    public List<TimeHit> findTimes(String s) {
        List<TimeHit> hits = new ArrayList<>();

        Matcher pm = PERIOD.matcher(s);
        while (pm.find()) {
            int a = Integer.parseInt(pm.group(1));
            int b = pm.group(2) != null ? Integer.parseInt(pm.group(2)) : a;
            Optional<LocalTime> from = periods.startOf(a);
            Optional<LocalTime> to = periods.endOf(b);
            if (from.isPresent() && to.isPresent()) {
                hits.add(new TimeHit(pm.start(), pm.end(), from.get(), to.get(), true));
            }
        }

        List<TimeHit> clock = new ArrayList<>();
        Matcher m = TIME.matcher(s);
        while (m.find()) {
            int h = Integer.parseInt(m.group(1));
            String mm = m.group(2) != null ? m.group(2) : m.group(3);
            int min = mm == null ? 0 : Integer.parseInt(mm);
            String part = m.group(4) == null ? "" : m.group(4).toLowerCase(Locale.ROOT);
            if ((part.equals("chiều") || part.equals("tối")) && h < 12) h += 12;
            else if (part.equals("trưa") && h < 10) h += 12;
            if (h > 23 || min > 59) continue;
            clock.add(new TimeHit(m.start(), m.end(), LocalTime.of(h, min), null, false));
        }

        // Ghép khoảng giờ: "8h-10h", "8:00 đến 10:00"
        for (int i = 0; i < clock.size(); i++) {
            TimeHit a = clock.get(i);
            if (i + 1 < clock.size()) {
                TimeHit b = clock.get(i + 1);
                String between = s.substring(a.end, b.start);
                if (between.matches("\\s*(?:-|–|đến|tới)\\s*") && b.from.isAfter(a.from)) {
                    hits.add(new TimeHit(a.start, b.end, a.from, b.from, false));
                    i++;
                    continue;
                }
            }
            hits.add(a);
        }
        return hits;
    }

    private static void add(List<DateHit> hits, int start, int end, LocalDate date) {
        if (date == null) return;
        for (DateHit h : hits) {
            if (start < h.end && h.start < end) return; // trùng vị trí với kết quả đã nhận
        }
        hits.add(new DateHit(start, end, date));
    }

    private static LocalDate absolute(LocalDate ref, String d, String mth, String y) {
        try {
            Integer year = null;
            if (y != null) year = Integer.valueOf(y.length() == 2 ? "20" + y : y);
            return RelativeDateResolver.absolute(ref, Integer.parseInt(d), Integer.parseInt(mth), year);
        } catch (DateTimeException | NumberFormatException e) {
            return null; // ví dụ 31/02
        }
    }

    private static DayOfWeek weekday(String w) {
        switch (w.toLowerCase(Locale.ROOT)) {
            case "hai": case "2": return DayOfWeek.MONDAY;
            case "ba": case "3": return DayOfWeek.TUESDAY;
            case "tư": case "bốn": case "4": return DayOfWeek.WEDNESDAY;
            case "năm": case "5": return DayOfWeek.THURSDAY;
            case "sáu": case "6": return DayOfWeek.FRIDAY;
            case "bảy": case "7": return DayOfWeek.SATURDAY;
            default: return null;
        }
    }
}
