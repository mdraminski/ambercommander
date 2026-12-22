/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.main.table;

import java.awt.Color;
import java.awt.Dimension;
import com.mucommander.ui.theme.UiScale;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import javax.swing.JSlider;
import javax.swing.UIManager;
import javax.swing.plaf.basic.BasicSliderUI;

import com.formdev.flatlaf.util.ColorFunctions;

/** Thumbnail size control with a track that contrasts against the visible header background. */
final class ThumbnailSizeSlider extends JSlider {
    ThumbnailSizeSlider(int size) {
        super(ThumbnailGrid.MIN_TILE_SIZE, ThumbnailGrid.MAX_TILE_SIZE, size);
        setOpaque(false);
    }

    @Override
    public void updateUI() {
        setUI(new BasicSliderUI(this) {
            @Override
            protected Dimension getThumbSize() {
                int size = UiScale.scale(14);
                return new Dimension(size, size);
            }

            @Override
            public void paintTrack(Graphics graphics) {
                var g = (Graphics2D) graphics.create();
                try {
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    Color background = headerBackground();
                    int min = xPositionForValue(slider.getMinimum());
                    int max = xPositionForValue(slider.getMaximum());
                    int current = thumbRect.x + thumbRect.width / 2;
                    int height = UiScale.scale(4);
                    int y = trackRect.y + (trackRect.height - height) / 2;
                    g.setColor(ColorFunctions.mix(contrastWith(background), background, 0.72f));
                    g.fillRoundRect(Math.min(min, max), y, Math.abs(min - max) + 1, height, height, height);
                    g.setColor(thumbColor(background));
                    g.fillRoundRect(Math.min(min, current), y, Math.abs(min - current) + 1, height, height, height);
                } finally {
                    g.dispose();
                }
            }

            @Override
            public void paintThumb(Graphics graphics) {
                var g = (Graphics2D) graphics.create();
                try {
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    Color background = headerBackground();
                    g.setColor(background);
                    g.fillOval(thumbRect.x, thumbRect.y, thumbRect.width, thumbRect.height);
                    g.setColor(thumbColor(background));
                    g.fillOval(thumbRect.x + 1, thumbRect.y + 1, thumbRect.width - 2, thumbRect.height - 2);
                } finally {
                    g.dispose();
                }
            }
        });
    }

    private Color headerBackground() {
        return getParent() == null ? getBackground() : getParent().getBackground();
    }

    private static Color contrastWith(Color background) {
        return ColorFunctions.luma(background) >= 0.179f ? Color.BLACK : Color.WHITE;
    }

    private static Color thumbColor(Color background) {
        Color accent = UIManager.getColor("AmberCommander.iconRolloverForeground");
        if (accent != null) {
            double first = ColorFunctions.luma(accent) + 0.05;
            double second = ColorFunctions.luma(background) + 0.05;
            if (Math.max(first, second) >= 3 * Math.min(first, second))
                return accent;
        }
        return contrastWith(background);
    }
}
