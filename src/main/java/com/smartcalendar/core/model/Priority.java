package com.smartcalendar.core.model;

public enum Priority {
    LOW(0, "Thấp"), MEDIUM(1, "Trung bình"), HIGH(2, "Cao");

    public final int level;
    public final String label;

    Priority(int level, String label) {
        this.level = level;
        this.label = label;
    }

    public static Priority fromLevel(int level) {
        for (Priority p : values()) {
            if (p.level == level) return p;
        }
        return MEDIUM;
    }
}
