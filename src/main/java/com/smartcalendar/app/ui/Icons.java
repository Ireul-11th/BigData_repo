package com.smartcalendar.app.ui;

import javafx.scene.shape.SVGPath;

import java.util.Map;

/** Icon nét đơn giản vẽ bằng SVGPath (khung 16x16), tô màu bằng CSS class "icon". */
public final class Icons {
    private Icons() {}

    private static final Map<String, String> PATHS = Map.of(
            "plus", "M8 3 V13 M3 8 H13",
            "paste", "M5 3 H3.5 V14 H12.5 V3 H11 M5.5 1.8 H10.5 V4.2 H5.5 Z M5.5 8 H10.5 M5.5 10.5 H9",
            "week", "M2.5 3.5 H13.5 V13.5 H2.5 Z M2.5 6.5 H13.5 M5.5 2 V4.5 M10.5 2 V4.5 M5.5 9.5 H6.5 M9.5 9.5 H10.5",
            "list", "M5.5 4 H13.5 M5.5 8 H13.5 M5.5 12 H13.5 M2.5 4 H2.8 M2.5 8 H2.8 M2.5 12 H2.8",
            "chart", "M3 13.5 H13.5 M5 11 V8 M8 11 V4 M11 11 V6.5",
            "trash", "M3 4.5 H13 M6 4.5 V3 H10 V4.5 M4.5 4.5 L5.2 13.5 H10.8 L11.5 4.5 M7 7 V11 M9 7 V11",
            "download", "M8 2.5 V10 M5 7.5 L8 10.5 L11 7.5 M3 13 H13");

    public static SVGPath of(String name) {
        SVGPath p = new SVGPath();
        p.setContent(PATHS.getOrDefault(name, ""));
        p.getStyleClass().add("icon");
        return p;
    }
}
