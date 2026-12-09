package com.smartcalendar.core;

import com.smartcalendar.core.conflict.ConflictDetector;
import com.smartcalendar.core.model.Event;
import com.smartcalendar.core.model.EventType;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConflictDetectorTest {
    private static Event ev(int h1, int m1, int h2, int m2) {
        return new Event("x", EventType.KHAC,
                LocalDateTime.of(2026, 10, 14, h1, m1), LocalDateTime.of(2026, 10, 14, h2, m2));
    }

    @Test
    void partialOverlap() {
        assertTrue(ConflictDetector.overlaps(ev(8, 0, 10, 0), ev(9, 30, 11, 0)));
        assertEquals(30, ConflictDetector.overlapMinutes(ev(8, 0, 10, 0), ev(9, 30, 11, 0)));
    }

    @Test
    void identicalAndContained() {
        assertTrue(ConflictDetector.overlaps(ev(8, 0, 10, 0), ev(8, 0, 10, 0)));
        assertTrue(ConflictDetector.overlaps(ev(8, 0, 12, 0), ev(9, 0, 10, 0)));
    }

    @Test
    void backToBackIsNotConflict() {
        assertFalse(ConflictDetector.overlaps(ev(8, 0, 10, 0), ev(10, 0, 11, 0)));
    }

    @Test
    void findAllPairs() {
        List<Event> list = Arrays.asList(ev(8, 0, 10, 0), ev(9, 0, 11, 0), ev(10, 30, 12, 0), ev(13, 0, 14, 0));
        // (8-10, 9-11) và (9-11, 10:30-12) trùng; 13-14 không trùng ai
        assertEquals(2, ConflictDetector.findAllPairs(list).size());
    }
}
