/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Based on the trolCommander calculator feature by Oleg Trifonov and contributors.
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
import com.mucommander.ui.dialog.calculator.CalculatorDialog;
import com.mucommander.ui.main.MainFrame;

import java.util.Map;

@InvokesDialog
public final class CalculatorAction extends MuAction {
    public CalculatorAction(MainFrame mainFrame, Map<String, Object> properties) {
        super(mainFrame, properties);
    }

    @Override
    public void performAction() {
        new CalculatorDialog(mainFrame.getJFrame()).showDialog();
    }

    @Override
    public ActionDescriptor getDescriptor() {
        return new Descriptor();
    }

    public static final class Descriptor extends AbstractActionDescriptor {
        @Override
        public String getId() {
            return ActionType.Calculator.getId();
        }

        @Override
        public ActionCategory getCategory() {
            return ActionCategory.MISC;
        }
    }
}
