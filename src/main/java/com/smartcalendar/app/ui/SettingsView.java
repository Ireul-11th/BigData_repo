package com.smartcalendar.app.ui;

import com.smartcalendar.app.AppConfig;
import com.smartcalendar.app.service.HadoopRunner;
import com.smartcalendar.core.model.EventType;
import com.smartcalendar.core.model.ReminderRule;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Trang Cài đặt. Nội dung cuộn ở giữa (rộng tối đa 880px, căn trái),
 * thanh Hủy/Lưu ghim cố định ở đáy trang.
 */
public class SettingsView extends BorderPane {
    private static final EventType[] TYPES = {EventType.THI, EventType.DEADLINE, EventType.HOP, EventType.HOC};
    private static final double CONTENT_MAX_WIDTH = 880;
    private static final double LABEL_COL_WIDTH = 190;
    private static final double SPINNER_WIDTH = 110;

    private final AppConfig cfg;
    private final Runnable onSaved;

    private final Map<EventType, TextField> reminders = new LinkedHashMap<>();
    private final CheckBox sound = new CheckBox("Phát âm thanh khi nhắc");
    private final ToggleGroup policy = new ToggleGroup();
    private final RadioButton pTrash = new RadioButton("Chuyển vào thùng rác");
    private final RadioButton pArchive = new RadioButton("Lưu trữ");
    private final RadioButton pDelete = new RadioButton("Xóa hẳn");
    private final Spinner<Integer> keepDays = new Spinner<>(0, 365, 1);
    private final Spinner<Integer> trashDays = new Spinner<>(0, 365, 7);
    private final ToggleGroup theme = new ToggleGroup();
    private final RadioButton tLight = new RadioButton("Sáng");
    private final RadioButton tDark = new RadioButton("Tối");
    private final CheckBox reduceMotion = new CheckBox("Giảm chuyển động");
    private final TextField hdfsUri = new TextField();
    private final TextField workdir = new TextField();
    private final TextField jar = new TextField();
    private final TextField prefix = new TextField();
    private final Button testBtn = new Button("Kiểm tra kết nối");
    private final Label testResult = new Label();

    public SettingsView(AppConfig cfg, Runnable onSaved) {
        this.cfg = cfg;
        this.onSaved = onSaved;

        getStyleClass().add("settings-view");
        pTrash.setToggleGroup(policy);
        pArchive.setToggleGroup(policy);
        pDelete.setToggleGroup(policy);
        tLight.setToggleGroup(theme);
        tDark.setToggleGroup(theme);
        for (Spinner<Integer> sp : java.util.List.of(keepDays, trashDays)) {
            sp.setEditable(true);
            sp.setPrefWidth(SPINNER_WIDTH);
            sp.setMaxWidth(SPINNER_WIDTH);
        }
        prefix.setPromptText("Để trống, hoặc wsl nếu Hadoop chạy trong WSL2");

        // ----- Tiêu đề trang -----
        Label pageTitle = new Label("Cài đặt");
        pageTitle.getStyleClass().add("page-title");
        Label pageSubtitle = new Label("Tùy chỉnh thông báo, dọn dẹp lịch và kết nối Hadoop.");
        pageSubtitle.getStyleClass().add("page-subtitle");
        VBox pageHeading = new VBox(3, pageTitle, pageSubtitle);

        // ----- Nhắc nhở -----
        GridPane reminderGrid = grid();
        int r = 0;
        for (EventType t : TYPES) {
            TextField tf = new TextField();
            tf.setMaxWidth(280);
            reminders.put(t, tf);
            addRow(reminderGrid, r++, t.label, tf);
        }
        VBox remindersCard = card(
                sectionTitle("Nhắc nhở mặc định",
                        "Số phút trước giờ bắt đầu, cách nhau bằng dấu phẩy (ví dụ: 1440, 180, 30)."),
                reminderGrid, sound);

        // ----- Dọn dẹp -----
        HBox policyRow = new HBox(pTrash, pArchive, pDelete);
        policyRow.getStyleClass().add("option-row");
        policyRow.setAlignment(Pos.CENTER_LEFT);
        GridPane cleanupGrid = grid();
        addRow(cleanupGrid, 0, "Giữ thêm sau khi qua (ngày)", keepDays);
        addRow(cleanupGrid, 1, "Giữ trong thùng rác (ngày)", trashDays);
        VBox cleanupCard = card(
                sectionTitle("Tự động dọn sự kiện đã qua", "Chọn cách giữ lại lịch cũ và dữ liệu trong thùng rác."),
                policyRow, cleanupGrid);

        // ----- Giao diện -----
        HBox themeRow = new HBox(tLight, tDark);
        themeRow.getStyleClass().add("option-row");
        themeRow.setAlignment(Pos.CENTER_LEFT);
        GridPane themeGrid = grid();
        addRow(themeGrid, 0, "Chủ đề", themeRow);
        VBox appearanceCard = card(
                sectionTitle("Giao diện", "Chọn chủ đề và mức chuyển động phù hợp."),
                themeGrid, reduceMotion);

        // ----- Hadoop -----
        GridPane hadoopGrid = grid();
        addRow(hadoopGrid, 0, "Địa chỉ HDFS", hdfsUri);
        addRow(hadoopGrid, 1, "Thư mục làm việc", workdir);
        addRow(hadoopGrid, 2, "File JAR", jar);
        addRow(hadoopGrid, 3, "Tiền tố lệnh", prefix);

        testResult.getStyleClass().add("test-result");
        testResult.setWrapText(true);
        HBox.setHgrow(testResult, Priority.ALWAYS);
        testBtn.getStyleClass().add("secondary-button");
        testBtn.setOnAction(a -> testConnection());
        HBox testRow = new HBox(12, testBtn, testResult);
        testRow.setAlignment(Pos.CENTER_LEFT);

        VBox hadoopCard = card(
                sectionTitle("Kết nối Hadoop", "Các thông số dùng khi gọi HDFS và chạy job."),
                hadoopGrid, testRow);

        // ----- Vùng cuộn -----
        VBox box = new VBox(14, pageHeading, remindersCard, cleanupCard, appearanceCard, hadoopCard);
        box.getStyleClass().add("settings-content");
        box.setMaxWidth(CONTENT_MAX_WIDTH);

        StackPane holder = new StackPane(box);
        StackPane.setAlignment(box, Pos.TOP_LEFT);
        holder.setPadding(new Insets(8, 12, 18, 8));

        ScrollPane scroll = new ScrollPane(holder);
        scroll.getStyleClass().add("settings-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);

        // ----- Thanh Hủy / Lưu ghim ở đáy -----
        Button cancel = new Button("Hủy thay đổi");
        cancel.getStyleClass().add("secondary-button");
        cancel.setOnAction(a -> reload());
        Button save = new Button("Lưu cài đặt");
        save.getStyleClass().add("primary");
        save.setOnAction(a -> save());
        HBox footer = new HBox(10, cancel, save);
        footer.getStyleClass().add("settings-footer");
        footer.setAlignment(Pos.CENTER_RIGHT);

        setCenter(scroll);
        setBottom(footer);
        reload();
    }

    // ===== Dựng giao diện =====

    private static VBox card(Node... children) {
        VBox c = new VBox(children);
        c.getStyleClass().addAll("surface-card", "settings-card");
        return c;
    }

    private static VBox sectionTitle(String title, String detail) {
        Label heading = new Label(title);
        heading.getStyleClass().add("section");
        Label subtitle = new Label(detail);
        subtitle.getStyleClass().add("page-subtitle");
        subtitle.setWrapText(true);
        VBox v = new VBox(3, heading, subtitle);
        v.getStyleClass().add("settings-card-head");
        return v;
    }

    /** Lưới 2 cột: nhãn cố định bên trái, ô nhập giãn bên phải. */
    private static GridPane grid() {
        GridPane g = new GridPane();
        g.setHgap(16);
        g.setVgap(12);
        ColumnConstraints labelCol = new ColumnConstraints();
        labelCol.setMinWidth(LABEL_COL_WIDTH);
        labelCol.setPrefWidth(LABEL_COL_WIDTH);
        labelCol.setMaxWidth(LABEL_COL_WIDTH);
        ColumnConstraints fieldCol = new ColumnConstraints();
        fieldCol.setHgrow(Priority.ALWAYS);
        g.getColumnConstraints().addAll(labelCol, fieldCol);
        return g;
    }

    private static void addRow(GridPane g, int row, String text, Node control) {
        Label l = new Label(text);
        l.getStyleClass().add("field-label");
        g.add(l, 0, row);
        g.add(control, 1, row);
        GridPane.setValignment(l, VPos.CENTER);
        GridPane.setValignment(control, VPos.CENTER);
        // Ô số / nhóm radio giữ kích thước gọn, không bị kéo giãn hết cột
        if (control instanceof Spinner || control instanceof HBox) {
            GridPane.setFillWidth(control, false);
        }
    }

    // ===== Kiểm tra kết nối =====

    private void testConnection() {
        testBtn.setDisable(true);
        setTestResult("Đang kiểm tra…", null);
        String pfx = prefix.getText().trim();   // dùng giá trị đang gõ, chưa cần bấm Lưu
        Thread t = new Thread(() -> {
            String err = new HadoopRunner(cfg).pingError(pfx);
            Platform.runLater(() -> {
                testBtn.setDisable(false);
                if (err == null) setTestResult("Kết nối HDFS thành công.", "ok");
                else setTestResult(err, "fail");
            });
        }, "hdfs-ping");
        t.setDaemon(true);
        t.start();
    }

    private void setTestResult(String text, String state) {
        testResult.setText(text);
        testResult.getStyleClass().removeAll("ok", "fail");
        if (state != null) testResult.getStyleClass().add(state);
    }

    // ===== Nạp / lưu =====

    /** Nạp lại giá trị đang lưu vào các ô nhập. */
    public void reload() {
        for (Map.Entry<EventType, TextField> en : reminders.entrySet()) {
            en.getValue().setText(ReminderRule.join(cfg.reminderDefaults(en.getKey())));
        }
        sound.setSelected(cfg.getBool("sound", true));
        String p = cfg.get("cleanup.policy", "TRASH");
        (p.equals("ARCHIVE") ? pArchive : p.equals("DELETE") ? pDelete : pTrash).setSelected(true);
        keepDays.getValueFactory().setValue(cfg.getInt("cleanup.keepDays", 1));
        trashDays.getValueFactory().setValue(cfg.getInt("trash.keepDays", 7));
        ("dark".equals(cfg.get("theme", "light")) ? tDark : tLight).setSelected(true);
        reduceMotion.setSelected(cfg.getBool("reduceMotion", false));
        hdfsUri.setText(cfg.get("hdfs.uri", ""));
        workdir.setText(cfg.get("hdfs.workdir", ""));
        jar.setText(cfg.get("hadoop.jar", ""));
        prefix.setText(cfg.get("hadoop.prefix", ""));
        setTestResult("", null);
    }

    private void save() {
        for (Map.Entry<EventType, TextField> en : reminders.entrySet()) {
            cfg.set("reminder.default." + en.getKey().name(),
                    ReminderRule.join(ReminderRule.parse(en.getValue().getText())));
        }
        cfg.set("sound", String.valueOf(sound.isSelected()));
        cfg.set("cleanup.policy", pArchive.isSelected() ? "ARCHIVE" : pDelete.isSelected() ? "DELETE" : "TRASH");
        cfg.set("cleanup.keepDays", String.valueOf(keepDays.getValue()));
        cfg.set("trash.keepDays", String.valueOf(trashDays.getValue()));
        cfg.set("theme", tDark.isSelected() ? "dark" : "light");
        cfg.set("reduceMotion", String.valueOf(reduceMotion.isSelected()));
        cfg.set("hdfs.uri", hdfsUri.getText().trim());
        cfg.set("hdfs.workdir", workdir.getText().trim());
        cfg.set("hadoop.jar", jar.getText().trim());
        cfg.set("hadoop.prefix", prefix.getText().trim());
        try {
            cfg.save();
            onSaved.run();
        } catch (IOException e) {
            Ui.message(cfg, Alert.AlertType.ERROR, "Không lưu được cài đặt: " + e.getMessage());
        }
    }
}
