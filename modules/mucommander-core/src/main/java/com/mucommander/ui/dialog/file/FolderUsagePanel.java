/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.dialog.file;

import com.mucommander.job.impl.PropertiesJob;
import com.mucommander.text.SizeFormat;
import com.mucommander.translator.Translator;
import com.mucommander.ui.theme.UiScale;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.plaf.basic.BasicHTML;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.text.NumberFormat;

/**
 * A compact view of the largest direct children, populated from the Properties scan.
 * Adapts the analyzer proposed by Abdallah Fahel in muCommander PR #1524.
 */
final class FolderUsagePanel extends JPanel {
    FolderUsagePanel() {
        super(new GridBagLayout());
        setBorder(BorderFactory.createTitledBorder(Translator.get("properties_dialog.usage")));
        showMessage("properties_dialog.calculating");
    }

    void showMessage(String key) {
        removeAll();
        add(new JLabel(Translator.get(key)));
        revalidate();
        repaint();
    }

    void showUsage(PropertiesJob.Summary summary) {
        if (summary.entries == 0) {
            showMessage(summary.unreadable == 0 ? "properties_dialog.usage_empty" : "properties_dialog.usage_unavailable");
            return;
        }

        removeAll();
        long displayedBytes = 0;
        int row = 0;
        for (PropertiesJob.Entry entry : summary.largest) {
            addRow(row++, entry.name, entry.bytes, summary.bytes);
            displayedBytes += entry.bytes;
        }
        long otherEntries = summary.entries - summary.largest.size();
        if (otherEntries > 0) {
            addRow(row, Translator.get("properties_dialog.usage_other", Long.toString(otherEntries)),
                    summary.bytes - displayedBytes, summary.bytes);
        }
        revalidate();
        repaint();
    }

    private void addRow(int row, String name, long bytes, long total) {
        JLabel title = new JLabel() {
            @Override
            public Dimension getPreferredSize() {
                Dimension preferred = super.getPreferredSize();
                return new Dimension(Math.min(preferred.width, UiScale.scale(155)), preferred.height);
            }
        };
        title.putClientProperty("html.disable", true);
        title.setText(name);
        title.setToolTipText(BasicHTML.isHTMLString(name) ? " " + name : name);

        double share = total == 0 ? 0 : (double) bytes / total;
        NumberFormat percentFormat = NumberFormat.getPercentInstance();
        percentFormat.setMaximumFractionDigits(1);
        String percent = percentFormat.format(share);
        JProgressBar bar = new JProgressBar(0, 1000);
        bar.setValue((int) Math.round(share * bar.getMaximum()));
        bar.getAccessibleContext().setAccessibleName(name + " " + percent);

        GridBagConstraints c = new GridBagConstraints();
        c.gridy = row;
        c.insets = new Insets(3, 0, 3, 8);
        c.anchor = GridBagConstraints.LINE_START;
        add(title, c);
        c.gridx = 1;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        add(bar, c);
        c.gridx = 2;
        c.weightx = 0;
        c.fill = GridBagConstraints.NONE;
        c.anchor = GridBagConstraints.LINE_END;
        add(new JLabel(percent), c);
        c.gridx = 3;
        add(new JLabel(SizeFormat.format(bytes, SizeFormat.DIGITS_MEDIUM | SizeFormat.UNIT_SHORT
                | SizeFormat.INCLUDE_SPACE)), c);
    }
}
