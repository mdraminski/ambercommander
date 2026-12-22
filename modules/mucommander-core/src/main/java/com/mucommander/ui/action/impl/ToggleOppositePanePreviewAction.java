/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Based on the trolCommander opposite-panel preview feature by Oleg Trifonov and contributors.
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.action.impl;

import com.mucommander.desktop.ActionType;
import com.mucommander.ui.action.AbstractActionDescriptor;
import com.mucommander.ui.action.ActionCategory;
import com.mucommander.ui.action.ActionDescriptor;
import com.mucommander.ui.action.MuAction;
import com.mucommander.ui.main.MainFrame;

import javax.swing.Action;
import java.util.Map;

/** Toggles the file preview in the inactive pane of the current window. */
public final class ToggleOppositePanePreviewAction extends MuAction {
    public ToggleOppositePanePreviewAction(MainFrame mainFrame, Map<String, Object> properties) {
        super(mainFrame, properties);
        putValue(Action.SELECTED_KEY, mainFrame.isOppositePanePreviewVisible());
    }

    @Override
    public void performAction() {
        mainFrame.setOppositePanePreviewVisible(!mainFrame.isOppositePanePreviewVisible());
    }

    @Override
    public ActionDescriptor getDescriptor() {
        return new Descriptor();
    }

    public static final class Descriptor extends AbstractActionDescriptor {
        @Override
        public String getId() {
            return ActionType.ToggleOppositePanePreview.getId();
        }

        @Override
        public ActionCategory getCategory() {
            return ActionCategory.VIEW;
        }
    }
}
