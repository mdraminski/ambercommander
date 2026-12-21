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
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.geom.Area;

import javax.swing.JButton;
import javax.swing.JSplitPane;
import javax.swing.UIManager;
import javax.swing.border.AbstractBorder;
import javax.swing.plaf.basic.BasicSplitPaneDivider;

/** Repaints the separator graphics while preserving the original divider controls. */
final class ThemedDividerBorder extends AbstractBorder {
    @Override
    public void paintBorder(Component component, Graphics graphics, int x, int y, int width, int height) {
        BasicSplitPaneDivider divider = (BasicSplitPaneDivider) component;
        JSplitPane pane = divider.getBasicSplitPaneUI().getSplitPane();
        Color grip = UIManager.getColor(pane.hasFocus() ? "SplitPane.focusedGripHighlight" : "SplitPane.gripHighlight");
        if (grip != null) {
            paintGripHighlights(divider, graphics, x, y, width, height, grip);
        }
        if (UIManager.getColor("SplitPane.arrowForeground") == null || divider.getComponentCount() != 2) {
            return;
        }

        // The divider paints its border after the native buttons.
        boolean sideBySide = divider.getBasicSplitPaneUI().getOrientation() == JSplitPane.HORIZONTAL_SPLIT;
        paintArrow(graphics, x, y, (JButton) divider.getComponent(0), sideBySide ? -Math.PI / 2 : 0);
        paintArrow(graphics, x, y, (JButton) divider.getComponent(1), sideBySide ? Math.PI / 2 : Math.PI);
    }

    private static void paintGripHighlights(BasicSplitPaneDivider divider, Graphics graphics, int x, int y,
                                            int width, int height, Color color) {
        // Metal's raised dots start two pixels inside the border and repeat every four pixels.
        Insets insets = divider.getInsets();
        int left = x + insets.left + 2;
        int top = y + insets.top + 2;
        int across = (width - insets.left - insets.right - 4) / 2 * 2;
        int down = (height - insets.top - insets.bottom - 4) / 2 * 2;
        Area grip = new Area(new Rectangle(x, y, width, height));
        for (Component child : divider.getComponents()) {
            if (child.isVisible()) {
                Rectangle bounds = child.getBounds();
                bounds.translate(x, y);
                grip.subtract(new Area(bounds));
            }
        }

        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.clip(grip);
            g.setColor(color);
            for (int column = 0; column < across; column += 2) {
                for (int row = column % 4; row < down; row += 4) {
                    g.fillRect(left + column, top + row, 1, 1);
                }
            }
        } finally {
            g.dispose();
        }
    }

    private static void paintArrow(Graphics graphics, int x, int y, JButton button, double rotation) {
        int width = button.getWidth();
        int height = button.getHeight();
        if (!button.isVisible() || width <= 0 || height <= 0) {
            return;
        }

        Graphics2D g = (Graphics2D) graphics.create(x + button.getX(), y + button.getY(), width, height);
        try {
            g.setColor(button.getBackground());
            g.fillRect(0, 0, width, height);
            g.translate(width / 2.0, height / 2.0);
            g.rotate(rotation);
            g.setColor(UIManager.getColor(button.isEnabled()
                    ? "SplitPane.arrowForeground" : "SplitPane.disabledArrowForeground"));
            int span = Math.max(1, Math.min(4, (Math.max(width, height) - 2) / 2));
            int depth = Math.max(1, Math.min(2, (Math.min(width, height) - 2) / 2));
            g.fillPolygon(new int[]{-span, 0, span}, new int[]{depth, -depth, depth}, 3);
        } finally {
            g.dispose();
        }
    }
}
