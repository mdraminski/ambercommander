/*
 * This file is part of muCommander, http://www.mucommander.com
 *
 * muCommander is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * muCommander is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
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
