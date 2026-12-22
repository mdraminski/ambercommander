/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Based on the trolCommander folder sizes feature by Oleg Trifonov and contributors.
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.main.table;

import java.awt.Color;

/** Relative size bands and their readable text colors on the current cell background. */
enum DirectorySizeColor {
    RED(0xD9363E),
    ORANGE(0xDC6800),
    YELLOW(0xCEA100),
    GREEN(0x238A45),
    ZERO(0x174684);

    private static final double MIN_CONTRAST = 4.5;
    private final Color base;

    DirectorySizeColor(int rgb) {
        base = new Color(rgb);
    }

    static DirectorySizeColor forSize(long bytes, long maximum) {
        if (bytes == 0) {
            return ZERO;
        }
        // Round thresholds up to the nearest byte without multiplying large sizes.
        if (bytes >= maximum - maximum / 4) {
            return RED;
        }
        if (bytes >= maximum - maximum / 2) {
            return ORANGE;
        }
        long quarter = maximum / 4 + (maximum % 4 == 0 ? 0 : 1);
        return bytes >= quarter ? YELLOW : GREEN;
    }

    Color against(Color background, Color gradientEnd) {
        if (background.getAlpha() != 255 || gradientEnd.getAlpha() != 255) {
            return null;
        }
        // The channel minima bound the darkest point of the gradient. Its brightest point
        // is at an endpoint because linear-light luminance is convex in sRGB.
        double darkest = luminance(new Color(Math.min(background.getRed(), gradientEnd.getRed()),
                Math.min(background.getGreen(), gradientEnd.getGreen()),
                Math.min(background.getBlue(), gradientEnd.getBlue())));
        double brightest = Math.max(luminance(background), luminance(gradientEnd));
        for (int step = 0; step <= 8; step++) {
            double amount = step / 10.0;
            Color dark = blend(base, 0, amount);
            if ((darkest + 0.05) / (luminance(dark) + 0.05) >= MIN_CONTRAST) {
                return dark;
            }
            Color light = blend(base, 255, amount);
            if ((luminance(light) + 0.05) / (brightest + 0.05) >= MIN_CONTRAST) {
                return light;
            }
        }
        return null;
    }

    private static Color blend(Color color, int target, double amount) {
        return new Color(blend(color.getRed(), target, amount), blend(color.getGreen(), target, amount),
                blend(color.getBlue(), target, amount));
    }

    private static int blend(int channel, int target, double amount) {
        return (int) Math.round(channel + (target - channel) * amount);
    }

    private static double luminance(Color color) {
        return 0.2126 * linear(color.getRed()) + 0.7152 * linear(color.getGreen())
                + 0.0722 * linear(color.getBlue());
    }

    private static double linear(int channel) {
        double value = channel / 255.0;
        return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }
}
