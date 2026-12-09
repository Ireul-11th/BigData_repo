package com.smartcalendar.app.ui;

import com.smartcalendar.app.AppConfig;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

public final class Ui {
    private Ui() {}

    /** Các file CSS thành phần, nạp theo thứ tự này (file sau ghi đè file trước nếu trùng). */
    private static final String[] COMPONENTS = {
            "base", "buttons", "toolbar", "sidebar", "status",
            "calendar", "dashboard", "forms", "pages", "settings"
    };

    /** Stylesheet: 1 file chủ đề (chỉ có màu) + các file thành phần dùng chung. */
    public static List<String> sheets(AppConfig cfg) {
        List<String> list = new ArrayList<>();
        boolean dark = "dark".equals(cfg.get("theme", "light"));
        list.add(css(dark ? "theme-dark" : "theme-light"));
        for (String name : COMPONENTS) list.add(css(name));
        return list;
    }

    private static String css(String name) {
        return Ui.class.getResource("/ui/" + name + ".css").toExternalForm();
    }

    // Priority của JavaFX trùng tên với Priority của core, nên viết đầy đủ ở đây
    public static void hgrow(Node n) {
        HBox.setHgrow(n, javafx.scene.layout.Priority.ALWAYS);
    }

    public static void vgrow(Node n) {
        VBox.setVgrow(n, javafx.scene.layout.Priority.ALWAYS);
    }

    public static Label section(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("section");
        return l;
    }

    public static void message(AppConfig cfg, Alert.AlertType type, String text) {
        Alert a = new Alert(type, text);
        a.getDialogPane().getStylesheets().addAll(sheets(cfg));
        a.showAndWait();
    }
}
