/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.theme;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.UIManager;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicComboBoxUI;

/** Gives the Motif combo box arrow a border independent of its glyph color. */
public final class AmberDarkMotifComboBoxUI extends BasicComboBoxUI {
    public static ComponentUI createUI(JComponent component) {
        return new AmberDarkMotifComboBoxUI();
    }

    @Override
    protected JButton createArrowButton() {
        JButton button = super.createArrowButton();
        // An explicit border prevents BasicArrowButton from using the bright glyph color in its bevel.
        button.setBorder(BorderFactory.createLineBorder(UIManager.getColor("ComboBox.arrowButtonBorder")));
        return button;
    }
}
