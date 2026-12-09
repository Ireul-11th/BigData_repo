package com.smartcalendar.app.ui;

import com.smartcalendar.app.AppConfig;
import com.smartcalendar.app.repository.ReminderRepository.Due;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.awt.Toolkit;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class ReminderPopup {
    public interface Actions {
        void snooze(Due d, int minutes);

        void complete(Due d);
    }

    private static int open = 0;

    private ReminderPopup() {}

    public static void show(Due d, AppConfig cfg, Actions actions) {
        LocalDateTime now = LocalDateTime.now();
        Label head = new Label((d.late(now) ? "Nhắc bù - " : "") + "Sắp đến hạn (" + remaining(d.start, now) + ")");
        head.getStyleClass().add("sub");
        Label title = new Label(d.title);
        title.getStyleClass().add("section");
        title.setWrapText(true);
        Label time = new Label(d.start.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")) + " - "
                + d.end.format(DateTimeFormatter.ofPattern("HH:mm")));
        time.getStyleClass().add("sub");

        Stage stage = new Stage(StageStyle.UNDECORATED);
        stage.setAlwaysOnTop(true);

        Button seen = new Button("Đã xem");
        seen.setOnAction(a -> stage.close());
        Button s10 = new Button("Hoãn 10p");
        s10.setOnAction(a -> {
            actions.snooze(d, 10);
            stage.close();
        });
        Button s60 = new Button("Hoãn 1h");
        s60.setOnAction(a -> {
            actions.snooze(d, 60);
            stage.close();
        });
        Button finish = new Button("Xong");
        finish.getStyleClass().add("primary");
        finish.setOnAction(a -> {
            actions.complete(d);
            stage.close();
        });

        VBox box = new VBox(6, head, title, time, new HBox(6, seen, s10, s60, finish));
        box.getStyleClass().add("reminder-popup");
        Scene scene = new Scene(box, 360, 140);
        scene.getStylesheets().addAll(Ui.sheets(cfg));
        stage.setScene(scene);

        Rectangle2D b = Screen.getPrimary().getVisualBounds();
        stage.setX(b.getMaxX() - 380);
        stage.setY(b.getMaxY() - 160 - open * 150);
        open++;
        stage.setOnHidden(e -> open = Math.max(0, open - 1));

        boolean reduce = cfg.getBool("reduceMotion", false);
        box.setOpacity(0);
        box.setTranslateY(reduce ? 0 : 14);
        FadeTransition fade = new FadeTransition(javafx.util.Duration.millis(reduce ? 55 : 190), box);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.setInterpolator(Interpolator.SPLINE(0.16, 1, 0.3, 1));

        if (cfg.getBool("sound", true)) Toolkit.getDefaultToolkit().beep();
        stage.show();
        if (reduce) {
            fade.play();
        } else {
            TranslateTransition slide = new TranslateTransition(javafx.util.Duration.millis(210), box);
            slide.setFromY(14);
            slide.setToY(0);
            slide.setInterpolator(Interpolator.SPLINE(0.16, 1, 0.3, 1));
            new ParallelTransition(fade, slide).play();
        }
    }

    private static String remaining(LocalDateTime start, LocalDateTime now) {
        long m = Duration.between(now, start).toMinutes();
        if (m <= 0) return "đang diễn ra";
        if (m >= 1440) return "còn " + (m / 1440) + " ngày";
        if (m >= 60) return "còn " + (m / 60) + " giờ";
        return "còn " + m + " phút";
    }
}
