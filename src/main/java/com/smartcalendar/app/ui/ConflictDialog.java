package com.smartcalendar.app.ui;

import com.smartcalendar.app.AppConfig;
import com.smartcalendar.core.conflict.ConflictDetector;
import com.smartcalendar.core.model.Event;
import com.smartcalendar.core.model.Priority;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

public final class ConflictDialog {
    public enum Choice { KEEP_BOTH, CHANGE_TIME, DISCARD }

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("dd/MM  HH:mm");
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");

    private ConflictDialog() {}

    public static Choice ask(AppConfig cfg, Event added, List<Event> conflicts) {
        Dialog<Choice> dlg = new Dialog<>();
        dlg.setTitle("Cảnh báo trùng lịch");

        VBox box = new VBox(8);
        box.setPadding(new Insets(12));
        box.getChildren().add(new Label("Sự kiện bạn đang thêm có khoảng thời gian chồng chéo với sự kiện hiện có:"));

        box.getChildren().add(heading("SỰ KIỆN MỚI"));
        box.getChildren().add(new Label(added.title + "   " + added.start.format(DT) + " - " + added.end.format(HM)));
        box.getChildren().add(new Label("Loại: " + added.type.label));

        boolean high = false;
        for (Event c : conflicts) {
            box.getChildren().add(heading("SỰ KIỆN ĐANG CÓ"));
            box.getChildren().add(new Label(c.title + "   " + c.start.format(DT) + " - " + c.end.format(HM)));
            Label pr = new Label("Ưu tiên: " + c.priority.label + (c.priority == Priority.HIGH ? " (!)" : ""));
            if (c.priority == Priority.HIGH) {
                pr.getStyleClass().add("conflict-high");
                high = true;
            }
            box.getChildren().add(pr);

            LocalDateTime s = added.start.isAfter(c.start) ? added.start : c.start;
            LocalDateTime e = added.end.isBefore(c.end) ? added.end : c.end;
            box.getChildren().add(new Label("Khoảng trùng: " + s.format(HM) + " - " + e.format(HM)
                    + " (" + ConflictDetector.overlapMinutes(added, c) + " phút)"));
        }
        if (high) {
            Label warn = new Label("Có xung đột với sự kiện ưu tiên cao.");
            warn.getStyleClass().add("conflict-high");
            box.getChildren().add(0, warn);
        }

        ButtonType keep = new ButtonType("Giữ cả hai", ButtonBar.ButtonData.OK_DONE);
        ButtonType change = new ButtonType("Đổi giờ sự kiện mới", ButtonBar.ButtonData.OTHER);
        ButtonType discard = new ButtonType("Bỏ sự kiện mới", ButtonBar.ButtonData.CANCEL_CLOSE);
        dlg.getDialogPane().getButtonTypes().addAll(keep, change, discard);
        dlg.getDialogPane().setContent(box);
        dlg.getDialogPane().getStylesheets().addAll(Ui.sheets(cfg));
        dlg.getDialogPane().getStyleClass().add("conflict-dialog");
        dlg.setOnShown(ev -> UiAnimations.popIn(dlg.getDialogPane(), cfg));
        dlg.setResultConverter(bt -> bt == keep ? Choice.KEEP_BOTH : bt == change ? Choice.CHANGE_TIME : Choice.DISCARD);

        return dlg.showAndWait().orElse(Choice.DISCARD);
    }

    private static Label heading(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("sub");
        return l;
    }
}
