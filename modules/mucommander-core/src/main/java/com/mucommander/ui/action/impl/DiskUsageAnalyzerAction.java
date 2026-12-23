/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.action.impl;

import com.mucommander.desktop.ActionType;
import com.mucommander.ui.action.AbstractActionDescriptor;
import com.mucommander.ui.action.ActionCategory;
import com.mucommander.ui.action.ActionDescriptor;
import com.mucommander.ui.action.InvokesDialog;
import com.mucommander.ui.action.MuAction;
import com.mucommander.ui.diskusage.DiskUsageDialog;
import com.mucommander.ui.main.MainFrame;

import java.util.Map;

@InvokesDialog
public final class DiskUsageAnalyzerAction extends MuAction {
    public DiskUsageAnalyzerAction(MainFrame mainFrame, Map<String, Object> properties) {
        super(mainFrame, properties);
    }

    @Override
    public void performAction() {
        DiskUsageDialog.open(mainFrame, mainFrame.getActivePanel().getCurrentFolder());
    }

    @Override
    public ActionDescriptor getDescriptor() {
        return new Descriptor();
    }

    public static final class Descriptor extends AbstractActionDescriptor {
        @Override
        public String getId() {
            return ActionType.DiskUsageAnalyzer.getId();
        }

        @Override
        public ActionCategory getCategory() {
            return ActionCategory.MISC;
        }
    }
}
