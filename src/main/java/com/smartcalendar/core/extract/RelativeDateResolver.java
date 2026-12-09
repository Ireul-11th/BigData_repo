package com.smartcalendar.core.extract;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Locale;

/** Quy đổi ngày tương đối thành ngày cụ thể. Luôn tính theo NGÀY ĐĂNG văn bản (ref), không phải hôm nay. */
public final class RelativeDateResolver {
    private RelativeDateResolver() {}

    /** Tuần tính từ thứ Hai đến Chủ nhật. weekRef: null, "sau", "tới", "này", "trước". */
    public static LocalDate weekday(LocalDate ref, DayOfWeek dow, String weekRef) {
        if (weekRef == null) {
            return ref.with(TemporalAdjusters.next(dow)); // lần xuất hiện kế tiếp, sau ngày đăng
        }
        LocalDate monday = ref.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        String w = weekRef.toLowerCase(Locale.ROOT);
        int shift = (w.equals("sau") || w.equals("tới")) ? 7 : w.equals("trước") ? -7 : 0;
        return monday.plusDays(shift + dow.getValue() - 1);
    }

    public static LocalDate dayWord(LocalDate ref, String word) {
        String w = word.toLowerCase(Locale.ROOT);
        if (w.contains("kia") || w.contains("mốt")) return ref.plusDays(2);
        if (w.contains("mai")) return ref.plusDays(1);
        return ref; // hôm nay, tối nay...
    }

    public static LocalDate endOfWeek(LocalDate ref) {
        return ref.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusDays(6);
    }

    /** Ngày tháng tuyệt đối. Thiếu năm thì lấy năm của ngày đăng; nếu lùi quá 30 ngày thì sang năm sau. */
    public static LocalDate absolute(LocalDate ref, int day, int month, Integer year) {
        if (year != null) return LocalDate.of(year, month, day);
        LocalDate d = LocalDate.of(ref.getYear(), month, day);
        if (d.isBefore(ref.minusDays(30))) d = d.plusYears(1);
        return d;
    }
}
