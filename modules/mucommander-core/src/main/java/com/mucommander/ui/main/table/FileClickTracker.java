/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.main.table;

import java.awt.Point;

/** Pairs completed primary-button gestures by model identity, independently in each table. */
final class FileClickTracker {
    private final int interval;
    private final int threshold;
    private Object pressed, previous;
    private Point origin, previousOrigin;
    private long when, previousWhen;

    FileClickTracker(int interval, int threshold) {
        this.interval = interval;
        this.threshold = threshold;
    }

    void reset() {
        pressed = previous = null;
    }

    void press(Object entry, Point point, long time) {
        if (pressed != null || entry == null) reset();
        pressed = entry;
        origin = point;
        when = time;
    }

    private boolean near(Point a, Point b) {
        return Math.abs(a.x - b.x) <= threshold && Math.abs(a.y - b.y) <= threshold;
    }

    void drag(Point point) {
        if (pressed != null && !near(origin, point)) reset();
    }

    boolean release(Object entry, Point point) {
        if (pressed == null || pressed != entry || !near(origin, point)) {
            reset();
            return false;
        }
        pressed = null;
        if (entry == previous && when >= previousWhen && when - previousWhen <= interval
                && near(previousOrigin, origin)) {
            reset();
            return true;
        }
        previous = entry;
        previousWhen = when;
        previousOrigin = origin;
        return false;
    }

    boolean pending(Object entry) {
        return entry != null && entry == previous;
    }
}
