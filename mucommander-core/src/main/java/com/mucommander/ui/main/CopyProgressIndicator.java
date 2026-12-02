package com.mucommander.ui.main;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.AbstractAction;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import com.mucommander.job.impl.CopyJob;
import com.mucommander.translator.Translator;

/** Progress of the copy running in the background for this window. */
final class CopyProgressIndicator extends StatusBar.MeterLabel {
    private static final Color PROGRESS_BLUE = new Color(0x2d7dcc);

    private CopyJob job;
    private int percent;

    CopyProgressIndicator() {
        setVisible(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText(Translator.get("status_bar.show_copy_progress"));
        setFocusable(true);
        getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "restore");
        getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "restore");
        getActionMap().put("restore", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                restoreProgressDialog();
            }
        });
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                if (SwingUtilities.isLeftMouseButton(event))
                    restoreProgressDialog();
            }
        });
    }

    CopyJob getJob() {
        return job;
    }

    void setJob(CopyJob job) {
        this.job = job;
        if (job != null)
            updateProgress();
        setVisible(job != null);
    }

    void updateProgress() {
        percent = Math.max(0, Math.min(100, job.getJobProgress().getTotalPercentInt()));
        int total = job.getNbFiles();
        String text = Translator.get("status_bar.copy_progress_percent", percent / 100.0);
        String details = total > 0
                ? Translator.get("status_bar.copy_progress", Math.min(total, job.getCurrentFileIndex() + 1), total, percent / 100.0)
                : Translator.get("status_bar.show_copy_progress");
        if (!text.equals(getText()))
            setText(text);
        if (!details.equals(getToolTipText()))
            setToolTipText(details);
    }

    private void restoreProgressDialog() {
        if (job != null && job.isRunInBackground())
            JobsPopupButton.restoreProgressDialog(job);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        paintMeter(graphics, percent / 100.0, PROGRESS_BLUE);
    }
}
