/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.dialog.customization;

import com.mucommander.ui.action.ActionId;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Working copy of the two preview rows. The available pool is their complement. */
final class CommandBarLayout {
    enum Row { AVAILABLE, REGULAR, ALTERNATE }
    static final class Drag {
        final Row row;
        final int index;
        final ActionId action;

        Drag(Row row, int index, ActionId action) {
            this.row = row;
            this.index = index;
            this.action = action;
        }
    }

    final List<ActionId> regular;
    final List<ActionId> alternate;

    CommandBarLayout(ActionId[] actions, ActionId[] alternatives) {
        regular = new ArrayList<>(Arrays.asList(actions));
        alternate = new ArrayList<>(Arrays.asList(Arrays.copyOf(alternatives, actions.length)));
    }

    boolean accepts(Drag drag, Row target, int index) {
        if (drag == null || drag.action == null || drag.index < 0)
            return false;
        int from = drag.index;
        if (drag.row != Row.AVAILABLE) {
            var source = drag.row == Row.REGULAR ? regular : alternate;
            if (from >= source.size() || !drag.action.equals(source.get(from)))
                return false;
        } else if (regular.contains(drag.action) || alternate.contains(drag.action)) {
            return false;
        }
        if (target == Row.AVAILABLE)
            return drag.row != Row.AVAILABLE;
        if (target == Row.REGULAR)
            return index >= 0 && index <= regular.size()
                    && (drag.row != Row.REGULAR || (index != from && index != from + 1));
        return index >= 0 && index < regular.size()
                && (drag.row == Row.AVAILABLE || index != from);
    }

    boolean move(Drag drag, Row target, int index) {
        if (!accepts(drag, target, index))
            return false;

        // Only a reorder of the primary row moves the whole column.
        ActionId companion = null;
        if (drag.row == Row.REGULAR) {
            regular.remove(drag.index);
            companion = alternate.remove(drag.index);
            if (index > drag.index)
                index--;
        } else if (drag.row == Row.ALTERNATE) {
            alternate.set(drag.index, null);
        }
        if (target == Row.REGULAR) {
            regular.add(index, drag.action);
            alternate.add(index, companion);
        } else if (target == Row.ALTERNATE) {
            alternate.set(index, drag.action);
        }
        return true;
    }
}
