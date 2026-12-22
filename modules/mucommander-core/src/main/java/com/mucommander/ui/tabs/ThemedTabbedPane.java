/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.tabs;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;

import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JTabbedPane;
import javax.swing.UIManager;

import com.mucommander.ui.icon.IconManager;

/** Applies Amber Dark's tab styling to the selected look and feel. */
public class ThemedTabbedPane extends JTabbedPane {
    private final JLabel iconPaintSource = new JLabel();

    public ThemedTabbedPane() {
        super();
    }

    public ThemedTabbedPane(int tabPlacement) {
        super(tabPlacement);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Color background = UIManager.getColor("AmberCommander.aquaTabBackground");
        if (background != null) {
            paintAquaTabStrip(graphics, background);
        }
        super.paintComponent(graphics);
    }

    @Override
    public Color getBackgroundAt(int index) {
        Color background = super.getBackgroundAt(index);
        if (index == getSelectedIndex()) {
            Color selected = UIManager.getColor("AmberCommander.motifSelectedTabBackground");
            if (selected != null) {
                return selected;
            }
        }
        return background;
    }

    @Override
    public Icon getIconAt(int index) {
        Icon icon = super.getIconAt(index);
        Color foreground = UIManager.getColor("AmberCommander.aquaSelectedTabForeground");
        if (foreground == null || index != getSelectedIndex() || !IconManager.isVectorIcon(icon)) {
            return icon;
        }
        // Aqua keeps a light selected segment even when the surrounding tabs are dark.
        return new Icon() {
            @Override
            public int getIconWidth() {
                return icon.getIconWidth();
            }

            @Override
            public int getIconHeight() {
                return icon.getIconHeight();
            }

            @Override
            public void paintIcon(Component component, Graphics graphics, int x, int y) {
                iconPaintSource.setEnabled(isEnabled() && isEnabledAt(index));
                iconPaintSource.setForeground(foreground);
                icon.paintIcon(iconPaintSource, graphics, x, y);
            }
        };
    }

    private void paintAquaTabStrip(Graphics graphics, Color background) {
        List<Rectangle> visibleTabs = new ArrayList<>();
        Rectangle strip = null;
        for (int i = 0; i < getTabCount(); i++) {
            Rectangle tab = getBoundsAt(i);
            if (tab != null && tab.width >= 4 && tab.height >= 4) {
                visibleTabs.add(tab);
                strip = strip == null ? new Rectangle(tab) : strip.union(tab);
            }
        }
        if (strip == null || !graphics.hitClip(strip.x, strip.y, strip.width, strip.height)) {
            return;
        }

        boolean horizontal = getTabPlacement() == TOP || getTabPlacement() == BOTTOM;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(background);
            g.fillRoundRect(strip.x, strip.y, strip.width, strip.height, 9, 9);
            g.setColor(UIManager.getColor("AmberCommander.aquaTabOutline"));
            g.drawRoundRect(strip.x, strip.y, strip.width - 1, strip.height - 1, 9, 9);
            for (Rectangle tab : visibleTabs) {
                if (horizontal && tab.x > strip.x) {
                    g.drawLine(tab.x, strip.y + 4, tab.x, strip.y + strip.height - 5);
                } else if (!horizontal && tab.y > strip.y) {
                    g.drawLine(strip.x + 4, tab.y, strip.x + strip.width - 5, tab.y);
                }
            }
        } finally {
            g.dispose();
        }
    }
}
