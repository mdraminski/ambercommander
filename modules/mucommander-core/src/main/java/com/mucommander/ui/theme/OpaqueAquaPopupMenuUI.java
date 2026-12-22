/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.theme;

import java.awt.Color;
import java.awt.Window;
import java.awt.event.MouseEvent;

import javax.swing.JComponent;
import javax.swing.JPopupMenu;
import javax.swing.JWindow;
import javax.swing.Popup;
import javax.swing.SwingUtilities;
import javax.swing.UIDefaults;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicPopupMenuUI;

/** Keeps Swing menus opaque when the Aqua popup factory supplies a translucent window. */
public final class OpaqueAquaPopupMenuUI extends BasicPopupMenuUI {
    public static void install(UIDefaults defaults) {
        String className = OpaqueAquaPopupMenuUI.class.getName();
        defaults.put("PopupMenuUI", className);
        defaults.put(className, OpaqueAquaPopupMenuUI.class);
    }

    public static ComponentUI createUI(JComponent component) {
        return new OpaqueAquaPopupMenuUI();
    }

    @Override
    public boolean isPopupTrigger(MouseEvent event) {
        return event.isPopupTrigger();
    }

    @Override
    public Popup getPopup(JPopupMenu menu, int x, int y) {
        Popup popup = super.getPopup(menu, x, y);
        Window window = SwingUtilities.getWindowAncestor(menu);
        Window owner = SwingUtilities.getWindowAncestor(menu.getInvoker());
        if (window instanceof JWindow && window.getType() == Window.Type.POPUP && window != owner) {
            var popupWindow = (JWindow) window;
            // Aqua reapplies the root pane's alpha when the native window is shown.
            popupWindow.getRootPane().putClientProperty("Window.alpha", 1f);
            Color background = window.getBackground();
            if (background != null && background.getAlpha() < 255) {
                window.setBackground(new Color(background.getRGB()));
            }
            if (window.getOpacity() < 1f) {
                window.setOpacity(1f);
            }
        }
        return popup;
    }
}
