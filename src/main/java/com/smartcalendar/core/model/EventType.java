package com.smartcalendar.core.model;

import java.util.ArrayList;
import java.util.List;

public enum EventType {
    THI("Thi", 90, Priority.HIGH, 1440, 180, 30),
    DEADLINE("Deadline", 30, Priority.MEDIUM, 1440, 180),
    HOP("Họp", 60, Priority.MEDIUM, 30),
    HOC("Học", 90, Priority.MEDIUM),
    KHAC("Khác", 60, Priority.LOW);

    public final String label;
    public final int defaultDurationMin;
    public final Priority defaultPriority;
    private final int[] defaultReminders;

    EventType(String label, int defaultDurationMin, Priority defaultPriority, int... defaultReminders) {
        this.label = label;
        this.defaultDurationMin = defaultDurationMin;
        this.defaultPriority = defaultPriority;
        this.defaultReminders = defaultReminders;
    }

    public List<Integer> defaultReminderList() {
        List<Integer> list = new ArrayList<>();
        for (int m : defaultReminders) list.add(m);
        return list;
    }

    @Override
    public String toString() {
        return label;
    }
}
