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
import java.awt.Insets;
import java.awt.Rectangle;

import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;
import javax.swing.border.AbstractBorder;
import javax.swing.border.Border;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.UIResource;
import javax.swing.plaf.basic.BasicButtonListener;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicGraphicsUtils;

/** Paints Amber Dark's button surface and text with Motif's layout and interactions. */
public final class AmberDarkMotifButtonUI extends BasicButtonUI {
    public static ComponentUI createUI(JComponent component) {
        return new AmberDarkMotifButtonUI();
    }

    @Override
    protected void installDefaults(AbstractButton button) {
        super.installDefaults(button);
        LookAndFeel.installProperty(button, "opaque", false);
    }

    @Override
    protected BasicButtonListener createButtonListener(AbstractButton button) {
        return new BasicButtonListener(button) {
            @Override
            protected void checkOpacity(AbstractButton button) {
                button.setOpaque(false);
            }
        };
    }

    @Override
    public void paint(Graphics graphics, JComponent component) {
        AbstractButton button = (AbstractButton) component;
        fillContentArea(graphics, button, button.getBackground());
        super.paint(graphics, component);
    }

    @Override
    protected void paintButtonPressed(Graphics graphics, AbstractButton button) {
        fillContentArea(graphics, button, UIManager.getColor("Button.select"));
    }

    @Override
    protected void paintText(Graphics graphics, JComponent component, Rectangle bounds, String text) {
        AbstractButton button = (AbstractButton) component;
        if (button.isEnabled()) {
            super.paintText(graphics, component, bounds, text);
            return;
        }

        // BasicButtonUI's embossed disabled text derives from the background and is too dark here.
        graphics.setColor(UIManager.getColor("Button.disabledText"));
        BasicGraphicsUtils.drawStringUnderlineCharAt(graphics, text, button.getDisplayedMnemonicIndex(),
                bounds.x, bounds.y + graphics.getFontMetrics().getAscent());
    }

    private static void fillContentArea(Graphics graphics, AbstractButton button, Color color) {
        if (!button.isContentAreaFilled()) {
            return;
        }

        Rectangle content = contentBounds(button);
        graphics.setColor(color);
        graphics.fillRect(content.x, content.y, content.width, content.height);
    }

    private static Rectangle contentBounds(AbstractButton button) {
        Insets insets = button.getInsets();
        Insets margin = button.getMargin();
        int left = insets.left - margin.left;
        int top = insets.top - margin.top;
        int width = button.getWidth() - left - insets.right + margin.right;
        int height = button.getHeight() - top - insets.bottom + margin.bottom;
        return new Rectangle(left, top, width, height);
    }

    static final class ButtonBorder extends AbstractBorder implements UIResource {
        private final Border motifBorder;

        ButtonBorder(Border motifBorder) {
            this.motifBorder = motifBorder;
        }

        @Override
        public Insets getBorderInsets(Component component, Insets insets) {
            Insets motifInsets = motifBorder.getBorderInsets(component);
            insets.set(motifInsets.top, motifInsets.left, motifInsets.bottom, motifInsets.right);
            return insets;
        }

        @Override
        public void paintBorder(Component component, Graphics graphics, int x, int y, int width, int height) {
            boolean enabled = component.isEnabled();
            boolean focused = enabled && component.hasFocus()
                    && component instanceof AbstractButton && ((AbstractButton) component).isFocusPainted();
            Color outline = UIManager.getColor(focused ? "Button.focusBorder"
                    : enabled ? "Button.outline" : "Button.disabledBorder");
            Rectangle frame = new Rectangle(0, 0, width, height);
            if (component instanceof AbstractButton) {
                Rectangle content = contentBounds((AbstractButton) component);
                // Keep the frame next to the button surface, inside Motif's layout padding.
                content.grow(1, 1);
                frame = frame.intersection(content);
            }
            graphics.setColor(outline);
            graphics.drawRect(x + frame.x, y + frame.y, frame.width - 1, frame.height - 1);
            if (enabled && component instanceof JButton && ((JButton) component).isDefaultButton()) {
                graphics.setColor(UIManager.getColor("Button.disabledBorder"));
                graphics.drawRect(x + frame.x + 2, y + frame.y + 2, frame.width - 5, frame.height - 5);
            }
        }
    }
}
