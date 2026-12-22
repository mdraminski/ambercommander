/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.theme;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JScrollBar;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;

/** Paints the Amber Dark scrollbar while Aqua supplies the rest of the interface. */
public final class AmberDarkAquaScrollBarUI extends BasicScrollBarUI {
    private static final Color TRACK = new Color(0x282c32);
    private static final Color THUMB = new Color(0x7c8591);
    private static final Color HOVER_THUMB = new Color(0x929ca9);
    private static final Color DRAG_THUMB = new Color(0xa6afba);

    public static ComponentUI createUI(JComponent component) {
        return new AmberDarkAquaScrollBarUI();
    }

    @Override
    protected JButton createIncreaseButton(int orientation) {
        return hiddenButton();
    }

    @Override
    protected JButton createDecreaseButton(int orientation) {
        return hiddenButton();
    }

    private static JButton hiddenButton() {
        var button = new JButton();
        button.setPreferredSize(new Dimension(0, 0));
        button.setFocusable(false);
        return button;
    }

    @Override
    protected void paintTrack(Graphics graphics, JComponent component, Rectangle bounds) {
        graphics.setColor(TRACK);
        graphics.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
    }

    @Override
    protected void paintThumb(Graphics graphics, JComponent component, Rectangle bounds) {
        if (!component.isEnabled() || bounds.isEmpty()) {
            return;
        }

        boolean vertical = scrollbar.getOrientation() == JScrollBar.VERTICAL;
        int xInset = vertical ? 3 : 2;
        int yInset = vertical ? 2 : 3;
        int width = bounds.width - 2 * xInset;
        int height = bounds.height - 2 * yInset;
        if (width <= 0 || height <= 0) {
            return;
        }

        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(isDragging ? DRAG_THUMB : isThumbRollover() ? HOVER_THUMB : THUMB);
            int arc = Math.min(width, height);
            g.fillRoundRect(bounds.x + xInset, bounds.y + yInset, width, height, arc, arc);
        } finally {
            g.dispose();
        }
    }
}
