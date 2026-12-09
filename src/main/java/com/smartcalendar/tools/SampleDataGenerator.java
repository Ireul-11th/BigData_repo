package com.smartcalendar.tools;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.Random;

/** Sinh file TSV: mã<TAB>ngày đăng<TAB>nội dung. Tham số: <số văn bản> <file đầu ra>. */
public class SampleDataGenerator {
    private static final String[] SUBJECTS = {"Big Data", "Java", "Kiến trúc phần mềm", "Trí tuệ nhân tạo", "Robot"};
    private static final String[] WEEKDAYS = {"Hai", "Ba", "Tư", "Năm", "Sáu", "Bảy"};

    public static void main(String[] args) throws IOException {
        int n = args.length > 0 ? Integer.parseInt(args[0]) : 1000;
        String out = args.length > 1 ? args[1] : "data/generated/announcements-" + n + ".tsv";
        Files.createDirectories(Paths.get(out).toAbsolutePath().getParent());
        Random r = new Random(42);

        try (BufferedWriter w = Files.newBufferedWriter(Paths.get(out), StandardCharsets.UTF_8)) {
            for (int i = 0; i < n; i++) {
                LocalDate pub = LocalDate.of(2026, 9, 1).plusDays(r.nextInt(90));
                StringBuilder text = new StringBuilder();
                int sentences = 1 + r.nextInt(3);
                for (int s = 0; s < sentences; s++) text.append(sentence(r)).append(' ');
                w.write("doc-" + i + "\t" + pub + "\t" + text.toString().trim());
                w.newLine();
            }
        }
        System.out.println("Đã ghi " + n + " văn bản vào " + out);
    }

    private static String sentence(Random r) {
        String subject = SUBJECTS[r.nextInt(SUBJECTS.length)];
        String wd = WEEKDAYS[r.nextInt(WEEKDAYS.length)];
        int day = 1 + r.nextInt(28), month = 10 + r.nextInt(3);
        int p = 1 + r.nextInt(5);
        switch (r.nextInt(5)) {
            case 0: return String.format("Sinh viên nộp báo cáo %s trước %dh ngày %02d/%02d.", subject, 8 + r.nextInt(12), day, month);
            case 1: return String.format("Lịch thi %s vào sáng thứ %s tuần sau, tiết %d-%d.", subject, wd, p, p + 1);
            case 2: return String.format("Họp nhóm môn %s vào %dh%02d ngày %02d/%02d.", subject, 8 + r.nextInt(10), r.nextInt(4) * 15, day, month);
            case 3: return String.format("Học bù %s tiết %d-%d thứ %s.", subject, p, p + 1, wd);
            default: return String.format("Deadline %s là ngày %02d tháng %02d năm 2026.", subject, day, month);
        }
    }
}
