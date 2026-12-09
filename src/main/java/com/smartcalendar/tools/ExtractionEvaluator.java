package com.smartcalendar.tools;

import com.smartcalendar.core.extract.DateTimeExtractor;
import com.smartcalendar.core.model.Event;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class ExtractionEvaluator {

    public static void main(String[] args) throws IOException {
        if (args.length < 2) {
            System.out.println("Dùng: eval <file gán nhãn>  |  bench <file tsv>");
            return;
        }
        List<String> lines = Files.readAllLines(Paths.get(args[1]));
        DateTimeExtractor ex = new DateTimeExtractor();

        if (args[0].equals("bench")) {
            long t0 = System.nanoTime();
            int events = 0;
            for (String l : lines) {
                String[] f = l.split("\t", 3);
                if (f.length < 3) continue;
                events += ex.extract(f[2], LocalDate.parse(f[1]), f[0]).size();
            }
            long ms = (System.nanoTime() - t0) / 1_000_000;
            System.out.printf("%d văn bản, %d sự kiện, %d ms%n", lines.size(), events, ms);
            return;
        }

        int tp = 0, fp = 0, fn = 0;
        for (String l : lines) {
            String[] f = l.split("\t", 4);
            if (f.length < 4) continue;
            Set<String> expected = new HashSet<>(Arrays.asList(f[3].split(";")));
            expected.remove("");
            Set<String> got = ex.extract(f[2], LocalDate.parse(f[1]), f[0]).stream()
                    .map((Event e) -> e.start.toString()).collect(Collectors.toSet());
            for (String g : got) {
                if (expected.contains(g)) tp++;
                else fp++;
            }
            for (String e : expected) {
                if (!got.contains(e)) fn++;
            }
        }
        double p = tp + fp == 0 ? 0 : tp / (double) (tp + fp);
        double r = tp + fn == 0 ? 0 : tp / (double) (tp + fn);
        double f1 = p + r == 0 ? 0 : 2 * p * r / (p + r);
        System.out.printf("TP=%d FP=%d FN=%d  Precision=%.3f  Recall=%.3f  F1=%.3f%n", tp, fp, fn, p, r, f1);
    }
}
