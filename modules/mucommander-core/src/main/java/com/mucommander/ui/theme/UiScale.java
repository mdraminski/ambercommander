/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.theme;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.Insets;
import java.util.HashMap;
import java.util.List;

import javax.swing.UIDefaults;
import javax.swing.plaf.DimensionUIResource;
import javax.swing.plaf.FontUIResource;
import javax.swing.plaf.InsetsUIResource;

import com.mucommander.conf.MuConfigurations;
import com.mucommander.conf.MuPreference;
import com.mucommander.conf.MuPreferences;

/** Logical text and control scale, independent of display density and application icon sizes. */
public final class UiScale {
    public static final int MIN_PERCENTAGE = 90;
    public static final int MAX_PERCENTAGE = 200;
    private static final String FLATLAF_SCALE_PROPERTY = "flatlaf.uiScale";
    private static final String originalFlatLafScale = System.getProperty(FLATLAF_SCALE_PROPERTY);
    private static volatile float factor = 1;

    private UiScale() {}

    public static int getConfiguredPercentage() {
        int value = MuConfigurations.getPreferences().getVariable(MuPreference.UI_SCALE, MuPreferences.DEFAULT_UI_SCALE);
        return isValidPercentage(value) ? value : MuPreferences.DEFAULT_UI_SCALE;
    }

    public static boolean isValidPercentage(int value) {
        return value >= MIN_PERCENTAGE && value <= MAX_PERCENTAGE;
    }

    public static boolean initialize() {
        float configuredFactor = getConfiguredPercentage() / 100f;
        if (factor == configuredFactor) {
            return false;
        }
        factor = configuredFactor;
        if (factor != 1) {
            System.setProperty(FLATLAF_SCALE_PROPERTY, Float.toString(factor));
        } else if (originalFlatLafScale != null) {
            System.setProperty(FLATLAF_SCALE_PROPERTY, originalFlatLafScale);
        } else {
            System.clearProperty(FLATLAF_SCALE_PROPERTY);
        }
        return true;
    }

    public static int scale(int value) {
        return Math.round(value * factor);
    }

    public static boolean isScaled() {
        return factor != 1;
    }

    public static Dimension scale(Dimension value) {
        return new Dimension(scale(value.width), scale(value.height));
    }

    public static Font scale(Font font) {
        return factor == 1 ? font : font.deriveFont(font.getSize2D() * factor);
    }

    public static boolean scaleSwingDefaults(UIDefaults defaults) {
        if (factor == 1 || defaults.getBoolean("AmberCommander.uiScaleInstalled"))
            return false;
        // FlatLaf scales its own defaults. This method supplies the scale for other Swing delegates.
        var scaled = new HashMap<Object, Object>();
        for (Object key : defaults.keySet().toArray()) {
            String name = key.toString();
            if (name.endsWith(".font") || name.endsWith("Font")) {
                Font font = defaults.getFont(key);
                if (font != null)
                    scaled.put(key, new FontUIResource(scale(font)));
            } else if (name.endsWith(".margin") || name.endsWith(".contentMargins")
                    || name.endsWith("Insets")) {
                Insets insets = defaults.getInsets(key);
                if (insets != null)
                    scaled.put(key, new InsetsUIResource(scale(insets.top), scale(insets.left),
                            scale(insets.bottom), scale(insets.right)));
            } else if (name.endsWith(".minimumSize") || name.endsWith(".preferredSize")
                    || name.endsWith(".thumbSize") || name.endsWith(".buttonSize")) {
                Dimension size = defaults.getDimension(key);
                if (size != null)
                    scaled.put(key, new DimensionUIResource(scale(size.width), scale(size.height)));
            }
        }
        for (String key : List.of("ScrollBar.width", "SplitPane.dividerSize", "Tree.rowHeight", "Table.rowHeight",
                "TabbedPane.tabRunOverlay", "ProgressBar.cellLength", "ProgressBar.cellSpacing")) {
            int size = defaults.getInt(key);
            if (size > 0)
                scaled.put(key, scale(size));
        }
        scaled.forEach(defaults::put);
        defaults.put("AmberCommander.uiScaleInstalled", true);
        return true;
    }
}
