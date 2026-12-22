/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.dialog;

import com.mucommander.ui.theme.UiScale;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JScrollBar;
import javax.swing.LookAndFeel;
import javax.swing.UIDefaults;
import javax.swing.UIManager;
import javax.swing.plaf.BorderUIResource;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.ComponentUI;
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

/** Paints Amber Dark dialog controls and provides Aqua combo boxes that can grow with the UI scale. */
public final class AquaDialogControls {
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
    private static final Color LIGHT_SURFACE = new ColorUIResource(0xffffff);
    private static final Color LIGHT_SURFACE_BOTTOM = new Color(0xf2f4f7);
    private static final Color LIGHT_DISABLED_SURFACE = new Color(0xe8ebef);
    private static final Color LIGHT_DISABLED_TEXT = new Color(0x59636f);
    private static final Color LIGHT_OUTLINE = new Color(0xb7c0ca);
    private static final Color LIGHT_FOCUS = new Color(0x347bd3);

    private AquaDialogControls() {
    }

    public static void installScaledComboBoxes(UIDefaults defaults) {
        String uiClass = ComboUI.class.getName();
        defaults.put("ComboBoxUI", uiClass);
        defaults.put(uiClass, ComboUI.class);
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
                    combo.setUI(new ComboUI(true));
                }
            } else if (child instanceof Container && !(child instanceof JScrollBar)) {
                applyToChildren((Container) child);
            }
        }
    }

    private static void paintSurface(Graphics graphics, JComponent control, Color enabledFill, boolean focused, boolean dark) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int inset = control instanceof JButton ? UiScale.scale(2) : 0;
            int width = control.getWidth() - 2 * inset;
            int arc = UiScale.scale(10);
            if (control.isEnabled()) {
                g.setPaint(new GradientPaint(0, 0, enabledFill, 0, Math.max(1, control.getHeight()),
                        dark ? SILVER_BOTTOM : LIGHT_SURFACE_BOTTOM));
            } else {
                g.setColor(dark ? DISABLED_SURFACE : LIGHT_DISABLED_SURFACE);
            }
            g.fillRoundRect(inset, 0, width, control.getHeight(), arc, arc);
            if (dark) {
                g.setColor(!control.isEnabled() ? DISABLED_OUTLINE : focused ? FOCUS : OUTLINE);
            } else {
                g.setColor(control.isEnabled() && focused ? LIGHT_FOCUS : LIGHT_OUTLINE);
            }
            g.drawRoundRect(inset, 0, width - 1, control.getHeight() - 1, arc, arc);
        } finally {
            g.dispose();
        }
    }

    private static final class ButtonUI extends BasicButtonUI {
        @Override
        protected void installDefaults(AbstractButton button) {
            super.installDefaults(button);
            // Leave the parent visible in the rounded corners, including on partial repaints.
            LookAndFeel.installProperty(button, "opaque", false);
            int vertical = UiScale.scale(3);
            int horizontal = UiScale.scale(14);
            button.setBorder(new BorderUIResource.EmptyBorderUIResource(vertical, horizontal, vertical, horizontal));
            button.setForeground(TEXT);
            button.setBackground(SILVER);
        }

        @Override
        public void update(Graphics g, JComponent c) {
            var button = (JButton) c;
            var model = button.getModel();
            Color fill = model.isArmed() && model.isPressed() ? PRESSED
                    : model.isRollover() ? HOVER : SILVER;
            paintSurface(g, button, fill, button.hasFocus() || button.isDefaultButton(), true);
            paint(g, button);
        }

        @Override
        protected void paintText(Graphics g, AbstractButton button, Rectangle bounds, String text) {
            g.setColor(button.isEnabled() ? TEXT : DISABLED_TEXT);
            int baseline = bounds.y + g.getFontMetrics().getAscent();
            BasicGraphicsUtils.drawStringUnderlineCharAt(g, text, button.getDisplayedMnemonicIndex(), bounds.x, baseline);
        }
    }

    public static final class ComboUI extends BasicComboBoxUI {
        private final boolean dark;

        private ComboUI(boolean dark) {
            this.dark = dark;
        }

        public static ComponentUI createUI(JComponent component) {
            return new ComboUI(UIManager.getBoolean("AmberCommander.darkAquaDialogControls"));
        }

        @Override
        protected void installDefaults() {
            super.installDefaults();
            LookAndFeel.installProperty(comboBox, "opaque", false);
            int vertical = UiScale.scale(3);
            comboBox.setBorder(new BorderUIResource.EmptyBorderUIResource(vertical, UiScale.scale(8), vertical, UiScale.scale(2)));
            comboBox.setForeground(TEXT);
            comboBox.setBackground(dark ? SILVER : LIGHT_SURFACE);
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
                        int w = UiScale.scale(4);
                        int h = UiScale.scale(2);
                        if (!dark && isEnabled()) {
                            int side = UiScale.scale(14);
                            g.setColor(LIGHT_FOCUS);
                            g.fillRoundRect(x - side / 2, y - side / 2, side, side, w, w);
                            g.setColor(Color.WHITE);
                        } else {
                            g.setColor(isEnabled() ? TEXT : dark ? DISABLED_TEXT : LIGHT_DISABLED_TEXT);
                        }
                        g.drawPolyline(new int[]{x - w, x, x + w}, new int[]{y - h, y + h, y - h}, 3);
                    } finally {
                        g.dispose();
                    }
                }
            };
            arrow.setBorder(BorderFactory.createEmptyBorder());
            arrow.setPreferredSize(new Dimension(UiScale.scale(24), UiScale.scale(18)));
            return arrow;
        }

        @Override
        protected ComboPopup createPopup() {
            var popup = new BasicComboPopup(comboBox);
            popup.setBorder(new BorderUIResource.LineBorderUIResource(dark ? OUTLINE : LIGHT_OUTLINE));
            popup.getList().setBackground(dark ? POPUP_SURFACE : LIGHT_SURFACE);
            popup.getList().setForeground(dark ? POPUP_TEXT : TEXT);
            popup.getList().setSelectionBackground(dark ? SILVER : LIGHT_FOCUS);
            popup.getList().setSelectionForeground(dark ? TEXT : Color.WHITE);
            return popup;
        }

        @Override
        public void update(Graphics g, JComponent c) {
            paintSurface(g, c, dark ? SILVER : LIGHT_SURFACE, c.hasFocus() || isPopupVisible(comboBox), dark);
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
            item.setForeground(comboBox.isEnabled() ? TEXT : dark ? DISABLED_TEXT : LIGHT_DISABLED_TEXT);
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
