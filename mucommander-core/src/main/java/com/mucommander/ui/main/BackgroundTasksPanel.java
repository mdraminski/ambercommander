/*
 * This file is part of muCommander, http://www.mucommander.com
 *
 * muCommander is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * muCommander is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.mucommander.ui.main;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;

import com.mucommander.job.FileJob;
import com.mucommander.job.FileJobState;
import com.mucommander.job.JobListener;
import com.mucommander.job.JobsManager;
import com.mucommander.translator.Translator;
import com.mucommander.ui.theme.UiScale;

/** Lays out hidden file jobs from right to left and groups any that do not fit. */
final class BackgroundTasksPanel extends JPanel implements JobListener {
    private final int gap;
    private final Runnable requestStatusLayout;
    private final JButton menuButton = new JButton();
    private final Map<FileJob, BackgroundProgressIndicator> indicators = new LinkedHashMap<>();
    private List<FileJob> visibleJobs = List.of();
    private List<FileJob> overflowJobs = List.of();
    private JPopupMenu popup;
    private final Map<FileJob, JMenuItem> menuItems = new LinkedHashMap<>();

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
        var meter = indicators.get(source);
        if (meter == null)
            return;
        if (!canRestore(source)) {
            refreshJobs();
            return;
        }

        meter.updateProgress();
        if (fullUpdate && popup != null && popup.isVisible()) {
            var item = menuItems.get(source);
            if (item != null)
                item.setText(BackgroundProgressIndicator.summary(source));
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
        indicators.keySet().retainAll(jobs);
        for (FileJob job : jobs) {
            indicators.computeIfAbsent(job, key -> {
                var meter = new BackgroundProgressIndicator(key);
                applyStyle(meter);
                return meter;
            });
        }
        requestStatusLayout.run();
    }

    int getOverflowButtonWidth() {
        return indicators.isEmpty() ? 0 : menuWidth(indicators.size());
    }

    void fitToWidth(int width) {
        var ordered = new ArrayList<>(indicators.keySet());
        int count = ordered.size();
        int visible = 0;
        int meterWidth = 0;
        for (int i = 0; i < count; i++) {
            meterWidth += indicators.get(ordered.get(i)).getPreferredSize().width;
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
            add(indicators.get(visibleJobs.get(i)));
        }
        setVisible(count > 0);
    }

    void setMeterStyle(Font font, Color background, Color foreground) {
        setFont(font);
        setBackground(background);
        setForeground(foreground);
        applyStyle(menuButton);
        indicators.values().forEach(this::applyStyle);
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
        for (FileJob job : overflowJobs) {
            var item = new JMenuItem(BackgroundProgressIndicator.summary(job));
            item.addActionListener(event -> restoreProgressDialog(job));
            menuItems.put(job, item);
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
