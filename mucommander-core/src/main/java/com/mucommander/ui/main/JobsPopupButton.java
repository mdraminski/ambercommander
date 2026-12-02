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

import java.awt.Insets;

import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;

import com.mucommander.commons.util.ui.button.RolloverButtonAdapter;
import com.mucommander.job.FileJob;
import com.mucommander.job.JobListener;
import com.mucommander.job.JobsManager;
import com.mucommander.job.impl.CopyJob;
import com.mucommander.ui.button.PopupButton;
import com.mucommander.ui.icon.IconManager;

/**
 * Shows the copy meter for this window and a popup for the other background jobs.
 * When the button is clicked, a popup menu is displayed, showing the operations that are currently running
 * int the background. Clicking on a job displays its progress dialog and removes it from the list of jobs
 * that are running in the background (the job switches to blocking mode).
 * Note that this button will only be functional when there are jobs running in the background. 
 *
 * @author Arik Hadas
 */
class JobsPopupButton extends PopupButton implements JobListener {
    private final MainFrame mainFrame;
    private final CopyProgressIndicator copyProgress;

    /** Holds a reference to the RolloverButtonAdapter instance so that it doesn't get garbage-collected */
    private RolloverButtonAdapter rolloverButtonAdapter;

    JobsPopupButton(MainFrame mainFrame, CopyProgressIndicator copyProgress) {
        this.mainFrame = mainFrame;
        this.copyProgress = copyProgress;
        setContentAreaFilled(false);
        setIcon(IconManager.getInterfaceIcon(IconManager.STATUS_BAR_ICON_SET, "waiting.png"));

        // Rollover-enable the button and hold a reference to the RolloverButtonAdapter instance so that it doesn't
        // get garbage-collected
        rolloverButtonAdapter = new RolloverButtonAdapter();
        RolloverButtonAdapter.setButtonDecoration(this);
        addMouseListener(rolloverButtonAdapter);

        setVisible(false);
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
        super.removeNotify();
    }

    @Override
    public Insets getInsets() {
        return new Insets(2, 2, 2, 2);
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
        if (source == copyProgress.getJob())
            copyProgress.updateProgress();
    }

    private void refreshJobs() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::refreshJobs);
            return;
        }

        var jobs = JobsManager.getInstance().getBackgroundJobs();
        var copy = jobs.stream()
                .filter(CopyJob.class::isInstance)
                .map(CopyJob.class::cast)
                .filter(job -> job.getTransferMode() == CopyJob.TransferMode.COPY
                        && job.getProgressDialog() != null
                        && job.getProgressDialog().getOwner() == mainFrame.getJFrame())
                .findFirst()
                .orElse(null);
        copyProgress.setJob(copy);
        setVisible(jobs.stream().anyMatch(job -> job != copy));
        if (!isVisible() && isPopupMenuVisible())
            popupMenu.setVisible(false);
    }

    static void restoreProgressDialog(FileJob job) {
        job.setRunInBackground(false);
        job.getProgressDialog().showDialog();
    }

    @Override
    public JPopupMenu getPopupMenu() {
        JPopupMenu popupMenu = new JPopupMenu();

        JobsManager jobsManager = JobsManager.getInstance();
        for (FileJob job : jobsManager.getBackgroundJobs()) {
            if (job == copyProgress.getJob())
                continue;

            JMenuItem jobItem = new JMenuItem();

            jobItem.setText(String.format("%s (%s%%)",
                    job.getProgressDialog().getTitle(),
                    job.getJobProgress().getTotalPercentInt()));

            jobItem.addActionListener(e -> restoreProgressDialog(job));

            jobsManager.addJobListener(new JobListener() {
                @Override
                public void jobProgress(FileJob source, boolean fullUpdate) {
                    if (source == job) {
                        jobItem.setText(String.format("%s (%s%%)",
                                job.getProgressDialog().getTitle(),
                                job.getJobProgress().getTotalPercentInt()));
                    }
                }
            });

            popupMenu.add(jobItem);
        }

        return popupMenu;
    }

}
