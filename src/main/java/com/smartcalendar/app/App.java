package com.smartcalendar.app;

import com.smartcalendar.app.repository.Database;
import com.smartcalendar.app.repository.EventRepository;
import com.smartcalendar.app.repository.ReminderRepository;
import com.smartcalendar.app.service.CleanupService;
import com.smartcalendar.app.service.EventService;
import com.smartcalendar.app.service.HadoopRunner;
import com.smartcalendar.app.service.ImportService;
import com.smartcalendar.app.service.ReminderService;
import com.smartcalendar.app.ui.MainWindow;
import com.smartcalendar.app.ui.ReminderPopup;
import com.smartcalendar.app.ui.TrayIconManager;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.stage.Stage;

import java.time.LocalDateTime;

public class App extends Application {
    private ReminderService reminderService;
    private TrayIconManager tray;

    @Override
    public void start(Stage stage) {
        AppConfig cfg = new AppConfig();
        Database db = new Database(AppConfig.dir().resolve("calendar.db"));
        EventRepository events = new EventRepository(db);
        ReminderRepository reminders = new ReminderRepository(db);
        EventService eventService = new EventService(events, reminders, cfg);
        HadoopRunner hadoop = new HadoopRunner(cfg);
        ImportService importService = new ImportService(cfg, hadoop);

        MainWindow main = new MainWindow(stage, cfg, eventService, importService, hadoop);
        main.show();

        tray = new TrayIconManager(stage);
        boolean hasTray = tray.install();
        Platform.setImplicitExit(!hasTray);
        stage.setOnCloseRequest(ev -> {
            if (hasTray) {
                ev.consume();
                stage.hide();          // vẫn chạy nền để nhắc nhở; thoát từ menu khay hệ thống
            } else {
                Platform.exit();
            }
        });

        new CleanupService(events, reminders, cfg).start(() -> Platform.runLater(main::refresh));

        reminderService = new ReminderService(reminders, due -> Platform.runLater(() ->
                ReminderPopup.show(due, cfg, new ReminderPopup.Actions() {
                    @Override
                    public void snooze(ReminderRepository.Due d, int minutes) {
                        reminders.snooze(d.id, LocalDateTime.now().plusMinutes(minutes));
                    }

                    @Override
                    public void complete(ReminderRepository.Due d) {
                        eventService.complete(d.eventId);
                        main.refresh();
                    }
                })));
        reminderService.start();
    }

    @Override
    public void stop() {
        if (reminderService != null) reminderService.stop();
        if (tray != null) tray.remove();
        System.exit(0);
    }
}
