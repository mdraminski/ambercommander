/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Based on the trolCommander background progress feature by Oleg Trifonov and contributors.
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.main;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.AbstractAction;
import javax.swing.KeyStroke;

import com.mucommander.core.desktop.DesktopManager;
import com.mucommander.job.FileJob;
import com.mucommander.job.JobProgress;
import com.mucommander.job.impl.CopyJob;
import com.mucommander.job.impl.DeleteJob;
import com.mucommander.translator.Translator;

/** One clickable progress meter for a background task. */
final class BackgroundProgressIndicator extends StatusBar.MeterLabel {
    private static final Color PROGRESS_BLUE = new Color(0x2d7dcc);

    private final Runnable action;
    private String fullProgressText;
    private int percent;

    BackgroundProgressIndicator(Runnable action) {
        this.action = action;
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setFocusable(true);
        getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "restore");
        getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "restore");
        getActionMap().put("restore", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                activate();
            }
        });
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                if (DesktopManager.isLeftMouseButton(event))
                    activate();
            }
        });
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension size = super.getPreferredSize();
        if (fullProgressText != null && getFont() != null) {
            var insets = getInsets();
            int width = getFontMetrics(getFont()).stringWidth(fullProgressText) + insets.left + insets.right;
            size.width = Math.max(size.width, width);
        }
        return size;
    }

    @Override
    public Dimension getMaximumSize() {
        return getPreferredSize();
    }

    void updateProgress(FileJob job) {
        JobProgress progress = job.getJobProgress();
        int value = getPercent(progress);
        String text = summary(job, value);
        if (fullProgressText == null)
            fullProgressText = summary(job, 100);
        setProgress(text, fullProgressText, details(job, value, text), value);
    }

    void setProgress(String text, String widest, String details, int value) {
        fullProgressText = widest;
        if (percent != value) {
            percent = value;
            repaint();
        }
        if (!text.equals(getText()))
            setText(text);
        if (!details.equals(getToolTipText()))
            setToolTipText(details);
    }

    private static String summary(FileJob job, int percent) {
        if (job.isFinalizing()) {
            return Translator.get("progress_dialog.finalizing");
        }
        double fraction = percent / 100.0;
        if (isCopy(job))
            return Translator.get("status_bar.copy_progress_percent", fraction);

        return Translator.get("status_bar.background_progress", title(job), fraction);
    }

    private static String details(FileJob job, int percent, String summary) {
        if (job.isFinalizing()) {
            return summary;
        }
        String status = job.getJobProgress().getJobStatusString();
        if (job instanceof com.mucommander.job.impl.FileJob) {
            var fileJob = (com.mucommander.job.impl.FileJob) job;
            int total = fileJob.getNbFiles();
            int current = Math.min(total, fileJob.getCurrentFileIndex() + 1);
            if (total > 0 && current > 0) {
                if (isCopy(job))
                    return Translator.get("status_bar.copy_progress", current, total, percent / 100.0);
                return Translator.get("status_bar.background_progress_details",
                        status == null || status.isBlank() ? title(job) : status, current, total, percent / 100.0);
            }
        }
        return status == null || status.isBlank() ? summary
                : Translator.get("status_bar.background_progress", status, percent / 100.0);
    }

    private static int getPercent(JobProgress progress) {
        int value = progress.getTotalPercentInt();
        return Math.max(0, Math.min(100, value));
    }

    private static String title(FileJob job) {
        return job instanceof DeleteJob ? Translator.get("status_bar.deleting_items") : job.getProgressDialog().getTitle();
    }

    private static boolean isCopy(FileJob job) {
        return job instanceof CopyJob && ((CopyJob) job).getTransferMode() == CopyJob.TransferMode.COPY;
    }

    void activate() {
        action.run();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        paintMeter(graphics, percent / 100.0, PROGRESS_BLUE);
    }
}
