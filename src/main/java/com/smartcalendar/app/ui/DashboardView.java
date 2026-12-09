package com.smartcalendar.app.ui;

import com.smartcalendar.app.service.HadoopRunner;
import com.smartcalendar.core.model.EventType;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Dashboard: runs MapReduce Job 2 (statistics) and Job 3 (batch conflicts). */
public class DashboardView extends VBox {
    private final HadoopRunner hadoop;
    private final Button run = new Button("Chạy thống kê trên Hadoop");
    private final Label status = new Label("Cần chạy Job 1 ở màn hình Nhập văn bản trước.");
    private final Label eventMetric = new Label("—");
    private final Label conflictMetric = new Label("—");
    private final Label deadlineMetric = new Label("—");
    private final Label topDays = new Label("Sau khi chạy job, ngày có nhiều sự kiện nhất sẽ hiển thị ở đây.");
    private final BarChart<String, Number> bar = new BarChart<>(new CategoryAxis(), new NumberAxis());
    private final PieChart pie = new PieChart();

    private final com.smartcalendar.app.AppConfig cfg;

    public DashboardView(com.smartcalendar.app.AppConfig cfg, HadoopRunner hadoop) {
        this.cfg = cfg;
        this.hadoop = hadoop;
        getStyleClass().add("dashboard-view");
        setSpacing(14);
        setPadding(new Insets(8, 8, 8, 8));

        Label title = new Label("Thống kê Big Data");
        title.getStyleClass().add("page-title");
        Label subtitle = new Label("Tổng hợp kết quả trích xuất, phân bố sự kiện và xung đột lịch");
        subtitle.getStyleClass().add("page-subtitle");
        VBox heading = new VBox(3, title, subtitle);

        run.getStyleClass().addAll("primary", "run-job-button");
        run.setOnAction(a -> runJobs());
        status.getStyleClass().add("status-pill");
        status.setWrapText(true);
        HBox runRow = new HBox(10, run, status);
        runRow.setAlignment(Pos.CENTER_LEFT);
        runRow.getStyleClass().add("dashboard-run-row");

        HBox metrics = new HBox(12,
                metricCard("TỔNG SỰ KIỆN", eventMetric, "Đã trích xuất"),
                metricCard("TRÙNG LỊCH", conflictMetric, "Cặp xung đột tìm thấy"),
                metricCard("DEADLINE", deadlineMetric, "Sự kiện có hạn chót"));
        metrics.getStyleClass().add("dashboard-metrics");
        for (javafx.scene.Node node : metrics.getChildren()) HBox.setHgrow(node, Priority.ALWAYS);

        bar.setTitle("Deadline theo ngày");
        bar.setLegendVisible(false);
        bar.setAnimated(true);
        bar.setPrefHeight(300);
        bar.setMinHeight(240);
        pie.setTitle("Phân bố loại sự kiện");
        pie.setLegendVisible(true);
        pie.setAnimated(true);
        pie.setPrefHeight(300);
        pie.setMinHeight(240);

        VBox barCard = chartCard(bar);
        VBox pieCard = chartCard(pie);
        HBox charts = new HBox(12, barCard, pieCard);
        charts.getStyleClass().add("dashboard-charts");
        HBox.setHgrow(barCard, Priority.ALWAYS);
        HBox.setHgrow(pieCard, Priority.ALWAYS);
        barCard.setMaxWidth(Double.MAX_VALUE);
        pieCard.setMaxWidth(Double.MAX_VALUE);
        VBox.setVgrow(charts, Priority.ALWAYS);

        topDays.getStyleClass().add("summary-strip");
        topDays.setWrapText(true);
        getChildren().addAll(heading, runRow, metrics, charts, topDays);
    }

    private VBox metricCard(String caption, Label value, String detail) {
        Label heading = new Label(caption);
        heading.getStyleClass().add("metric-label");
        value.getStyleClass().add("metric-value");
        Label foot = new Label(detail);
        foot.getStyleClass().add("metric-detail");
        VBox card = new VBox(6, heading, value, foot);
        card.getStyleClass().add("metric-card");
        card.setPadding(new Insets(15, 17, 14, 17));
        return card;
    }

    private VBox chartCard(javafx.scene.Node chart) {
        VBox card = new VBox(chart);
        card.getStyleClass().add("chart-card");
        card.setPadding(new Insets(10));
        VBox.setVgrow(chart, Priority.ALWAYS);
        return card;
    }

    private void runJobs() {
        Task<List<List<String>>> task = new Task<List<List<String>>>() {
            @Override
            protected List<List<String>> call() throws Exception {
                List<List<String>> result = new ArrayList<>();
                result.add(hadoop.runStats());
                result.add(hadoop.runConflicts());
                return result;
            }
        };
        run.setDisable(true);
        run.setText("Đang xử lý...");
        status.setText("Hadoop đang chạy Job 2 và Job 3.");
        task.setOnSucceeded(e -> {
            show(task.getValue().get(0), task.getValue().get(1).size());
            status.setText("Hoàn tất xử lý.");
            run.setText("Chạy lại thống kê");
            run.setDisable(false);
        });
        task.setOnFailed(e -> {
            status.setText("Lỗi: " + task.getException().getMessage());
            run.setText("Thử chạy lại");
            run.setDisable(false);
        });
        Thread t = new Thread(task, "stats-task");
        t.setDaemon(true);
        t.start();
    }

    private void show(List<String> stats, int conflictCount) {
        Map<String, Integer> days = new HashMap<>();
        Map<String, Integer> deadlineDays = new HashMap<>();
        Map<String, Integer> types = new TreeMap<>();
        for (String line : stats) {
            String[] kv = line.split("\\t");
            if (kv.length < 2) continue;
            String key = kv[0];
            int separator = key.indexOf('|');
            if (separator < 0) continue;
            String val = key.substring(separator + 1);
            int n;
            try {
                n = Integer.parseInt(kv[1].trim());
            } catch (NumberFormatException ignored) {
                continue;
            }
            if (key.startsWith("DEADLINE_DAY|")) deadlineDays.put(val, n);
            else if (key.startsWith("DAY|")) days.put(val, n);
            else if (key.startsWith("TYPE|")) types.put(val, n);
        }

        int total = types.values().stream().mapToInt(Integer::intValue).sum();
        UiAnimations.countUp(eventMetric, total, cfg);
        UiAnimations.countUp(conflictMetric, conflictCount, cfg);
        UiAnimations.countUp(deadlineMetric, types.getOrDefault("DEADLINE", 0), cfg);

        List<Map.Entry<String, Integer>> top = new ArrayList<>(deadlineDays.entrySet());
        top.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
        if (top.size() > 10) top = top.subList(0, 10);
        top.sort(Map.Entry.comparingByKey());
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        for (Map.Entry<String, Integer> entry : top) {
            series.getData().add(new XYChart.Data<>(entry.getKey(), entry.getValue()));
        }
        bar.getData().setAll(series);

        pie.getData().clear();
        for (Map.Entry<String, Integer> entry : types.entrySet()) {
            try {
                pie.getData().add(new PieChart.Data(EventType.valueOf(entry.getKey()).label, entry.getValue()));
            } catch (IllegalArgumentException ignored) {
                // Keep unknown future event categories from breaking the dashboard.
            }
        }

        List<Map.Entry<String, Integer>> busy = new ArrayList<>(days.entrySet());
        busy.sort(Map.Entry.<String, Integer>comparingByValue().reversed()
                .thenComparing(Map.Entry.comparingByKey()));
        StringBuilder sb = new StringBuilder("Ngày có nhiều sự kiện nhất: ");
        if (busy.isEmpty()) sb.append("chưa có dữ liệu.");
        for (int i = 0; i < Math.min(5, busy.size()); i++) {
            if (i > 0) sb.append("     ·     ");
            sb.append(busy.get(i).getKey()).append("  (").append(busy.get(i).getValue()).append(')');
        }
        topDays.setText(sb.toString());
    }
}
