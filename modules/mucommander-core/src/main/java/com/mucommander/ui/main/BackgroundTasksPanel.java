/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Based on the trolCommander background progress feature by Oleg Trifonov and contributors.
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.main;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.FontMetrics;
import java.text.BreakIterator;
import java.util.Locale;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.UIManager;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;

import com.mucommander.job.FileJob;
import com.mucommander.job.FileJobState;
import com.mucommander.job.JobListener;
import com.mucommander.job.JobsManager;
import com.mucommander.translator.Translator;
import com.mucommander.text.SizeFormat;
import com.mucommander.ui.main.table.FileTableModel;
import com.mucommander.ui.theme.UiScale;

/** Lays out hidden file jobs from right to left and groups any that do not fit. */
final class BackgroundTasksPanel extends JPanel implements JobListener {
    private final int gap;
    private final Runnable requestStatusLayout;
    private final JButton menuButton = new JButton();
    private final Map<FileJob, BackgroundProgressIndicator> jobMeters = new LinkedHashMap<>();
    private final LinkedHashSet<BackgroundProgressIndicator> indicators = new LinkedHashSet<>();
    private List<BackgroundProgressIndicator> visibleJobs = List.of();
    private List<BackgroundProgressIndicator> overflowJobs = List.of();
    private JPopupMenu popup;
    private final Map<BackgroundProgressIndicator, JMenuItem> menuItems = new LinkedHashMap<>();

    BackgroundTasksPanel(int gap, Runnable requestStatusLayout) {
        this.gap = gap;
        this.requestStatusLayout = requestStatusLayout;
        setLayout(new BoxLayout(this, BoxLayout.X_AXIS));
        setOpaque(false);
        setVisible(false);

        menuButton.setContentAreaFilled(false);
        menuButton.setOpaque(false);
        int padding = UiScale.scale(2);
        menuButton.setBorder(BorderFactory.createEmptyBorder(padding, padding, padding, padding));
        menuButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        menuButton.addActionListener(event -> showJobsMenu());
    }

    @Override
    public void addNotify() {
        super.addNotify();
        JobsManager.getInstance().addJobListener(this);
        refreshJobs();
    }

    @Override
    public void removeNotify() {
        JobsManager.getInstance().removeJobListener(this);
        closeMenu();
        super.removeNotify();
    }

    @Override
    public void jobAdded(FileJob source) {
        refreshJobs();
    }

    @Override
    public void jobRemoved(FileJob source) {
        refreshJobs();
    }

    @Override
    public void jobProgress(FileJob source, boolean fullUpdate) {
        // JobsManager delivers progress notifications from its Swing timer.
        var meter = jobMeters.get(source);
        if (meter == null)
            return;
        if (!canRestore(source)) {
            refreshJobs();
            return;
        }

        meter.updateProgress(source);
        if (fullUpdate && popup != null && popup.isVisible()) {
            var item = menuItems.get(meter);
            if (item != null)
                item.setText(meter.getText());
        }
    }

    private void refreshJobs() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::refreshJobs);
            return;
        }

        var jobs = JobsManager.getInstance().getBackgroundJobs().stream()
                .filter(BackgroundTasksPanel::canRestore)
                .collect(Collectors.toList());
        jobMeters.entrySet().removeIf(entry -> {
            if (jobs.contains(entry.getKey()))
                return false;
            indicators.remove(entry.getValue());
            return true;
        });
        for (FileJob job : jobs) {
            jobMeters.computeIfAbsent(job, key -> {
                var meter = new BackgroundProgressIndicator(() -> restoreProgressDialog(key));
                meter.updateProgress(key);
                indicators.add(meter);
                applyStyle(meter);
                return meter;
            });
        }
        requestStatusLayout.run();
    }

    void watchFolderSizes(FileTableModel model, String labelKey) {
        var scan = new FolderScan(model, labelKey);
        model.setDirectoryScanListener(scan::refresh);
        scan.refresh();
    }

    private final class FolderScan {
        private final FileTableModel model;
        private final String labelKey;
        private final BackgroundProgressIndicator meter = new BackgroundProgressIndicator(this::showDetails);
        private final JPopupMenu details = new JPopupMenu();
        private final List<JMenuItem> rows = new ArrayList<>();
        private long batch;

        FolderScan(FileTableModel model, String labelKey) {
            this.model = model;
            this.labelKey = labelKey;
            var title = infoRow();
            title.setText(Translator.get("status_bar.scan_title"));
            title.setFont(title.getFont().deriveFont(Font.BOLD));
            details.add(title);
            details.addSeparator();
            var stop = new JMenuItem(Translator.get("stop"));
            stop.addActionListener(event -> model.cancelDirectoryScan(batch));
            details.add(stop);
        }

        void refresh() {
            var progress = model.getDirectoryScanProgress();
            if (progress == null || progress.id != batch)
                details.setVisible(false);
            if (progress == null) {
                if (indicators.remove(meter))
                    requestStatusLayout.run();
                return;
            }

            int total = progress.total;
            int percent = (int) (100L * progress.completed / total);
            String text = Translator.get(labelKey, progress.completed, total);
            String folders = Translator.get(labelKey + "_tooltip", progress.completed, total);
            String summary = Translator.get("status_bar.scan_summary", folders, percent / 100.0,
                    scanSize(progress.bytes), progress.seconds);
            FontMetrics metrics = meter.getFontMetrics(UIManager.getFont("ToolTip.font"));
            String folder = compactFolder(progress.folder, metrics, metrics.stringWidth(summary));
            String tooltip = "<html>" + escapeLines(summary + "\n" + folder) + "</html>";
            meter.setProgress(text, Translator.get(labelKey, total, total), tooltip, percent);
            if (details.isVisible()) {
                updateInfo(progress);
                // Keep Stop in place when a longer name adds lines above it.
                var size = details.getPreferredSize();
                if (!size.equals(details.getSize())) {
                    var location = details.getLocationOnScreen();
                    int bottom = location.y + details.getHeight();
                    details.setLocation(location.x, bottom - size.height);
                    details.pack();
                }
            }
            var item = menuItems.get(meter);
            if (item != null)
                item.setText(text);
            if (indicators.add(meter)) {
                applyStyle(meter);
                requestStatusLayout.run();
            }
        }

        private JMenuItem infoRow() {
            var row = new JMenuItem();
            row.putClientProperty("html.disable", Boolean.TRUE);
            row.setEnabled(false);
            return row;
        }

        private void updateInfo(FileTableModel.ScanProgress progress) {
            var font = details.getComponent(0).getFont().deriveFont(Font.PLAIN);
            String[] lines = scanDetails(progress, details.getFontMetrics(font)).split("\n");
            // Keep the native menu items and the Stop action intact while scanning.
            while (rows.size() < lines.length) {
                var row = infoRow();
                rows.add(row);
                details.insert(row, rows.size());
            }
            while (rows.size() > lines.length)
                details.remove(rows.remove(rows.size() - 1));
            for (int i = 0; i < lines.length; i++)
                rows.get(i).setText(lines[i]);
        }

        private void showDetails() {
            var progress = model.getDirectoryScanProgress();
            if (progress == null)
                return;
            batch = progress.id;
            updateInfo(progress);
            var anchor = meter.isShowing() ? meter : menuButton;
            details.show(anchor, 0, -details.getPreferredSize().height);
        }
    }

    private static String scanDetails(FileTableModel.ScanProgress scan, FontMetrics metrics) {
        String folder = Translator.get("status_bar.scan_folder", scan.folder);
        String elapsed = String.format(Locale.ROOT, "%02d:%02d:%02d",
                scan.seconds / 3600, scan.seconds / 60 % 60, scan.seconds % 60);
        return Translator.get("status_bar.scan_completed", scan.completed, scan.total,
                        (100L * scan.completed / scan.total) / 100.0)
                + "\n" + Translator.get("status_bar.scan_size", scanSize(scan.bytes))
                + "\n" + Translator.get("status_bar.scan_elapsed", elapsed)
                + "\n" + wrapFolder(folder, metrics, UiScale.scale(320));
    }

    private static String scanSize(long bytes) {
        int unit = SizeFormat.BYTE_UNIT;
        while (unit < SizeFormat.TERABYTE_UNIT && bytes >= SizeFormat.getUnitBytes(unit + 1))
            unit++;
        String value = unit == SizeFormat.BYTE_UNIT ? Long.toString(bytes)
                : String.format(Locale.getDefault(Locale.Category.FORMAT), "%.1f", (double) bytes / SizeFormat.getUnitBytes(unit));
        return value + " " + SizeFormat.getUnitString(unit, false);
    }

    // Keep the tooltip to two lines, even for names containing line breaks.
    static String compactFolder(String name, FontMetrics metrics, int width) {
        String text = name.replace('\n', ' ').replace('\r', ' ');
        if (metrics.stringWidth(text) <= width)
            return text;

        var breaks = BreakIterator.getCharacterInstance(Locale.ROOT);
        breaks.setText(text);
        var offsets = new ArrayList<Integer>();
        for (int i = breaks.first(); i != BreakIterator.DONE; i = breaks.next())
            offsets.add(i);

        String best = metrics.stringWidth("...") <= width ? "..." : "";
        int low = 2, high = offsets.size() - 2;
        while (low <= high) {
            int keep = (low + high) / 2;
            String candidate = text.substring(0, offsets.get((keep + 1) / 2)) + "..."
                    + text.substring(offsets.get(offsets.size() - 1 - keep / 2));
            if (metrics.stringWidth(candidate) <= width) {
                best = candidate;
                low = keep + 1;
            } else {
                high = keep - 1;
            }
        }
        return best;
    }

    // Keep the first line and the end of the name on the second line.
    static String wrapFolder(String name, FontMetrics metrics, int width) {
        String text = name.replace('\n', ' ').replace('\r', ' ');
        if (metrics.stringWidth(text) <= width)
            return text;

        var breaks = BreakIterator.getCharacterInstance(Locale.ROOT);
        breaks.setText(text);
        int split = breaks.first();
        for (int end = breaks.next(); end != BreakIterator.DONE; end = breaks.next()) {
            if (metrics.stringWidth(text.substring(0, end)) > width)
                break;
            split = end;
        }
        if (split == 0)
            return metrics.stringWidth("...") <= width ? "..." : "";

        String first = text.substring(0, split);
        String rest = text.substring(split);
        if (metrics.stringWidth(rest) <= width)
            return first + "\n" + rest;

        if (metrics.stringWidth("...") > width)
            return first;

        int start = breaks.last();
        for (int i = breaks.previous(); i > split; i = breaks.previous()) {
            if (metrics.stringWidth("..." + text.substring(i)) > width)
                break;
            start = i;
        }
        return first + "\n..." + text.substring(start);
    }

    static String escapeLines(String lines) {
        return lines.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
    }

    int getOverflowButtonWidth() {
        return indicators.isEmpty() ? 0 : menuWidth(indicators.size());
    }

    void fitToWidth(int width) {
        var ordered = new ArrayList<>(indicators);
        int count = ordered.size();
        int visible = 0;
        int meterWidth = 0;
        for (int i = 0; i < count; i++) {
            meterWidth += ordered.get(i).getPreferredSize().width;
            if (i > 0)
                meterWidth += gap;
            int remaining = count - i - 1;
            int totalWidth = meterWidth + (remaining > 0 ? gap + menuWidth(remaining) : 0);
            if (totalWidth <= width)
                visible = i + 1;
        }

        var nextVisible = List.copyOf(ordered.subList(0, visible));
        var nextOverflow = List.copyOf(ordered.subList(visible, count));
        if (nextVisible.equals(visibleJobs) && nextOverflow.equals(overflowJobs))
            return;

        if (!nextOverflow.equals(overflowJobs))
            closeMenu();
        visibleJobs = nextVisible;
        overflowJobs = nextOverflow;

        removeAll();
        if (!overflowJobs.isEmpty()) {
            menuButton.setText(menuLabel(overflowJobs.size()));
            add(menuButton);
        }
        for (int i = visibleJobs.size() - 1; i >= 0; i--) {
            if (getComponentCount() > 0)
                add(Box.createHorizontalStrut(gap));
            add(visibleJobs.get(i));
        }
        setVisible(count > 0);
    }

    void setMeterStyle(Font font, Color background, Color foreground) {
        setFont(font);
        setBackground(background);
        setForeground(foreground);
        applyStyle(menuButton);
        indicators.forEach(this::applyStyle);
    }

    private void applyStyle(JComponent component) {
        component.setFont(getFont());
        component.setBackground(getBackground());
        component.setForeground(getForeground());
        component.setAlignmentY(CENTER_ALIGNMENT);
    }

    private int menuWidth(int count) {
        var insets = menuButton.getInsets();
        return menuButton.getFontMetrics(menuButton.getFont()).stringWidth(menuLabel(count)) + insets.left + insets.right;
    }

    private static String menuLabel(int count) {
        return Translator.get("status_bar.background_tasks", count);
    }

    private void showJobsMenu() {
        if (overflowJobs.isEmpty() || popup != null && popup.isVisible())
            return;

        popup = new JPopupMenu();
        popup.getAccessibleContext().setAccessibleName(menuButton.getText());
        menuItems.clear();
        for (var meter : overflowJobs) {
            var item = new JMenuItem(meter.getText());
            item.addActionListener(event -> meter.activate());
            menuItems.put(meter, item);
            popup.add(item);
        }
        popup.show(menuButton, 0, -popup.getPreferredSize().height);
    }

    private void closeMenu() {
        if (popup != null) {
            popup.setVisible(false);
            popup = null;
        }
        menuItems.clear();
    }

    private static boolean canRestore(FileJob job) {
        return job.isRunInBackground() && job.getProgressDialog() != null && isActive(job);
    }

    private static boolean isActive(FileJob job) {
        var state = job.getState();
        return state != FileJobState.FINISHED && state != FileJobState.INTERRUPTED;
    }

    static void restoreProgressDialog(FileJob job) {
        if (canRestore(job)) {
            job.setRunInBackground(false);
            if (isActive(job))
                job.getProgressDialog().showDialog();
        }
    }
}
