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

package com.mucommander.ui.main;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JSplitPane;
import javax.swing.UIManager;
import javax.swing.border.AbstractBorder;

/** Recolors the native dividers around the file panes while keeping their Aqua controls. */
final class AquaFilePaneDivider extends AbstractBorder {
    private static final String DIVIDER_PAINTER = "JSplitPane.dividerPainter";
    private final Color background;
    private final boolean horizontal;

    private AquaFilePaneDivider(Color background, boolean horizontal) {
        this.background = background;
        this.horizontal = horizontal;
    }

    static void installOn(JSplitPane pane) {
        pane.addPropertyChangeListener("UI", event -> applyTo(pane));
        pane.addPropertyChangeListener("orientation", event -> applyTo(pane));
        applyTo(pane);
    }

    private static void applyTo(JSplitPane pane) {
        Color background = UIManager.getColor("AmberCommander.aquaFilePaneBackground");
        Color grip = UIManager.getColor("AmberCommander.aquaDividerGrip");
        pane.putClientProperty(DIVIDER_PAINTER, grip == null ? null
                : new AquaFilePaneDivider(background, pane.getOrientation() == JSplitPane.VERTICAL_SPLIT));
    }

    @Override
    public void paintBorder(Component component, Graphics graphics, int x, int y, int width, int height) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            Color grip = UIManager.getColor("AmberCommander.aquaDividerGrip");
            if (background != null) {
                g.setColor(background);
                g.fillRect(x, y, width, height);

                g.setColor(grip);
                int centerX = x + width / 2 - 1;
                int centerY = y + height / 2 - 1;
                for (int offset = -4; offset <= 4; offset += 4) {
                    g.fillOval(centerX + (horizontal ? offset : 0), centerY + (horizontal ? 0 : offset), 2, 2);
                }
            } else {
                // Keep Aqua's separator surface and darken its round handle.
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(grip);
                g.fillOval(x + (width - 6) / 2, y + (height - 6) / 2, 6, 6);
            }

            // Aqua paints the border after the controls, so redraw their icons with the theme's contrast.
            for (Component child : ((Container) component).getComponents()) {
                if (child instanceof JButton && child.isVisible() && child.getWidth() > 0 && child.getHeight() > 0) {
                    JButton button = (JButton) child;
                    Icon icon = button.getIcon();
                    if (icon != null) {
                        paintArrow(g, button, icon, x, y);
                    }
                }
            }
        } finally {
            g.dispose();
        }
    }

    private static void paintArrow(Graphics2D graphics, JButton button, Icon icon, int x, int y) {
        int width = icon.getIconWidth();
        int height = icon.getIconHeight();
        var transform = graphics.getTransform();
        int scale = Math.max(1, (int) Math.ceil(Math.max(transform.getScaleX(), transform.getScaleY())));
        BufferedImage glyph = new BufferedImage(width * scale, height * scale, BufferedImage.TYPE_INT_ARGB);
        Graphics2D mask = glyph.createGraphics();
        try {
            mask.scale(scale, scale);
            icon.paintIcon(button, mask, 0, 0);
            // Keep the native arrow's silhouette and antialiasing while tinting it at display scale.
            mask.setComposite(AlphaComposite.SrcIn);
            mask.setColor(UIManager.getColor(button.isEnabled()
                    ? "AmberCommander.aquaDividerArrow" : "AmberCommander.aquaDividerDisabledArrow"));
            mask.fillRect(0, 0, width, height);
        } finally {
            mask.dispose();
        }
        graphics.drawImage(glyph,
                x + button.getX() + (button.getWidth() - width) / 2,
                y + button.getY() + (button.getHeight() - height) / 2,
                width, height, null);
    }
}
