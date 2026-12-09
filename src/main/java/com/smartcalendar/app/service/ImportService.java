package com.smartcalendar.app.service;

import com.smartcalendar.app.AppConfig;
import com.smartcalendar.core.extract.DateTimeExtractor;
import com.smartcalendar.core.model.Event;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Tạo danh sách sự kiện ứng viên từ văn bản (chạy cục bộ hoặc qua Hadoop). */
public class ImportService {
    private final AppConfig cfg;
    private final HadoopRunner hadoop;
    private final DateTimeExtractor extractor = new DateTimeExtractor();

    public ImportService(AppConfig cfg, HadoopRunner hadoop) {
        this.cfg = cfg;
        this.hadoop = hadoop;
    }

    public List<Event> extractLocal(String text, LocalDate published) {
        return applyDefaults(extractor.extract(text, published, "manual-" + published));
    }

    /** .txt: cả file là một văn bản. .tsv: mỗi dòng "mã<TAB>yyyy-MM-dd<TAB>nội dung". */
    public List<Event> extractFile(Path file, LocalDate published) throws IOException {
        String name = file.getFileName().toString().toLowerCase();
        if (!name.endsWith(".tsv")) {
            String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            return applyDefaults(extractor.extract(text, published, file.getFileName().toString()));
        }
        List<Event> all = new ArrayList<>();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            String[] f = line.split("\t", 3);
            if (f.length < 3) continue;
            try {
                all.addAll(extractor.extract(f[2], LocalDate.parse(f[1].trim()), f[0]));
            } catch (RuntimeException ignored) {
                // bỏ dòng sai định dạng
            }
        }
        return applyDefaults(all);
    }

    public List<Event> extractOnHadoop(Path tsv) throws IOException, InterruptedException {
        List<Event> events = new ArrayList<>();
        for (String line : hadoop.runExtraction(tsv)) {
            try {
                events.add(Event.fromTsv(line));
            } catch (RuntimeException ignored) {
                // bỏ dòng hỏng
            }
        }
        return applyDefaults(events);
    }

    private List<Event> applyDefaults(List<Event> list) {
        for (Event e : list) e.reminderOffsets = cfg.reminderDefaults(e.type);
        return list;
    }
}
