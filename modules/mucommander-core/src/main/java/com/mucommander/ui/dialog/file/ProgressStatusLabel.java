/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.dialog.file;

import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Insets;
import java.util.Objects;

import javax.swing.JLabel;

/** Keep the operation and the filename suffix visible without stretching the progress bars. */
final class ProgressStatusLabel extends JLabel {
    private String status = "";

    void setStatus(String value) {
        String next = Objects.toString(value, "");
        if (!status.equals(next)) {
            status = next;
            updateText();
        }
    }

    @Override
    public void setBounds(int x, int y, int width, int height) {
        boolean changed = width != getWidth();
        super.setBounds(x, y, width, height);
        if (changed)
            updateText();
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(0, getPreferredSize().height);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
    }

    private void updateText() {
        Insets insets = getInsets();
        int available = getWidth() - insets.left - insets.right;
        String text = available > 0 ? fit(status, getFontMetrics(getFont()), available) : status;
        setText(text);
        setToolTipText(text.equals(status) ? null : status);
    }

    private static String fit(String text, FontMetrics metrics, int width) {
        if (metrics.stringWidth(text) <= width)
            return text;

        int low = 0;
        int high = text.codePointCount(0, text.length()) - 1;
        String best = "…";
        while (low <= high) {
            int keep = (low + high) >>> 1;
            int start = text.offsetByCodePoints(0, (keep + 1) / 2);
            int end = text.offsetByCodePoints(text.length(), -(keep / 2));
            String candidate = text.substring(0, start) + "…" + text.substring(end);
            if (metrics.stringWidth(candidate) <= width) {
                best = candidate;
                low = keep + 1;
            } else {
                high = keep - 1;
            }
        }
        return best;
    }
}
