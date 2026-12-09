package com.smartcalendar.app.ui;

import com.smartcalendar.app.AppConfig;
import com.smartcalendar.app.service.EventService;
import com.smartcalendar.app.service.HadoopRunner;
import com.smartcalendar.app.service.IcsExporter;
import com.smartcalendar.app.service.ImportService;
import com.smartcalendar.core.model.Event;
import com.smartcalendar.core.model.Priority;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Separator;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.util.Duration;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.ArrayList;
import java.util.Optional;
import java.util.function.Supplier;

public class MainWindow {
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private final Stage stage;
    private final AppConfig cfg;
    private final EventService es;
    private final HadoopRunner hadoop;

    private final StackPane content = new StackPane();
    private final VBox upcomingBox = new VBox(6);
    private final HBox statusBar = new HBox(16);
    private final Label hadoopLabel = new Label("Hadoop: đang kiểm tra...");
    private final Label countLabel = new Label();
    private final Label nextLabel = new Label();
    private final Button retryBtn = new Button("Thử lại");
    private Button weekBtn;
    private Button listBtn;
    private Button settingsBtn;
    private Button importBtn;
    private Button calendarBtn;
    private Button statsBtn;
    private Button trashBtn;
    private Button listNavBtn;
    private final Region tabIndicator = new Region();
    private final HBox tabsRow = new HBox(2);
    private final HBox statusChip = new HBox(8);
    private final Region statusDot = new Region();
    private final javafx.scene.layout.Pane rippleLayer = new javafx.scene.layout.Pane();
    private final List<Button> toolbarButtons = new ArrayList<>();
    private final List<Button> sidebarButtons = new ArrayList<>();

    private final WeekView week;
    private final ImportView importView;
    private final DashboardView dashboard;
    private final SettingsView settings;
    private final Scene scene;
    private Supplier<Node> current;

    public MainWindow(Stage stage, AppConfig cfg, EventService es, ImportService imp, HadoopRunner hadoop) {
        this.stage = stage;
        this.cfg = cfg;
        this.es = es;
        this.hadoop = hadoop;

        week = new WeekView(cfg, es, this::openEditor);
        importView = new ImportView(cfg, es, imp, this::saveWithCheck,
                ev -> new EventDialog(cfg, es, ev).showAndWait());
        importView.setOnAdded(this::refresh);
        dashboard = new DashboardView(cfg, hadoop);
        settings = new SettingsView(cfg, () -> {
            applyTheme();
            checkHadoop();
            refresh();
        });

        BorderPane root = new BorderPane();
        root.getStyleClass().add("app-root");
        content.getStyleClass().add("page-host");
        root.setTop(buildToolbar());
        root.setLeft(buildSidebar());
        root.setCenter(content);
        root.setBottom(buildStatusBar());
        BorderPane.setMargin(content, new Insets(12));

        rippleLayer.setMouseTransparent(true);
        StackPane shell = new StackPane(root, rippleLayer);
        scene = new Scene(shell, 1100, 720);
        UiAnimations.install(scene, cfg, rippleLayer);
        applyTheme();
        stage.setScene(scene);
        stage.setTitle("Smart Calendar");
        // Có thể thu nhỏ khi chạy trong VirtualBox/WSL desktop độ phân giải thấp.
        stage.setMinWidth(900);
        stage.setMinHeight(620);
        go(() -> week);
    }

    public void show() {
        stage.show();
        refresh();
        // Chạy sau stage.show(): animation trong constructor trước đây kết thúc
        // trước khi người dùng nhìn thấy cửa sổ.
        if (!content.getChildren().isEmpty()) {
            UiAnimations.enter(content.getChildren().get(0), cfg);
        }
        checkHadoop();
    }

    // ---------- bố cục ----------

    private Node buildToolbar() {
        Label mark = new Label("SC");
        mark.getStyleClass().add("brand-mark");
        Label title = new Label("Smart Calendar");
        title.getStyleClass().add("title");
        Label subtitle = new Label("LỊCH THÔNG MINH · BIG DATA");
        subtitle.getStyleClass().add("brand-subtitle");
        VBox brandText = new VBox(2, title, subtitle);
        brandText.getStyleClass().add("brand-text");
        HBox brand = new HBox(11, mark, brandText);
        brand.getStyleClass().add("brand-lockup");
        brand.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        Region spacer = new Region();
        Ui.hgrow(spacer);

        weekBtn = toolbarButton("Tuần");
        weekBtn.setOnAction(a -> {
            activateToolbar(weekBtn);
            activateSidebar(calendarBtn);
            go(() -> week);
        });
        listBtn = toolbarButton("Danh sách");
        listBtn.setOnAction(a -> {
            activateToolbar(listBtn);
            activateSidebar(listNavBtn);
            go(this::listView);
        });
        settingsBtn = toolbarButton("Cài đặt");
        settingsBtn.setOnAction(a -> {
            activateToolbar(settingsBtn);
            activateSidebar(null);
            settings.reload();
            go(() -> settings);
        });

        // Nhóm tab dạng "segmented control": ô trắng trượt giữa các tab khi đổi màn hình.
        tabsRow.getChildren().setAll(weekBtn, listBtn, settingsBtn);
        tabIndicator.getStyleClass().add("tab-indicator");
        tabIndicator.setMouseTransparent(true);
        tabIndicator.setMaxWidth(Region.USE_PREF_SIZE);
        tabIndicator.setMaxHeight(Region.USE_PREF_SIZE);
        StackPane.setAlignment(tabIndicator, javafx.geometry.Pos.TOP_LEFT);
        StackPane tabs = new StackPane(tabIndicator, tabsRow);
        tabs.getStyleClass().add("segmented");   // nền + viền nằm ở lớp ngoài, ô trắng trượt nằm trên nền
        tabs.setAlignment(javafx.geometry.Pos.TOP_LEFT);
        tabs.setMaxHeight(Region.USE_PREF_SIZE);
        tabsRow.widthProperty().addListener((o, a, b) -> moveIndicator(false));

        Button exportBtn = new Button("Xuất .ics");
        exportBtn.setGraphic(Icons.of("download"));
        exportBtn.setGraphicTextGap(7);
        exportBtn.getStyleClass().addAll("secondary-button", "export-button");
        exportBtn.setOnAction(a -> exportIcs());

        // Chip trạng thái Hadoop nằm trên thanh công cụ (đúng theo thiết kế).
        statusDot.getStyleClass().add("status-dot");
        statusChip.getChildren().setAll(statusDot, hadoopLabel, retryBtn);
        statusChip.getStyleClass().addAll("status-chip", "is-checking");
        statusChip.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        HBox left = new HBox(22, brand, tabs);
        left.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        HBox actions = new HBox(10, exportBtn, statusChip);
        actions.getStyleClass().add("toolbar-actions");
        actions.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);

        HBox bar = new HBox(16, left, spacer, actions);
        bar.getStyleClass().add("toolbar");
        bar.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        activateToolbar(weekBtn);
        return bar;
    }

    private Button toolbarButton(String text) {
        Button button = new Button(text);
        button.getStyleClass().add("toolbar-button");
        toolbarButtons.add(button);
        return button;
    }

    /** Trượt ô trắng tới tab đang chọn; animate=false khi chỉ đổi kích thước cửa sổ. */
    private void moveIndicator(boolean animate) {
        Button active = null;
        for (Button b : toolbarButtons) {
            if (b.getStyleClass().contains("selected")) active = b;
        }
        if (active == null || tabsRow.getWidth() <= 0) {
            tabIndicator.setOpacity(0);
            return;
        }
        javafx.geometry.Bounds bb = active.getBoundsInParent();
        boolean first = tabIndicator.getOpacity() == 0 || tabIndicator.getPrefWidth() <= 0;
        tabIndicator.setPrefHeight(bb.getHeight());
        if (!animate || first || cfg.getBool("reduceMotion", false)) {
            tabIndicator.setPrefWidth(bb.getWidth());
            tabIndicator.setTranslateX(bb.getMinX());
            tabIndicator.setTranslateY(bb.getMinY());
            tabIndicator.setOpacity(1);
            return;
        }
        Timeline t = new Timeline(new KeyFrame(Duration.millis(240),
                new KeyValue(tabIndicator.translateXProperty(), bb.getMinX(), Interpolator.SPLINE(0.2, 0, 0, 1)),
                new KeyValue(tabIndicator.prefWidthProperty(), bb.getWidth(), Interpolator.SPLINE(0.2, 0, 0, 1)),
                new KeyValue(tabIndicator.opacityProperty(), 1)));
        t.play();
    }

    private Node buildSidebar() {
        Label quickLabel = new Label("THAO TÁC NHANH");
        quickLabel.getStyleClass().add("eyebrow");

        Button add = new Button("Tạo sự kiện");
        add.setGraphic(Icons.of("plus"));
        add.setGraphicTextGap(8);
        add.getStyleClass().addAll("primary", "create-event-button");
        add.setMaxWidth(Double.MAX_VALUE);
        add.setOnAction(a -> openEditor(null));

        importBtn = new Button("Nhập văn bản");
        importBtn.setGraphic(Icons.of("paste"));
        importBtn.setGraphicTextGap(8);
        importBtn.getStyleClass().add("quick-secondary");
        importBtn.setMaxWidth(Double.MAX_VALUE);
        importBtn.setOnAction(a -> {
            activateToolbar(null);
            activateSidebar(importBtn);
            go(() -> importView);
        });
        sidebarButtons.add(importBtn);

        Label navLabel = new Label("KHÔNG GIAN LÀM VIỆC");
        navLabel.getStyleClass().add("eyebrow");
        calendarBtn = nav("Lịch tuần", "week", () -> {
            activateToolbar(weekBtn);
            go(() -> week);
        });
        listNavBtn = nav("Danh sách sự kiện", "list", () -> {
            activateToolbar(listBtn);
            go(this::listView);
        });
        statsBtn = nav("Thống kê Big Data", "chart", () -> {
            activateToolbar(null);
            go(() -> dashboard);
        });
        trashBtn = nav("Thùng rác", "trash", () -> {
            activateToolbar(null);
            go(this::trashView);
        });

        Label upcoming = new Label("SẮP TỚI 24 GIỜ");
        upcoming.getStyleClass().add("eyebrow");
        VBox upcomingWrap = new VBox(7, upcoming, upcomingBox);
        upcomingWrap.getStyleClass().add("upcoming-section");

        VBox box = new VBox(10, quickLabel, add, importBtn, new Separator(), navLabel,
                calendarBtn, listNavBtn, statsBtn, trashBtn, new Separator(), upcomingWrap);
        box.getStyleClass().add("sidebar");
        box.setPrefWidth(236);
        box.setMinWidth(210);
        box.setMaxWidth(250);
        activateSidebar(calendarBtn);
        return box;
    }

    private Button nav(String text, String icon, Runnable action) {
        Button b = new Button(text);
        b.setGraphic(Icons.of(icon));
        b.setGraphicTextGap(10);
        b.getStyleClass().add("nav-button");
        b.setMaxWidth(Double.MAX_VALUE);
        sidebarButtons.add(b);
        b.setOnAction(a -> {
            activateSidebar(b);
            action.run();
        });
        return b;
    }

    private void activateToolbar(Button active) {
        for (Button button : toolbarButtons) {
            button.getStyleClass().remove("selected");
        }
        if (active != null && !active.getStyleClass().contains("selected")) {
            active.getStyleClass().add("selected");
        }
        javafx.application.Platform.runLater(() -> moveIndicator(true));
    }

    private void activateSidebar(Button active) {
        for (Button button : sidebarButtons) {
            button.getStyleClass().remove("selected");
        }
        if (active != null && !active.getStyleClass().contains("selected")) {
            active.getStyleClass().add("selected");
        }
    }

    private Node buildStatusBar() {
        retryBtn.setOnAction(a -> checkHadoop());
        retryBtn.getStyleClass().add("chip-button");
        retryBtn.setVisible(false);
        retryBtn.setManaged(false);
        hadoopLabel.getStyleClass().addAll("status-pill", "hadoop-status");
        hadoopLabel.setMaxWidth(260);
        countLabel.getStyleClass().add("status-pill");
        countLabel.setMaxWidth(150);
        nextLabel.getStyleClass().addAll("status-pill", "next-reminder-status");
        nextLabel.setMaxWidth(420);
        statusBar.getChildren().addAll(countLabel, nextLabel);
        statusBar.getStyleClass().add("status-bar");
        statusBar.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        return statusBar;
    }

    // ---------- điều hướng ----------

    private void go(Supplier<Node> view) {
        current = view;
        Node next = view.get();
        content.getChildren().setAll(next);
        UiAnimations.enter(next, cfg);
    }

    public void refresh() {
        week.refresh();
        content.getChildren().setAll(current.get());   // dựng lại view hiện tại (danh sách, thùng rác...)

        upcomingBox.getChildren().clear();
        for (Event e : es.upcoming24h()) {
            Label when = new Label((e.priority == Priority.HIGH ? "!  " : "") + e.start.format(DT));
            when.getStyleClass().add("upcoming-time");
            Label title = new Label(e.title);
            title.getStyleClass().add("upcoming-title");
            title.setWrapText(true);
            title.setMaxWidth(190);
            VBox item = new VBox(4, when, title);
            item.getStyleClass().add("upcoming-item");
            if (e.priority == Priority.HIGH) item.getStyleClass().add("upcoming-high");
            upcomingBox.getChildren().add(item);
        }
        countLabel.setText(es.upcomingCount() + " sự kiện sắp tới");
        nextLabel.setText(es.nextReminderText());
    }

    private void applyTheme() {
        scene.getStylesheets().setAll(Ui.sheets(cfg));
    }

    private void checkHadoop() {
        hadoopLabel.setText("Hadoop: đang kiểm tra...");
        statusChip.getStyleClass().removeAll("is-connected", "is-error");
        if (!statusChip.getStyleClass().contains("is-checking")) statusChip.getStyleClass().add("is-checking");
        Thread t = new Thread(() -> {
            boolean ok = hadoop.ping();
            Platform.runLater(() -> {
                hadoopLabel.setText(ok ? "Hadoop: đã kết nối (" + cfg.get("hdfs.uri", "") + ")"
                        : "Không thể kết nối HDFS. Kiểm tra cấu hình tại Cài đặt");
                retryBtn.setVisible(!ok);
                retryBtn.setManaged(!ok);
                statusBar.getStyleClass().removeAll("status-error", "status-connected");
                hadoopLabel.getStyleClass().removeAll("is-connected", "is-error");
                statusChip.getStyleClass().removeAll("is-checking", "is-connected", "is-error");
                statusChip.getStyleClass().add(ok ? "is-connected" : "is-error");
                if (ok) {
                    statusBar.getStyleClass().add("status-connected");
                    hadoopLabel.getStyleClass().add("is-connected");
                } else {
                    statusBar.getStyleClass().add("status-error");
                    hadoopLabel.getStyleClass().add("is-error");
                }
            });
        }, "hdfs-ping");
        t.setDaemon(true);
        t.start();
    }

    // ---------- thêm / sửa / xóa ----------

    public void openEditor(Event existing) {
        EventDialog dlg = new EventDialog(cfg, es, existing);
        Optional<Event> result = dlg.showAndWait();
        if (!result.isPresent()) return;
        if (dlg.deleteRequested()) {
            es.delete(result.get().id);
            refresh();
        } else {
            saveWithCheck(result.get());
        }
    }

    /** Kiểm tra trùng lịch trước khi lưu. @return true nếu đã lưu. */
    public boolean saveWithCheck(Event e) {
        List<Event> conflicts = es.conflictsOf(e);
        if (!conflicts.isEmpty()) {
            ConflictDialog.Choice choice = ConflictDialog.ask(cfg, e, conflicts);
            if (choice == ConflictDialog.Choice.DISCARD) return false;
            if (choice == ConflictDialog.Choice.CHANGE_TIME) {
                Optional<Event> again = new EventDialog(cfg, es, e).showAndWait();
                return again.isPresent() && saveWithCheck(again.get());
            }
        }
        es.save(e);
        refresh();
        return true;
    }

    // ---------- các view đơn giản ----------

    private Node listView() {
        ListView<Event> lv = new ListView<>(FXCollections.observableArrayList(es.allActive()));
        lv.setPlaceholder(new Label("Chưa có sự kiện nào. Hãy tạo sự kiện mới hoặc nhập văn bản để bắt đầu."));
        lv.setCellFactory(v -> eventCell());
        lv.setOnMouseClicked(m -> {
            Event sel = lv.getSelectionModel().getSelectedItem();
            if (m.getClickCount() == 2 && sel != null) openEditor(sel);
        });
        Label title = new Label("Danh sách sự kiện");
        title.getStyleClass().add("page-title");
        Label subtitle = new Label("Xem nhanh toàn bộ sự kiện đang hoạt động. Nhấp đúp vào một dòng để chỉnh sửa.");
        subtitle.getStyleClass().add("page-subtitle");
        VBox heading = new VBox(3, title, subtitle);
        VBox card = new VBox(lv);
        card.getStyleClass().add("surface-card");
        VBox.setVgrow(lv, javafx.scene.layout.Priority.ALWAYS);
        VBox page = new VBox(14, heading, card);
        page.getStyleClass().add("simple-page");
        VBox.setVgrow(card, javafx.scene.layout.Priority.ALWAYS);
        return page;
    }

    private Node trashView() {
        ListView<Event> lv = new ListView<>(FXCollections.observableArrayList(es.trash()));
        lv.setPlaceholder(new Label("Thùng rác đang trống"));
        lv.setCellFactory(v -> eventCell());

        Button restore = new Button("Khôi phục sự kiện");
        restore.setOnAction(a -> {
            Event sel = lv.getSelectionModel().getSelectedItem();
            if (sel != null) {
                es.restore(sel.id);
                refresh();
            }
        });
        Button purge = new Button("Xóa vĩnh viễn");
        purge.getStyleClass().add("danger-button");
        purge.setOnAction(a -> {
            Event sel = lv.getSelectionModel().getSelectedItem();
            if (sel != null) {
                es.deleteForever(sel.id);
                refresh();
            }
        });
        Label title = new Label("Thùng rác");
        title.getStyleClass().add("page-title");
        Label subtitle = new Label("Khôi phục sự kiện đã xóa hoặc xóa vĩnh viễn khỏi dữ liệu cục bộ.");
        subtitle.getStyleClass().add("page-subtitle");
        VBox heading = new VBox(3, title, subtitle);
        HBox actions = new HBox(8, restore, purge);
        actions.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
        VBox card = new VBox(12, lv, actions);
        card.getStyleClass().add("surface-card");
        VBox.setVgrow(lv, javafx.scene.layout.Priority.ALWAYS);
        VBox page = new VBox(14, heading, card);
        page.getStyleClass().add("simple-page");
        VBox.setVgrow(card, javafx.scene.layout.Priority.ALWAYS);
        return page;
    }

    private ListCell<Event> eventCell() {
        return new ListCell<Event>() {
            @Override
            protected void updateItem(Event e, boolean empty) {
                super.updateItem(e, empty);
                setText(empty || e == null ? null
                        : String.format("%s - %s   [%s]   %s%s", e.start.format(DT),
                        e.end.format(DateTimeFormatter.ofPattern("HH:mm")), e.type.label,
                        e.priority == Priority.HIGH ? "! " : "", e.title));
            }
        };
    }

    private void exportIcs() {
        FileChooser fc = new FileChooser();
        fc.setInitialDirectory(AppConfig.dir().resolve("exports").toFile());
        fc.setInitialFileName("smart-calendar.ics");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("iCalendar", "*.ics"));
        File f = fc.showSaveDialog(stage);
        if (f == null) return;
        try {
            List<Event> list = es.allActiveWithReminders();
            IcsExporter.export(list, f.toPath());
            Ui.message(cfg, Alert.AlertType.INFORMATION, "Đã xuất " + list.size() + " sự kiện.");
        } catch (IOException ex) {
            Ui.message(cfg, Alert.AlertType.ERROR, "Không xuất được: " + ex.getMessage());
        }
    }
}
