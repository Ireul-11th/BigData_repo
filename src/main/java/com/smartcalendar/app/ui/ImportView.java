package com.smartcalendar.app.ui;

import com.smartcalendar.app.AppConfig;
import com.smartcalendar.app.service.EventService;
import com.smartcalendar.app.service.ImportService;
import com.smartcalendar.core.model.Event;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.cell.CheckBoxTableCell;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.function.Function;
import java.util.function.Predicate;

/** Màn hình nhập văn bản: dán/chọn file/chạy Hadoop -> duyệt kết quả -> thêm vào lịch. */
public class ImportView extends VBox {

    public static final class Candidate {
        final Event event;
        final BooleanProperty selected = new SimpleBooleanProperty(true);
        int conflicts;

        Candidate(Event event) {
            this.event = event;
        }
    }

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final EventService es;
    private final ImportService imp;
    private final Predicate<Event> saver;
    private final Function<Event, Optional<Event>> editor;

    private final ToggleGroup mode = new ToggleGroup();
    private final RadioButton rPaste = new RadioButton("Dán văn bản");
    private final RadioButton rFile = new RadioButton("Chọn file (.txt hoặc .tsv)");
    private final RadioButton rHadoop = new RadioButton("Chạy trên Hadoop (file .tsv)");
    private final TextArea input = new TextArea();
    private final Label fileLabel = new Label("Chưa chọn file");
    private final Button browse = new Button("Chọn file...");
    private final DatePicker published = new DatePicker(LocalDate.now());
    private final Button run = new Button("Bắt đầu trích xuất");
    private final Label status = new Label();
    private final TableView<Candidate> table = new TableView<>();
    private Path chosen;
    private Runnable onAdded = () -> { };

    private final AppConfig animCfg;

    public ImportView(AppConfig cfg, EventService es, ImportService imp,
                      Predicate<Event> saver, Function<Event, Optional<Event>> editor) {
        this.animCfg = cfg;
        this.es = es;
        this.imp = imp;
        this.saver = saver;
        this.editor = editor;

        getStyleClass().add("import-view");
        setSpacing(13);
        setPadding(new Insets(8));

        rPaste.setToggleGroup(mode);
        rFile.setToggleGroup(mode);
        rHadoop.setToggleGroup(mode);
        rPaste.setSelected(true);

        input.setPromptText("Dán thông báo, email... vào đây");
        input.setPrefRowCount(8);
        input.setWrapText(true);
        input.visibleProperty().bind(rPaste.selectedProperty());
        input.managedProperty().bind(input.visibleProperty());

        HBox fileBox = new HBox(8, browse, fileLabel);
        fileBox.visibleProperty().bind(rPaste.selectedProperty().not());
        fileBox.managedProperty().bind(fileBox.visibleProperty());
        browse.setOnAction(a -> {
            FileChooser fc = new FileChooser();
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Văn bản", "*.txt", "*.tsv"));
            File f = fc.showOpenDialog(getScene().getWindow());
            if (f != null) {
                chosen = f.toPath();
                fileLabel.setText(f.getName());
            }
        });

        run.getStyleClass().add("primary");
        run.setOnAction(a -> runExtraction());
        Label publishedLabel = new Label("Ngày đăng văn bản");
        publishedLabel.getStyleClass().add("form-label");
        HBox runRow = new HBox(10, publishedLabel, published, run);
        runRow.setAlignment(Pos.CENTER_LEFT);
        runRow.getStyleClass().add("form-action-row");

        buildTable();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        Button edit = new Button("Sửa");
        edit.setOnAction(a -> editSelected());
        Button add = new Button("Thêm các mục đã chọn vào lịch");
        add.getStyleClass().add("primary");
        add.setOnAction(a -> addSelected());

        Label pageTitle = new Label("Trích xuất sự kiện");
        pageTitle.getStyleClass().add("page-title");
        Label pageSubtitle = new Label("Đọc thông báo hoặc dữ liệu văn bản để tìm ngày giờ và tạo sự kiện lịch.");
        pageSubtitle.getStyleClass().add("page-subtitle");
        VBox pageHeading = new VBox(3, pageTitle, pageSubtitle);

        Label sourceHeading = new Label("01  ·  NGUỒN VĂN BẢN");
        sourceHeading.getStyleClass().add("eyebrow");
        HBox modes = new HBox(17, rPaste, rFile, rHadoop);
        modes.getStyleClass().add("source-switcher");
        VBox sourceCard = new VBox(11, sourceHeading, modes, input, fileBox, runRow);
        sourceCard.getStyleClass().add("surface-card");

        Label resultHeading = new Label("Kết quả trích xuất");
        resultHeading.getStyleClass().add("section");
        Label resultSub = new Label("Kiểm tra thời gian và xung đột trước khi thêm vào lịch.");
        resultSub.getStyleClass().add("page-subtitle");
        VBox resultTitle = new VBox(3, resultHeading, resultSub);
        HBox resultActions = new HBox(8, status, edit, add);
        resultActions.setAlignment(Pos.CENTER_RIGHT);
        resultActions.getStyleClass().add("result-actions");
        VBox resultCard = new VBox(10, resultTitle, table, resultActions);
        resultCard.getStyleClass().add("surface-card");
        VBox.setVgrow(resultCard, javafx.scene.layout.Priority.ALWAYS);
        getChildren().addAll(pageHeading, sourceCard, resultCard);
        Ui.vgrow(table);
    }

    public void setOnAdded(Runnable r) {
        this.onAdded = r;
    }

    private void buildTable() {
        table.setEditable(true);
        table.setPlaceholder(new Label("Chưa có kết quả"));

        TableColumn<Candidate, Boolean> pick = new TableColumn<>("");
        pick.setCellValueFactory(c -> c.getValue().selected);
        pick.setCellFactory(CheckBoxTableCell.forTableColumn(pick));
        pick.setEditable(true);
        pick.setPrefWidth(40);

        TableColumn<Candidate, String> title = new TableColumn<>("Nội dung");
        title.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().event.title));
        title.setPrefWidth(420);

        TableColumn<Candidate, String> time = new TableColumn<>("Thời gian");
        time.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().event.start.format(DT)));
        time.setPrefWidth(140);

        TableColumn<Candidate, String> kind = new TableColumn<>("Loại");
        kind.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().event.type.label));
        kind.setPrefWidth(90);

        TableColumn<Candidate, String> clash = new TableColumn<>("Trùng lịch");
        clash.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().conflicts == 0 ? "Không trùng" : "[TRÙNG] " + c.getValue().conflicts));
        clash.setPrefWidth(110);

        table.getColumns().addAll(pick, title, time, kind, clash);
    }

    private void runExtraction() {
        LocalDate pub = published.getValue() == null ? LocalDate.now() : published.getValue();
        boolean paste = mode.getSelectedToggle() == rPaste;
        boolean hadoop = mode.getSelectedToggle() == rHadoop;
        if (!paste && chosen == null) {
            status.setText("Hãy chọn file trước.");
            UiAnimations.shake(fileLabel, animCfg);
            UiAnimations.shake(browse, animCfg);
            return;
        }
        String text = input.getText();
        Callable<List<Event>> job = paste ? () -> imp.extractLocal(text, pub)
                : hadoop ? () -> imp.extractOnHadoop(chosen)
                : () -> imp.extractFile(chosen, pub);

        Task<List<Event>> task = new Task<List<Event>>() {
            @Override
            protected List<Event> call() throws Exception {
                return job.call();
            }
        };
        run.setDisable(true);
        status.setText("");
        table.getItems().clear();
        table.setPlaceholder(new Label("Đang trích xuất..."));

        task.setOnSucceeded(e -> {
            List<Candidate> list = new ArrayList<>();
            for (Event ev : task.getValue()) list.add(new Candidate(ev));
            table.setItems(FXCollections.observableArrayList(list));
            table.setPlaceholder(new Label("Không tìm thấy ngày giờ nào trong văn bản"));
            refreshConflicts();
            status.setText("Tìm được " + list.size() + " sự kiện.");
            run.setDisable(false);
        });
        task.setOnFailed(e -> {
            table.setPlaceholder(new Label("Chưa có kết quả"));
            status.setText("Lỗi: " + task.getException().getMessage());
            run.setDisable(false);
        });
        Thread t = new Thread(task, "extract-task");
        t.setDaemon(true);
        t.start();
    }

    private void refreshConflicts() {
        for (Candidate c : table.getItems()) c.conflicts = es.conflictsOf(c.event).size();
        table.refresh();
    }

    private void editSelected() {
        Candidate c = table.getSelectionModel().getSelectedItem();
        if (c == null) return;
        editor.apply(c.event);            // EventDialog cập nhật trực tiếp c.event nếu bấm Lưu
        refreshConflicts();
    }

    private void addSelected() {
        int added = 0;
        for (Candidate c : new ArrayList<>(table.getItems())) {
            if (!c.selected.get()) continue;
            if (saver.test(c.event)) {      // kiểm tra trùng lịch, có thể hiện hộp thoại cảnh báo
                table.getItems().remove(c);
                added++;
            }
        }
        status.setText("Đã thêm " + added + " sự kiện vào lịch.");
        refreshConflicts();
        onAdded.run();
    }
}
