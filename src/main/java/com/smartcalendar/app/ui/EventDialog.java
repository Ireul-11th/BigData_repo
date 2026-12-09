package com.smartcalendar.app.ui;

import com.smartcalendar.app.AppConfig;
import com.smartcalendar.app.service.EventService;
import com.smartcalendar.core.model.Event;
import com.smartcalendar.core.model.EventType;
import com.smartcalendar.core.model.Priority;
import com.smartcalendar.core.model.ReminderRule;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Hộp thoại thêm/sửa sự kiện kèm cấu hình nhắc nhở. Khi sửa, đối tượng Event truyền vào được cập nhật tại chỗ nếu bấm Lưu. */
public class EventDialog {
    private static final DateTimeFormatter PARSE = DateTimeFormatter.ofPattern("H:mm");
    private static final DateTimeFormatter SHOW = DateTimeFormatter.ofPattern("HH:mm");
    private static final String[] UNITS = {"phút", "giờ", "ngày"};
    private static final int[] MULT = {1, 60, 1440};

    private final Event existing;
    private final Dialog<Event> dialog = new Dialog<>();

    private final TextField title = new TextField();
    private final ComboBox<EventType> type = new ComboBox<>(FXCollections.observableArrayList(EventType.values()));
    private final ToggleGroup prio = new ToggleGroup();
    private final RadioButton pHigh = new RadioButton("Cao");
    private final RadioButton pMed = new RadioButton("Trung bình");
    private final RadioButton pLow = new RadioButton("Thấp");
    private final DatePicker startDate = new DatePicker();
    private final DatePicker endDate = new DatePicker();
    private final TextField startTime = new TextField();
    private final TextField endTime = new TextField();
    private final TextArea desc = new TextArea();
    private final CheckBox done = new CheckBox("Đã hoàn thành");
    private final CheckBox pinned = new CheckBox("Ghim (không tự dọn)");
    private final VBox remBox = new VBox(4);
    private final Map<Integer, CheckBox> checks = new TreeMap<>(Comparator.reverseOrder());
    private final Label error = new Label();
    private boolean deleteRequested;

    private final AppConfig animCfg;

    public EventDialog(AppConfig cfg, EventService es, Event existing) {
        this.animCfg = cfg;
        this.existing = existing;
        boolean isNew = existing == null || existing.id == 0;

        pHigh.setToggleGroup(prio);
        pMed.setToggleGroup(prio);
        pLow.setToggleGroup(prio);
        error.getStyleClass().add("error-text");
        desc.setPrefRowCount(3);
        desc.setWrapText(true);
        startTime.setPrefWidth(70);
        endTime.setPrefWidth(70);

        LocalDateTime s;
        LocalDateTime e;
        List<Integer> offsets;
        if (existing == null) {
            s = LocalDateTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0);
            e = s.plusMinutes(cfg.durationDefault(EventType.KHAC));
            type.setValue(EventType.KHAC);
            selectPriority(EventType.KHAC.defaultPriority);
            offsets = cfg.reminderDefaults(EventType.KHAC);
        } else {
            s = existing.start;
            e = existing.end;
            title.setText(existing.title);
            type.setValue(existing.type);
            selectPriority(existing.priority);
            desc.setText(existing.description);
            done.setSelected(existing.done);
            pinned.setSelected(existing.pinned);
            offsets = !existing.reminderOffsets.isEmpty() ? existing.reminderOffsets
                    : (existing.id != 0 ? es.offsetsOf(existing.id) : new ArrayList<>());
        }
        startDate.setValue(s.toLocalDate());
        startTime.setText(s.toLocalTime().format(SHOW));
        endDate.setValue(e.toLocalDate());
        endTime.setText(e.toLocalTime().format(SHOW));
        setOffsets(offsets);

        // Đổi loại khi đang tạo mới thì áp mốc nhắc và ưu tiên mặc định của loại đó
        type.valueProperty().addListener((o, a, b) -> {
            if (isNew && b != null && existing == null) {
                setOffsets(cfg.reminderDefaults(b));
                selectPriority(b.defaultPriority);
            }
        });

        // ---------- bố cục ----------
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.setPadding(new Insets(12));
        int r = 0;
        grid.addRow(r++, new Label("Tiêu đề:"), title);
        grid.addRow(r++, new Label("Loại:"), type);
        grid.addRow(r++, new Label("Ưu tiên:"), new HBox(10, pHigh, pMed, pLow));
        grid.addRow(r++, new Label("Bắt đầu:"), new HBox(8, startDate, startTime));
        grid.addRow(r++, new Label("Kết thúc:"), new HBox(8, endDate, endTime));
        grid.addRow(r++, new Label("Mô tả:"), desc);
        grid.addRow(r++, new Label(""), new HBox(16, done, pinned));
        grid.add(Ui.section("NHẮC NHỞ"), 0, r++, 2, 1);
        grid.add(remBox, 0, r++, 2, 1);
        grid.add(addReminderRow(), 0, r++, 2, 1);
        grid.add(error, 0, r, 2, 1);
        Ui.hgrow(title);
        GridPane.setHgrow(title, javafx.scene.layout.Priority.ALWAYS);

        // ---------- nút ----------
        ButtonType save = new ButtonType("Lưu sự kiện", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType("Hủy", ButtonBar.ButtonData.CANCEL_CLOSE);
        ButtonType delete = new ButtonType("Xóa", ButtonBar.ButtonData.LEFT);
        dialog.setTitle(isNew ? "Thêm sự kiện" : "Sửa sự kiện");
        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getStylesheets().addAll(Ui.sheets(cfg));
        dialog.getDialogPane().getButtonTypes().addAll(save, cancel);
        if (!isNew) dialog.getDialogPane().getButtonTypes().add(delete);
        dialog.getDialogPane().lookupButton(save).getStyleClass().add("primary");

        // Không đóng hộp thoại nếu dữ liệu sai
        dialog.getDialogPane().lookupButton(save).addEventFilter(ActionEvent.ACTION, ev -> {
            if (!validate()) ev.consume();
        });
        dialog.setResultConverter(bt -> {
            if (bt == save) return build();
            if (bt == delete) {
                deleteRequested = true;
                return existing;
            }
            return null;
        });
        dialog.setOnShown(ev -> UiAnimations.popIn(dialog.getDialogPane(), cfg));
        title.requestFocus();
    }

    public Optional<Event> showAndWait() {
        return dialog.showAndWait();
    }

    public boolean deleteRequested() {
        return deleteRequested;
    }

    // ---------- nhắc nhở ----------

    private HBox addReminderRow() {
        TextField num = new TextField();
        num.setPromptText("2");
        num.setPrefWidth(50);
        ComboBox<String> unit = new ComboBox<>(FXCollections.observableArrayList(UNITS));
        unit.getSelectionModel().select(1);
        Button add = new Button("+ Thêm mốc nhắc");
        add.setOnAction(a -> {
            try {
                int n = Integer.parseInt(num.getText().trim());
                if (n <= 0) throw new NumberFormatException();
                addOffset(n * MULT[unit.getSelectionModel().getSelectedIndex()]);
                num.clear();
                error.setText("");
            } catch (NumberFormatException ex) {
                error.setText("Mốc nhắc phải là số nguyên dương.");
            }
        });
        return new HBox(8, num, unit, add);
    }

    private void setOffsets(Collection<Integer> offsets) {
        checks.clear();
        for (int off : offsets) addOffset(off);
    }

    private void addOffset(int minutes) {
        if (!checks.containsKey(minutes)) {
            CheckBox cb = new CheckBox(ReminderRule.label(minutes));
            cb.setSelected(true);
            checks.put(minutes, cb);
        }
        remBox.getChildren().setAll(checks.values());
    }

    private void selectPriority(Priority p) {
        (p == Priority.HIGH ? pHigh : p == Priority.LOW ? pLow : pMed).setSelected(true);
    }

    // ---------- kiểm tra và dựng Event ----------

    private LocalDateTime parse(DatePicker d, TextField t) {
        return LocalDateTime.of(d.getValue(), LocalTime.parse(t.getText().trim(), PARSE));
    }

    private boolean validate() {
        if (title.getText().trim().isEmpty()) {
            error.setText("Cần nhập tiêu đề.");
            UiAnimations.shake(title, animCfg);
            return false;
        }
        if (startDate.getValue() == null || endDate.getValue() == null) {
            error.setText("Cần chọn ngày bắt đầu và kết thúc.");
            UiAnimations.shake(error, animCfg);
            return false;
        }
        try {
            LocalDateTime s = parse(startDate, startTime);
            LocalDateTime e = parse(endDate, endTime);
            if (!e.isAfter(s)) {
                error.setText("Giờ kết thúc phải sau giờ bắt đầu.");
                UiAnimations.shake(endTime, animCfg);
                return false;
            }
        } catch (DateTimeParseException ex) {
            error.setText("Giờ phải có dạng HH:mm, ví dụ 08:30.");
            UiAnimations.shake(startTime, animCfg);
            UiAnimations.shake(endTime, animCfg);
            return false;
        }
        error.setText("");
        return true;
    }

    private Event build() {
        Event ev = existing != null ? existing : new Event();
        ev.title = title.getText().trim();
        ev.type = type.getValue();
        ev.priority = pHigh.isSelected() ? Priority.HIGH : pLow.isSelected() ? Priority.LOW : Priority.MEDIUM;
        ev.start = parse(startDate, startTime);
        ev.end = parse(endDate, endTime);
        ev.description = desc.getText();
        ev.done = done.isSelected();
        ev.pinned = pinned.isSelected();
        List<Integer> offs = new ArrayList<>();
        for (Map.Entry<Integer, CheckBox> en : checks.entrySet()) {
            if (en.getValue().isSelected()) offs.add(en.getKey());
        }
        ev.reminderOffsets = offs;
        return ev;
    }
}
