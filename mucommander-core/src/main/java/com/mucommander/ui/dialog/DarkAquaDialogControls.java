package com.mucommander.ui.dialog;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JScrollBar;
import javax.swing.UIManager;
import javax.swing.plaf.BorderUIResource;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.BasicGraphicsUtils;
import javax.swing.plaf.basic.ComboPopup;
import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;

/** Paints the Amber Dark Aqua controls used by Preferences, About and Properties. */
public final class DarkAquaDialogControls {
    private static final Color SILVER = new ColorUIResource(0xd0d5dd);
    private static final Color SILVER_BOTTOM = new Color(0xafb8c5);
    private static final Color HOVER = new Color(0xdde2e9);
    private static final Color PRESSED = new Color(0xa6b0bd);
    private static final Color TEXT = new ColorUIResource(0x20262d);
    private static final Color POPUP_SURFACE = new ColorUIResource(0x30353d);
    private static final Color POPUP_TEXT = new ColorUIResource(0xf4f5f7);
    private static final Color DISABLED_SURFACE = new Color(0x22262c);
    private static final Color DISABLED_TEXT = new Color(0xa6aeb9);
    private static final Color OUTLINE = new Color(0x7d8794);
    private static final Color DISABLED_OUTLINE = new Color(0x424953);
    private static final Color FOCUS = new Color(0xa9743c);

    private DarkAquaDialogControls() {
    }

    public static void installOn(Container root) {
        if (!UIManager.getBoolean("AmberCommander.darkAquaDialogControls")) {
            return;
        }
        applyToChildren(root);
    }

    private static void applyToChildren(Container root) {
        for (var child : root.getComponents()) {
            if (child instanceof JButton) {
                var button = (JButton) child;
                if (!(button.getUI() instanceof ButtonUI)) {
                    button.setUI(new ButtonUI());
                }
            } else if (child instanceof JComboBox) {
                var combo = (JComboBox<?>) child;
                if (!(combo.getUI() instanceof ComboUI)) {
                    combo.setUI(new ComboUI());
                }
            } else if (child instanceof Container && !(child instanceof JScrollBar)) {
                applyToChildren((Container) child);
            }
        }
    }

    private static void paintSurface(Graphics graphics, JComponent control, Color enabledFill, boolean focused) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int inset = control instanceof JButton ? 2 : 0;
            int width = control.getWidth() - 2 * inset;
            if (control.isEnabled()) {
                g.setPaint(new GradientPaint(0, 0, enabledFill, 0, Math.max(1, control.getHeight()), SILVER_BOTTOM));
            } else {
                g.setColor(DISABLED_SURFACE);
            }
            g.fillRoundRect(inset, 0, width, control.getHeight(), 10, 10);
            g.setColor(!control.isEnabled() ? DISABLED_OUTLINE : focused ? FOCUS : OUTLINE);
            g.drawRoundRect(inset, 0, width - 1, control.getHeight() - 1, 10, 10);
        } finally {
            g.dispose();
        }
    }

    private static final class ButtonUI extends BasicButtonUI {
        @Override
        protected void installDefaults(AbstractButton button) {
            super.installDefaults(button);
            button.setBorder(new BorderUIResource.EmptyBorderUIResource(3, 14, 3, 14));
            button.setForeground(TEXT);
            button.setBackground(SILVER);
        }

        @Override
        public void update(Graphics g, JComponent c) {
            var button = (JButton) c;
            var model = button.getModel();
            Color fill = model.isArmed() && model.isPressed() ? PRESSED
                    : model.isRollover() ? HOVER : SILVER;
            paintSurface(g, button, fill, button.hasFocus() || button.isDefaultButton());
            paint(g, button);
        }

        @Override
        protected void paintText(Graphics g, AbstractButton button, Rectangle bounds, String text) {
            g.setColor(button.isEnabled() ? TEXT : DISABLED_TEXT);
            int baseline = bounds.y + g.getFontMetrics().getAscent();
            BasicGraphicsUtils.drawStringUnderlineCharAt(g, text, button.getDisplayedMnemonicIndex(), bounds.x, baseline);
        }
    }

    private static final class ComboUI extends BasicComboBoxUI {
        @Override
        protected void installDefaults() {
            super.installDefaults();
            comboBox.setBorder(new BorderUIResource.EmptyBorderUIResource(3, 8, 3, 2));
            comboBox.setForeground(TEXT);
            comboBox.setBackground(SILVER);
            squareButton = false;
        }

        @Override
        protected JButton createArrowButton() {
            var arrow = new JButton() {
                @Override
                public void paint(Graphics graphics) {
                    Graphics2D g = (Graphics2D) graphics.create();
                    try {
                        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        int x = getWidth() / 2;
                        int y = getHeight() / 2;
                        g.setColor(isEnabled() ? TEXT : DISABLED_TEXT);
                        g.drawPolyline(new int[]{x - 4, x, x + 4}, new int[]{y - 2, y + 2, y - 2}, 3);
                    } finally {
                        g.dispose();
                    }
                }
            };
            arrow.setBorder(BorderFactory.createEmptyBorder());
            arrow.setPreferredSize(new Dimension(24, 18));
            return arrow;
        }

        @Override
        protected ComboPopup createPopup() {
            var popup = new BasicComboPopup(comboBox);
            popup.setBorder(new BorderUIResource.LineBorderUIResource(OUTLINE));
            popup.getList().setBackground(POPUP_SURFACE);
            popup.getList().setForeground(POPUP_TEXT);
            popup.getList().setSelectionBackground(SILVER);
            popup.getList().setSelectionForeground(TEXT);
            return popup;
        }

        @Override
        public void update(Graphics g, JComponent c) {
            paintSurface(g, c, SILVER, c.hasFocus() || isPopupVisible(comboBox));
            paint(g, c);
        }

        @Override
        public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) {
            // The rounded surface is painted by update().
        }

        @Override
        public void paintCurrentValue(Graphics g, Rectangle bounds, boolean hasFocus) {
            var item = comboBox.getRenderer().getListCellRendererComponent(listBox, comboBox.getSelectedItem(), -1, false, false);
            item.setFont(comboBox.getFont());
            item.setForeground(comboBox.isEnabled() ? TEXT : DISABLED_TEXT);
            if (item instanceof JComponent) {
                var cell = (JComponent) item;
                boolean opaque = cell.isOpaque();
                cell.setOpaque(false);
                try {
                    currentValuePane.paintComponent(g, cell, comboBox, bounds.x, bounds.y, bounds.width, bounds.height, false);
                } finally {
                    cell.setOpaque(opaque);
                }
            } else {
                currentValuePane.paintComponent(g, item, comboBox, bounds.x, bounds.y, bounds.width, bounds.height, false);
            }
        }
    }
}
