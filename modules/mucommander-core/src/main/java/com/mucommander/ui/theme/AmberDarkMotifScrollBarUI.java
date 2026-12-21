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

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JScrollBar;
import javax.swing.UIManager;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicArrowButton;
import javax.swing.plaf.basic.BasicScrollBarUI;

/** Retains Motif's compact scrollbar with a dedicated palette for the arrows. */
public final class AmberDarkMotifScrollBarUI extends BasicScrollBarUI {
    public static ComponentUI createUI(JComponent component) {
        return new AmberDarkMotifScrollBarUI();
    }

    @Override
    public Dimension getPreferredSize(JComponent component) {
        var insets = component.getInsets();
        boolean vertical = scrollbar.getOrientation() == JScrollBar.VERTICAL;
        return new Dimension(insets.left + insets.right + (vertical ? scrollBarWidth : 33),
                insets.top + insets.bottom + (vertical ? 33 : scrollBarWidth));
    }

    @Override
    protected JButton createIncreaseButton(int direction) {
        return new ArrowButton(direction);
    }

    @Override
    protected JButton createDecreaseButton(int direction) {
        return new ArrowButton(direction);
    }

    @Override
    protected void paintTrack(Graphics graphics, JComponent component, Rectangle track) {
        graphics.setColor(trackColor);
        graphics.fillRect(track.x, track.y, track.width, track.height);
    }

    @Override
    protected void paintThumb(Graphics graphics, JComponent component, Rectangle thumb) {
        if (thumb.isEmpty() || !component.isEnabled()) {
            return;
        }
        int right = thumb.x + thumb.width - 1;
        int bottom = thumb.y + thumb.height - 1;
        graphics.setColor(thumbColor);
        graphics.fillRect(thumb.x, thumb.y, thumb.width, thumb.height);
        graphics.setColor(thumbHighlightColor);
        graphics.drawLine(thumb.x, thumb.y, right, thumb.y);
        graphics.drawLine(thumb.x, thumb.y, thumb.x, bottom);
        graphics.setColor(thumbLightShadowColor);
        graphics.drawLine(thumb.x + 1, bottom, right, bottom);
        graphics.drawLine(right, thumb.y + 1, right, bottom);
    }

    private static final class ArrowButton extends BasicArrowButton {
        ArrowButton(int direction) {
            super(direction);
            setFocusable(false);
        }

        @Override
        public Dimension getPreferredSize() {
            return getDirection() == NORTH || getDirection() == SOUTH
                    ? new Dimension(11, 12) : new Dimension(12, 11);
        }

        @Override
        public void paint(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                boolean pressed = getModel().isPressed();
                g.setColor(UIManager.getColor(pressed ? "ScrollBar.thumbShadow" : "ScrollBar.background"));
                g.fillRect(0, 0, getWidth(), getHeight());

                g.translate(getWidth() / 2.0, getHeight() / 2.0);
                switch (getDirection()) {
                    case EAST: g.rotate(Math.PI / 2); break;
                    case SOUTH: g.rotate(Math.PI); break;
                    case WEST: g.rotate(-Math.PI / 2); break;
                    default: break;
                }
                g.setColor(UIManager.getColor(isEnabled() ? "ScrollBar.arrowForeground" : "ScrollBar.disabledArrowForeground"));
                g.fillPolygon(new int[]{-4, 0, 4}, new int[]{3, -3, 3}, 3);
            } finally {
                g.dispose();
            }
        }
    }
}
