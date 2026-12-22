/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.dialog.customization;

import com.mucommander.ui.action.ActionId;
import com.mucommander.ui.dialog.customization.CommandBarLayout.Drag;
import org.testng.annotations.Test;

import java.util.Arrays;
import java.util.List;

import static com.mucommander.ui.dialog.customization.CommandBarLayout.Row.*;
import static org.testng.Assert.*;

public class CommandBarLayoutTest {
    private final ActionId copy = ActionId.asCommandBarAction("copy");
    private final ActionId local = ActionId.asCommandBarAction("localCopy");
    private final ActionId view = ActionId.asCommandBarAction("view");
    private final ActionId edit = ActionId.asCommandBarAction("edit");

    private CommandBarLayout initial() {
        return new CommandBarLayout(new ActionId[]{copy, view}, new ActionId[]{local, null});
    }

    @Test
    public void movesWholeColumnsInBothDirections() {
        var layout = initial();
        assertTrue(layout.move(new Drag(REGULAR, 0, copy), REGULAR, 2));
        assertEquals(layout.regular, List.of(view, copy));
        assertEquals(layout.alternate, Arrays.asList(null, local));
        assertTrue(layout.move(new Drag(REGULAR, 1, copy), REGULAR, 0));
        assertEquals(layout.regular, List.of(copy, view));
        assertEquals(layout.alternate, Arrays.asList(local, null));
    }

    @Test
    public void rejectsEmptyStaleAndNoOpDrops() {
        var layout = initial();
        assertFalse(layout.move(new Drag(ALTERNATE, 1, null), REGULAR, 0));
        assertFalse(layout.move(new Drag(REGULAR, 0, view), REGULAR, 2));
        assertFalse(layout.move(new Drag(REGULAR, 0, copy), REGULAR, 1));
        assertFalse(layout.move(new Drag(REGULAR, 0, copy), ALTERNATE, 0));
        assertFalse(layout.move(new Drag(AVAILABLE, 0, edit), ALTERNATE, -1));
        assertFalse(layout.move(new Drag(AVAILABLE, 0, edit), AVAILABLE, 0));
        assertEquals(layout.regular, List.of(copy, view));
        assertEquals(layout.alternate, Arrays.asList(local, null));
    }

    @Test
    public void movesBetweenRowsAndReplacesAlternates() {
        var layout = initial();
        assertTrue(layout.move(new Drag(AVAILABLE, 0, edit), ALTERNATE, 0));
        assertTrue(layout.move(new Drag(ALTERNATE, 0, edit), ALTERNATE, 1));
        assertTrue(layout.move(new Drag(ALTERNATE, 1, edit), REGULAR, 0));
        assertEquals(layout.regular, List.of(edit, copy, view));
        assertTrue(layout.move(new Drag(REGULAR, 0, edit), ALTERNATE, 2));
        assertEquals(layout.alternate, Arrays.asList(null, edit));
        assertTrue(layout.move(new Drag(ALTERNATE, 1, edit), AVAILABLE, -1));
        assertEquals(layout.alternate, Arrays.asList(null, null));
    }

    @Test
    public void canRefillAnEmptyBar() {
        var layout = initial();
        assertTrue(layout.move(new Drag(REGULAR, 0, copy), AVAILABLE, 0));
        assertTrue(layout.move(new Drag(REGULAR, 0, view), AVAILABLE, 0));
        assertFalse(layout.move(new Drag(AVAILABLE, 1, copy), ALTERNATE, 0));
        assertTrue(layout.move(new Drag(AVAILABLE, 1, copy), REGULAR, 0));
        assertEquals(layout.regular, List.of(copy));
        assertNull(layout.alternate.get(0));
    }
}
