package com.smartcalendar.app.service;

import com.smartcalendar.app.AppConfig;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class HadoopRunner {
    private static final String PKG = "com.smartcalendar.hadoop.";
    private final AppConfig cfg;

    public HadoopRunner(AppConfig cfg) {
        this.cfg = cfg;
    }

    private String work() {
        return cfg.get("hdfs.workdir", "/smartcalendar");
    }

    public boolean ping() {
        return pingError() == null;
    }

    /** Kiểm tra bằng tiền tố đã lưu. Trả null nếu OK, ngược lại trả lý do lỗi. */
    public String pingError() {
        return pingError(cfg.get("hadoop.prefix", ""));
    }

    /** Kiểm tra với tiền tố tuỳ ý (dùng cho nút "Kiểm tra kết nối" khi chưa bấm Lưu). */
    public String pingError(String prefix) {
        try {
            Process p = new ProcessBuilder(cmdWith(prefix, "hdfs", "dfs", "-ls", "/"))
                    .redirectErrorStream(true)
                    .start();
            StringBuilder out = new StringBuilder();
            Thread reader = new Thread(() -> {
                try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = r.readLine()) != null) out.append(line).append('\n');
                } catch (IOException ignored) {
                    // tiến trình bị dừng
                }
            });
            reader.setDaemon(true);
            reader.start();
            if (!p.waitFor(20, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                return "Quá thời gian chờ (20 giây). NameNode có đang chạy không?";
            }
            reader.join(500);
            if (p.exitValue() == 0) return null;
            String msg = out.toString().trim();
            return msg.isEmpty() ? "Lệnh hdfs thoát với mã " + p.exitValue() : firstLine(msg);
        } catch (IOException e) {
            return "Không chạy được lệnh hdfs: " + e.getMessage();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "Bị gián đoạn";
        }
    }

    private static String firstLine(String s) {
        int i = s.indexOf('\n');
        String line = i < 0 ? s : s.substring(0, i);
        return line.length() > 160 ? line.substring(0, 160) + "…" : line;
    }

    /** Đưa file TSV lên HDFS, chạy Job 1, trả về các dòng sự kiện (TSV). */
    public List<String> runExtraction(Path localTsv) throws IOException, InterruptedException {
        String in = work() + "/input/announcements";
        String out = work() + "/output/events";
        run(null, "hdfs", "dfs", "-mkdir", "-p", in);
        run(null, "hdfs", "dfs", "-put", "-f", localTsv.toString(), in);
        job(PKG + "extract.ExtractionDriver", in, out);
        return cat(out + "/part-*");
    }

    /** Job 2 trên kết quả của Job 1. Dòng trả về: khóa<TAB>số lượng. */
    public List<String> runStats() throws IOException, InterruptedException {
        String out = work() + "/output/stats";
        job(PKG + "stats.StatsDriver", work() + "/output/events", out);
        return cat(out + "/part-r-*");
    }

    /** Job 3 trên kết quả của Job 1. */
    public List<String> runConflicts() throws IOException, InterruptedException {
        String out = work() + "/output/conflicts";
        job(PKG + "conflict.ConflictDriver", work() + "/output/events", out);
        return cat(out + "/part-r-*");
    }

    private void job(String driver, String in, String out) throws IOException, InterruptedException {
        run(null, "hdfs", "dfs", "-rm", "-r", "-f", out);
        int code = run(null, "hadoop", "jar", cfg.get("hadoop.jar", ""), driver, in, out);
        if (code != 0) {
            throw new IOException("Job thất bại (mã " + code + "). Thử chạy lệnh hadoop jar bằng tay để xem log.");
        }
    }

    private List<String> cat(String path) throws IOException, InterruptedException {
        List<String> lines = new ArrayList<>();
        int code = run(lines, "hdfs", "dfs", "-cat", path);
        if (code != 0) throw new IOException("Không đọc được kết quả tại " + path);
        return lines;
    }

    private List<String> cmd(String... args) {
        return cmdWith(cfg.get("hadoop.prefix", ""), args);
    }

    private List<String> cmdWith(String prefixText, String... args) {
        List<String> c = new ArrayList<>();
        String prefix = prefixText == null ? "" : prefixText.trim();
        if (!prefix.isEmpty()) c.addAll(Arrays.asList(prefix.split("\\s+")));
        c.addAll(Arrays.asList(args));
        return c;
    }

    private int run(List<String> sink, String... args) throws IOException, InterruptedException {
        Process p = new ProcessBuilder(cmd(args))
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (sink != null) sink.add(line);
            }
        }
        return p.waitFor();
    }
}
