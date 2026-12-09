package com.smartcalendar.app.ui;

import javafx.application.Platform;
import javafx.stage.Stage;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.image.BufferedImage;

public class TrayIconManager {
    private final Stage stage;
    private TrayIcon icon;

    public TrayIconManager(Stage stage) {
        this.stage = stage;
    }

    public boolean install() {
        if (!SystemTray.isSupported()) return false;
        try {
            BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setColor(new Color(0xB8521C));
            g.fillOval(1, 1, 14, 14);
            g.dispose();

            Runnable open = () -> Platform.runLater(() -> {
                stage.show();
                stage.toFront();
            });
            MenuItem openItem = new MenuItem("Mở Smart Calendar");
            openItem.addActionListener(e -> open.run());
            MenuItem exitItem = new MenuItem("Thoát");
            exitItem.addActionListener(e -> {
                remove();
                Platform.exit();
            });
            PopupMenu menu = new PopupMenu();
            menu.add(openItem);
            menu.add(exitItem);

            icon = new TrayIcon(img, "Smart Calendar", menu);
            icon.addActionListener(e -> open.run());
            SystemTray.getSystemTray().add(icon);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public void remove() {
        if (icon != null) {
            SystemTray.getSystemTray().remove(icon);
            icon = null;
        }
    }
}
