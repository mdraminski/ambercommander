/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.main.table;

import java.awt.Point;
import org.testng.annotations.Test;
import static org.testng.Assert.*;

public class FileClickTrackerTest {
    private final Object item = new Object();
    private final Point origin = new Point(50, 20);

    private FileClickTracker firstClick() {
        FileClickTracker tracker = new FileClickTracker(500, 5);
        tracker.press(item, origin, 1000);
        tracker.drag(new Point(51, 20));
        assertFalse(tracker.release(item, new Point(51, 20)));
        assertTrue(tracker.pending(item));
        return tracker;
    }

    @Test public void slightMotionOpensOnlyOnce() {
        FileClickTracker tracker = firstClick();
        tracker.press(item, origin, 1150);
        tracker.drag(new Point(49, 21));
        assertTrue(tracker.release(item, new Point(49, 21)));
        assertFalse(tracker.pending(item));
        tracker.press(item, origin, 1250);
        assertFalse(tracker.release(item, origin));
    }

    @Test public void dragAndReturnOrNativeDragCancels() {
        FileClickTracker tracker = firstClick();
        tracker.press(item, origin, 1100);
        tracker.drag(new Point(56, 20));
        assertFalse(tracker.release(item, origin));
        assertFalse(tracker.pending(item));
        tracker = firstClick();
        tracker.press(item, origin, 1100);
        tracker.reset();
        assertFalse(tracker.release(item, origin));
    }

    @Test public void rejectStaleDifferentOrDistantClicks() {
        FileClickTracker tracker = firstClick();
        tracker.press(item, origin, 1501);
        assertFalse(tracker.release(item, origin));
        tracker = firstClick();
        Object replacement = new Object();
        tracker.press(replacement, origin, 1100);
        assertFalse(tracker.release(replacement, origin));
        tracker = firstClick();
        tracker.press(item, origin, 1100);
        assertFalse(tracker.release(replacement, origin));
        tracker = firstClick();
        Point far = new Point(150, 20);
        tracker.press(item, far, 1100);
        assertFalse(tracker.release(item, far));
    }
}
