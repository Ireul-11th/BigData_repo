package com.smartcalendar.app.ui;

import com.smartcalendar.app.AppConfig;
import com.smartcalendar.app.service.EventService;
import com.smartcalendar.core.conflict.ConflictDetector;
import com.smartcalendar.core.model.Event;
import com.smartcalendar.core.model.Priority;
import javafx.animation.Interpolator;
import javafx.animation.ScaleTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Weekly calendar UI. Business logic and event timing remain in EventService. */
public class WeekView extends BorderPane {
    private static final int START_H = 7, END_H = 22;
    private static final double HOUR_H = 48, GUTTER = 50;
    private static final String[] DAY = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final AppConfig cfg;
    private final EventService es;
    private final Consumer<Event> onEdit;
    private int blockSequence;
    private LocalDate monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

    private final Label range = new Label();
    private final HBox header = new HBox(0);
    private final HBox columns = new HBox(0);

    public WeekView(AppConfig cfg, EventService es, Consumer<Event> onEdit) {
        this.cfg = cfg;
        this.es = es;
        this.onEdit = onEdit;
        getStyleClass().add("week-view");

        Button prev = new Button("‹");
        prev.getStyleClass().add("calendar-arrow");
        prev.setTooltip(new Tooltip("Tuần trước"));
        prev.setOnAction(a -> shift(-7));

        Button next = new Button("›");
        next.getStyleClass().add("calendar-arrow");
        next.setTooltip(new Tooltip("Tuần sau"));
        next.setOnAction(a -> shift(7));

        Button today = new Button("Hôm nay");
        today.getStyleClass().addAll("secondary-button", "today-button");
        today.setOnAction(a -> {
            monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            refresh();
        });

        Label title = new Label("Lịch tuần");
        title.getStyleClass().add("page-title");
        Label description = new Label("Lịch học, cuộc họp và deadline của bạn");
        description.getStyleClass().add("page-subtitle");
        VBox heading = new VBox(3, title, description);

        range.getStyleClass().add("date-range");
        HBox dateControls = new HBox(7, prev, range, next, today);
        dateControls.getStyleClass().add("date-controls");
        dateControls.setAlignment(Pos.CENTER_RIGHT);

        Region spacer = new Region();
        HBox.setHgrow(spacer, javafx.scene.layout.Priority.ALWAYS);
        HBox titleRow = new HBox(16, heading, spacer, dateControls);
        titleRow.setAlignment(Pos.CENTER_LEFT);
        titleRow.getStyleClass().add("calendar-toolbar");

        header.getStyleClass().add("calendar-header");
        columns.getStyleClass().add("calendar-grid");

        ScrollPane scroll = new ScrollPane(columns);
        scroll.getStyleClass().add("calendar-scroll");
        scroll.setFitToWidth(true);
        scroll.setPannable(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);

        VBox top = new VBox(13, titleRow, header);
        top.setPadding(new Insets(8, 4, 0, 4));
        setTop(top);
        setCenter(scroll);
        BorderPane.setMargin(scroll, new Insets(0, 4, 4, 4));
        refresh();
    }

    private void shift(int days) {
        monday = monday.plusDays(days);
        refresh();
    }

    public void refresh() {
        range.setText(monday.format(DateTimeFormatter.ofPattern("dd/MM")) + "  –  "
                + monday.plusDays(6).format(DMY));
        header.getChildren().clear();
        columns.getChildren().clear();
        blockSequence = 0;

        Region pad = new Region();
        pad.setMinWidth(GUTTER);
        pad.setPrefWidth(GUTTER);
        pad.getStyleClass().add("calendar-gutter");
        header.getChildren().add(pad);

        VBox hours = new VBox();
        hours.getStyleClass().add("hour-gutter");
        hours.setMinWidth(GUTTER);
        hours.setPrefWidth(GUTTER);
        for (int h = START_H; h < END_H; h++) {
            Label l = new Label(String.format("%02d:00", h));
            l.getStyleClass().addAll("sub", "hour-label");
            l.setPrefSize(GUTTER - 5, HOUR_H);
            l.setMinHeight(HOUR_H);
            l.setAlignment(Pos.TOP_RIGHT);
            hours.getChildren().add(l);
        }
        columns.getChildren().add(hours);

        Map<LocalDate, List<Event>> byDay = new HashMap<>();
        for (Event e : es.week(monday)) {
            byDay.computeIfAbsent(e.start.toLocalDate(), k -> new ArrayList<>()).add(e);
        }

        for (int i = 0; i < 7; i++) {
            LocalDate d = monday.plusDays(i);
            boolean isToday = d.equals(LocalDate.now());
            Label dayName = new Label(DAY[i]);
            dayName.getStyleClass().add("day-name");
            Label dateNum = new Label(String.valueOf(d.getDayOfMonth()));
            dateNum.getStyleClass().add("date-number");
            if (isToday) dateNum.getStyleClass().add("today-number");
            VBox dayHead = new VBox(4, dayName, dateNum);
            dayHead.setAlignment(Pos.CENTER);
            dayHead.getStyleClass().add("day-header");
            if (isToday) dayHead.getStyleClass().add("today-header");
            dayHead.setMaxWidth(Double.MAX_VALUE);
            dayHead.setMinWidth(84);
            dayHead.setPrefWidth(100);
            Ui.hgrow(dayHead);
            header.getChildren().add(dayHead);

            Pane col = column(d, byDay.getOrDefault(d, new ArrayList<>()));
            columns.getChildren().add(col);
        }
    }

    private Pane column(LocalDate day, List<Event> events) {
        Pane col = new Pane();
        col.getStyleClass().add("day-col");
        if (day.equals(LocalDate.now())) col.getStyleClass().add("today-col");
        double height = HOUR_H * (END_H - START_H);
        col.setPrefHeight(height);
        col.setMinHeight(height);
        col.setMinWidth(84);
        col.setPrefWidth(100);
        Ui.hgrow(col);

        for (int h = 0; h < END_H - START_H; h++) {
            Region line = new Region();
            line.getStyleClass().add("hour-line");
            line.setLayoutY(h * HOUR_H);
            line.setPrefHeight(1);
            line.prefWidthProperty().bind(col.widthProperty());
            col.getChildren().add(line);
        }

        events.sort(Comparator.comparing((Event e) -> e.start));
        List<Event> cluster = new ArrayList<>();
        LocalDateTime clusterEnd = null;
        for (Event e : events) {
            if (clusterEnd != null && !e.start.isBefore(clusterEnd)) {
                place(col, cluster);
                cluster = new ArrayList<>();
                clusterEnd = null;
            }
            cluster.add(e);
            if (clusterEnd == null || e.end.isAfter(clusterEnd)) clusterEnd = e.end;
        }
        if (!cluster.isEmpty()) place(col, cluster);

        if (day.equals(LocalDate.now())) {
            LocalDateTime now = LocalDateTime.now();
            double y = ((now.getHour() - START_H) * 60 + now.getMinute()) / 60.0 * HOUR_H;
            if (y >= 0 && y <= height) {
                Region nowLine = new Region();
                nowLine.getStyleClass().add("now-line");
                nowLine.setLayoutY(y);
                nowLine.setPrefHeight(2);
                nowLine.prefWidthProperty().bind(col.widthProperty());
                col.getChildren().add(nowLine);
                UiAnimations.pulse(nowLine, cfg);
            }
        }
        return col;
    }

    /** A cluster of overlapping events is split into parallel lanes. */
    private void place(Pane col, List<Event> cluster) {
        List<LocalDateTime> laneEnds = new ArrayList<>();
        int[] lane = new int[cluster.size()];
        for (int i = 0; i < cluster.size(); i++) {
            Event e = cluster.get(i);
            int l = 0;
            while (l < laneEnds.size() && laneEnds.get(l).isAfter(e.start)) l++;
            if (l == laneEnds.size()) laneEnds.add(e.end);
            else laneEnds.set(l, e.end);
            lane[i] = l;
        }
        int lanes = laneEnds.size();
        for (int i = 0; i < cluster.size(); i++) {
            Event e = cluster.get(i);
            boolean conflict = false;
            for (Event other : cluster) {
                if (other != e && ConflictDetector.overlaps(e, other)) {
                    conflict = true;
                    break;
                }
            }
            addBlock(col, e, lane[i], lanes, conflict);
        }
    }

    private void addBlock(Pane col, Event e, int lane, int lanes, boolean conflict) {
        double startMin = (e.start.getHour() - START_H) * 60 + e.start.getMinute();
        double endMin = e.end.toLocalDate().isAfter(e.start.toLocalDate())
                ? (END_H - START_H) * 60
                : (e.end.getHour() - START_H) * 60 + e.end.getMinute();
        startMin = Math.max(0, startMin);
        endMin = Math.min((END_H - START_H) * 60, endMin);
        if (endMin <= startMin) return;

        Region stripe = new Region();
        stripe.setMinWidth(4);
        stripe.setPrefWidth(4);
        stripe.getStyleClass().add(conflict ? "stripe-conflict" : "stripe");

        Label tag = new Label(e.type.label + (conflict ? "  ·  TRÙNG" : ""));
        tag.getStyleClass().add("block-tag");
        Label title = new Label((e.priority == Priority.HIGH ? "!  " : "") + e.title);
        title.setWrapText(true);
        title.getStyleClass().add("block-title");
        VBox text = new VBox(3, tag, title);
        text.setPadding(new Insets(6, 7, 5, 7));
        Ui.hgrow(text);

        HBox box = new HBox(stripe, text);
        box.getStyleClass().add(conflict ? "event-conflict" : "event-normal");
        box.getStyleClass().add("type-" + e.type.name().toLowerCase());
        box.setMinSize(0, 0);
        box.setLayoutY(startMin / 60.0 * HOUR_H + 2);
        box.setPrefHeight(Math.max(24, (endMin - startMin) / 60.0 * HOUR_H - 4));
        box.layoutXProperty().bind(col.widthProperty().multiply(lane).divide(lanes));
        box.prefWidthProperty().bind(col.widthProperty().divide(lanes).subtract(4));
        box.setOnMouseClicked(m -> onEdit.accept(e));
        box.setOnMouseEntered(m -> {
            if (cfg.getBool("reduceMotion", false)) return;
            ScaleTransition lift = new ScaleTransition(Duration.millis(110), box);
            lift.setToX(1.015);
            lift.setToY(1.025);
            lift.setInterpolator(Interpolator.EASE_OUT);
            lift.playFromStart();
        });
        box.setOnMouseExited(m -> {
            if (cfg.getBool("reduceMotion", false)) return;
            ScaleTransition settle = new ScaleTransition(Duration.millis(90), box);
            settle.setToX(1.0);
            settle.setToY(1.0);
            settle.setInterpolator(Interpolator.EASE_OUT);
            settle.playFromStart();
        });
        Tooltip.install(box, new Tooltip(e.title + "\n" + e.start.format(DateTimeFormatter.ofPattern("dd/MM HH:mm"))
                + " – " + e.end.format(DateTimeFormatter.ofPattern("HH:mm"))));
        col.getChildren().add(box);
        UiAnimations.enter(box, cfg, Math.min(blockSequence++ * 22.0, 150), 5);
    }
}
