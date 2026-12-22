/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.action.impl;

import java.util.Map;

import com.mucommander.desktop.ActionType;
import com.mucommander.ui.action.AbstractActionDescriptor;
import com.mucommander.ui.action.ActionCategory;
import com.mucommander.ui.action.MuAction;
import com.mucommander.ui.action.NoIcon;
import com.mucommander.ui.main.MainFrame;

public final class ToggleThumbnailsAction extends MuAction {
    public ToggleThumbnailsAction(MainFrame mainFrame, Map<String, Object> properties) {
        super(mainFrame, properties);
    }

    @Override
    public void performAction() {
        var table = mainFrame.getActiveTable();
        table.setThumbnailsVisible(!table.isThumbnailsVisible());
    }

    @Override
    public Descriptor getDescriptor() {
        return new Descriptor();
    }

    @NoIcon
    public static final class Descriptor extends AbstractActionDescriptor {
        @Override
        public String getId() {
            return ActionType.ToggleThumbnails.getId();
        }

        @Override
        public ActionCategory getCategory() {
            return ActionCategory.VIEW;
        }
    }
}
