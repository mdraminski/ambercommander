/*
 * Modified for AmberCommander in 2026.
 *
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

package com.mucommander.ui.dialog.file;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.awt.event.WindowEvent;
import java.util.Arrays;
import java.util.Vector;

import javax.swing.ImageIcon;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;


import com.mucommander.commons.util.ui.button.ButtonChoicePanel;
import com.mucommander.commons.util.ui.dialog.FocusDialog;
import com.mucommander.commons.util.ui.helper.ScreenServices;
import com.mucommander.commons.util.ui.layout.YBoxPanel;
import com.mucommander.conf.MuConfigurations;
import com.mucommander.conf.MuPreference;
import com.mucommander.conf.MuPreferences;
import com.mucommander.job.FileJob;
import com.mucommander.job.FileJobListener;
import com.mucommander.job.FileJobState;
import com.mucommander.job.JobProgress;
import com.mucommander.job.JobListener;
import com.mucommander.job.JobsManager;
import com.mucommander.job.impl.CopyJob;
import com.mucommander.job.impl.DeleteJob;
import com.mucommander.job.impl.MoveJob;
import com.mucommander.job.impl.TransferFileJob;
import com.mucommander.text.DurationFormat;
import com.mucommander.text.SizeFormat;
import com.mucommander.translator.Translator;
import com.mucommander.ui.button.CollapseExpandButton;
import com.mucommander.ui.chooser.SizeChooser;
import com.mucommander.ui.icon.IconManager;
import com.mucommander.ui.main.MainFrame;
import com.mucommander.ui.main.StatusBar;
import com.mucommander.ui.theme.UiScale;

/**
 * This dialog informs the user of the progress made by a FileJob and allows to control it: pause/resume it, stop it,
 * limit transfer rate...
 *
 * @author Maxence Bernard
 */
public class ProgressDialog extends FocusDialog implements ActionListener, ItemListener, ChangeListener, FileJobListener, JobListener {
	
    private ProgressStatusLabel currentFileLabel;
    private JLabel totalTransferredLabel;

    private JProgressBar totalProgressBar;
    private JProgressBar currentFileProgressBar;

    private JLabel currentSpeedLabel;
    private JCheckBox limitSpeedCheckBox;
    private SizeChooser speedChooser;
    private JLabel elapsedTimeLabel;

    private SpeedGraph speedGraph;

    private CollapseExpandButton collapseExpandButton;
    private ButtonChoicePanel buttonsChoicePanel;
    private JButton pauseResumeButton;
    private JButton skipButton;
    private JButton stopButton;
    private JCheckBox closeWhenFinishedCheckBox;
    private JButton hideButton;

    private FileJob job;
    private TransferFileJob transferFileJob;


    // Button icons
    private final static String RESUME_ICON = "resume.png";
    private final static String PAUSE_ICON = "pause.png";
    private final static String SKIP_ICON = "skip.png";
    private final static String STOP_ICON = "stop.png";
    private final static String HIDE_ICON = "hide.png";
    private final static String CURRENT_SPEED_ICON = "speed.png";

    /** Height allocated to the 'speed graph' */
    private final static int SPEED_GRAPH_HEIGHT = 80;
    private static final int PROGRESS_DIALOG_DELAY_MS = 120;
    private static final int PROGRESS_DIALOG_WIDTH = 420;

    private Timer initialShowTimer;
    private int lastWidth;

    public ProgressDialog(MainFrame mainFrame, String title) {
        super(mainFrame.getJFrame(), title, mainFrame.getJFrame());

        constrainToUsableScreen();

        setResizable(true);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent event) {
                if (isShowing() && getWidth() != lastWidth) {
                    lastWidth = getWidth();
                    int logicalWidth = Math.round(lastWidth * 100f / UiScale.getConfiguredPercentage());
                    MuConfigurations.getPreferences().setVariable(MuPreference.PROGRESS_DIALOG_WIDTH,
                            Math.max(PROGRESS_DIALOG_WIDTH, logicalWidth));
                }
            }
        });
    }

    @Override
    public Dimension getPreferredSize() {
        int saved = MuConfigurations.getPreferences().getVariable(MuPreference.PROGRESS_DIALOG_WIDTH, PROGRESS_DIALOG_WIDTH);
        int width = isShowing() ? getWidth() : UiScale.scale(Math.max(saved, PROGRESS_DIALOG_WIDTH));
        return new Dimension(width, super.getPreferredSize().height);
    }

    @Override
    public void pack() {
        // Advanced changes the content height. Release the old minimum before collapsing.
        setNativeMinimumSize(null);
        super.pack();
        lastWidth = getWidth();
        int screenWidth = ScreenServices.getUsableScreenBounds(isShowing() ? this : getOwner()).width;
        setNativeMinimumSize(new Dimension(Math.min(UiScale.scale(PROGRESS_DIALOG_WIDTH), screenWidth), getHeight()));
    }

    /** Uses the full component height for the track and leaves room for the scaled percentage text. */
    private static final class TransferProgressBar extends JProgressBar {
        private static final Color FILL = new Color(0x235f9b);

        TransferProgressBar() {
            setStringPainted(true);
            setBorderPainted(false);
            setOpaque(false);
            setAlignmentX(LEFT_ALIGNMENT);
        }

        @Override
        public Dimension getPreferredSize() {
            var font = UIManager.getFont("Label.font");
            return new Dimension(UiScale.scale(160), getFontMetrics(font).getHeight() + UiScale.scale(8));
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            int width = getWidth();
            int height = getHeight();
            if (width < 2 || height < 2)
                return;

            Color background = getParent().getBackground();
            boolean dark = 0.2126 * background.getRed() + 0.7152 * background.getGreen()
                    + 0.0722 * background.getBlue() < 128;
            int fillWidth = (int) Math.round((width - 2) * getPercentComplete());
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setColor(dark ? new Color(0x6d7785) : new Color(0x8a95a4));
                g.drawRect(0, 0, width - 1, height - 1);
                g.setColor(dark ? new Color(0x30363f) : new Color(0xe4e9ef));
                g.fillRect(1, 1, width - 2, height - 2);
                g.setColor(FILL);
                g.fillRect(1, 1, fillWidth, height - 2);

                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setFont(UIManager.getFont("Label.font"));
                var metrics = g.getFontMetrics();
                String text = getString();
                int x = (width - metrics.stringWidth(text)) / 2;
                int y = (height - metrics.getHeight()) / 2 + metrics.getAscent();
                g.setColor(dark ? Color.WHITE : new Color(0x20262d));
                g.drawString(text, x, y);
                if (!dark && fillWidth > 0) {
                    g.clipRect(1, 1, fillWidth, height - 2);
                    g.setColor(Color.WHITE);
                    g.drawString(text, x, y);
                }
            } finally {
                g.dispose();
            }
        }
    }

    private void initUI() {
        Container contentPane = getContentPane();

        totalProgressBar = new TransferProgressBar();
        currentFileLabel = new ProgressStatusLabel();
        currentFileLabel.setStatus(job.getStatusString());
        currentFileLabel.setAlignmentX(LEFT_ALIGNMENT);
		
        YBoxPanel yPanel = new YBoxPanel() {
            @Override
            public Dimension getPreferredSize() {
                // Let the viewport determine the width, even for long translated status messages.
                return new Dimension(0, super.getPreferredSize().height);
            }
        };
        // 2 progress bars
        if (transferFileJob !=null) {
            yPanel.add(currentFileLabel);
            currentFileProgressBar = new TransferProgressBar();
            yPanel.add(currentFileProgressBar);
            yPanel.addSpace(10);
		
            totalTransferredLabel = new JLabel(Translator.get("progress_dialog.starting"));
            yPanel.add(totalTransferredLabel);
			
            yPanel.add(totalProgressBar);
        }
        // Single progress bar
        else {
            yPanel.add(currentFileLabel);
            yPanel.add(totalProgressBar);
        }

        yPanel.addSpace(10);
        elapsedTimeLabel = new JLabel(Translator.get("progress_dialog.elapsed_time")+": ");
        elapsedTimeLabel.setIcon(IconManager.getInterfaceIcon(IconManager.STATUS_BAR_ICON_SET, StatusBar.WAITING_ICON));
        yPanel.add(elapsedTimeLabel);

        if(transferFileJob!=null) {
            JPanel tempPanel = new JPanel(new BorderLayout());

            this.currentSpeedLabel = new JLabel();
            updateCurrentSpeedLabel("");
            currentSpeedLabel.setIcon(IconManager.getInterfaceIcon(IconManager.PROGRESS_ICON_SET, CURRENT_SPEED_ICON));
            tempPanel.add(currentSpeedLabel, BorderLayout.WEST);

            YBoxPanel advancedPanel = new YBoxPanel();

            this.speedGraph = new SpeedGraph();
            advancedPanel.add(speedGraph);

            advancedPanel.addSpace(5);

            JPanel tempPanel2 = new JPanel(new BorderLayout());
            this.limitSpeedCheckBox = new JCheckBox(Translator.get("progress_dialog.limit_speed")+":", false);
            limitSpeedCheckBox.addItemListener(this);

            tempPanel2.add(limitSpeedCheckBox, BorderLayout.WEST);

            speedChooser = new SizeChooser(true);
            speedChooser.setEnabled(false);
            speedChooser.addChangeListener(this);

            tempPanel2.add(speedChooser, BorderLayout.EAST);
            advancedPanel.add(tempPanel2);
            advancedPanel.addSpace(5);

            this.collapseExpandButton = new CollapseExpandButton(Translator.get("progress_dialog.advanced"), advancedPanel, true);
            collapseExpandButton.setExpandedState(MuConfigurations.getPreferences().getVariable(MuPreference.PROGRESS_DIALOG_EXPANDED,
                                                                                   MuPreferences.DEFAULT_PROGRESS_DIALOG_EXPANDED));
            tempPanel.add(collapseExpandButton, BorderLayout.EAST);

            yPanel.add(tempPanel);
            yPanel.addSpace(5);

            yPanel.add(advancedPanel);
        }

        closeWhenFinishedCheckBox = new JCheckBox(Translator.get("progress_dialog.close_when_finished"));
        closeWhenFinishedCheckBox.setSelected(MuConfigurations.getPreferences().getVariable(MuPreference.PROGRESS_DIALOG_CLOSE_WHEN_FINISHED,
                                                                               MuPreferences.DEFAULT_PROGRESS_DIALOG_CLOSE_WHEN_FINISHED));
        yPanel.add(closeWhenFinishedCheckBox);

        JScrollPane progressPane = new JScrollPane(yPanel, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        progressPane.setBorder(BorderFactory.createEmptyBorder());
        contentPane.add(progressPane, BorderLayout.CENTER);

        pauseResumeButton = createOperationButton("pause", PAUSE_ICON);

        if(transferFileJob!=null) {
            skipButton = createOperationButton("skip", SKIP_ICON);
        }

        stopButton = createOperationButton("stop", STOP_ICON);

        hideButton = createOperationButton("progress_dialog.hide", HIDE_ICON);

        var buttons = skipButton == null
                ? Arrays.asList(pauseResumeButton, stopButton, hideButton)
                : Arrays.asList(pauseResumeButton, skipButton, stopButton, hideButton);
        buttonsChoicePanel = new ButtonChoicePanel(buttons, 0, getRootPane());
        var buttonLayout = new GridBagLayout();
        buttonsChoicePanel.setLayout(buttonLayout);
        int gap = UiScale.scale(5);
        var position = new GridBagConstraints();
        position.gridy = 0;
        position.insets = new Insets(gap, gap, gap, gap);
        for (int i = 0; i < buttons.size(); i++) {
            JButton button = buttons.get(i);
            position.gridx = i;
            // Put the unused width before Stop so the last two buttons stay on the right.
            position.weightx = button == stopButton ? 1 : 0;
            position.anchor = GridBagConstraints.EAST;
            buttonLayout.setConstraints(button, position);
        }
        contentPane.add(buttonsChoicePanel, BorderLayout.SOUTH);

        // Cancel button receives initial focus
        setInitialFocusComponent(stopButton);

        // Enter triggers cancel button
        getRootPane().setDefaultButton(stopButton);
    }


    private JButton createOperationButton(String textKey, String iconName) {
        JButton button = new JButton(Translator.get(textKey));
        updateButtonIcon(button, IconManager.getInterfaceIcon(IconManager.PROGRESS_ICON_SET, iconName));
        button.addActionListener(this);
        return button;
    }

    private static void updateButtonIcon(JButton button, ImageIcon icon) {
        button.setIcon(icon);
        button.setDisabledIcon(IconManager.isVectorIcon(icon) ? icon : null);
    }

    public void start(FileJob job) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> start(job));
            return;
        }
        this.job = job;

        // Listen to job state changes
        job.addFileJobListener(this);

        if (job instanceof TransferFileJob)
            this.transferFileJob = (TransferFileJob)job;

        initUI();
        
		JobsManager.getInstance().addJob(job);
        JobsManager.getInstance().addJobListener(this);

        if (job.isRunInBackground()) {
            job.start();
            return;
        }

        // Quick file operations can finish before a native modal window is ready.
        if (closeWhenFinishedCheckBox.isSelected()
                && (job instanceof CopyJob || job instanceof MoveJob || job instanceof DeleteJob)) {
            initialShowTimer = new Timer(PROGRESS_DIALOG_DELAY_MS, event -> {
                if (job.getState() == FileJobState.RUNNING) {
                    initialShowTimer = null;
                    showDialog();
                }
            });
            initialShowTimer.setRepeats(false);
            job.start();
            initialShowTimer.start();
        } else {
            job.start();
            showDialog();
        }
    }


    /**
     * Stops repaint thread.
     */
    public void stop() {
        if (initialShowTimer != null) {
            initialShowTimer.stop();
            initialShowTimer = null;
        }
        JobsManager.getInstance().removeJobListener(this);
    }


    private void updateThroughputLimit() {
        transferFileJob.setThroughputLimit(limitSpeedCheckBox.isSelected()?speedChooser.getValue():-1);
    }

    private void updateCurrentSpeedLabel(String value) {
        currentSpeedLabel.setText(Translator.get("progress_dialog.current_speed")+": "+value);
    }


    ////////////////////////////////////
    // FileJobListener implementation //
    ////////////////////////////////////

    @Override
    public void jobStateChanged(FileJob source, FileJobState oldState, FileJobState newState) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> jobStateChanged(source, oldState, newState));
            return;
        }
        if (source.getState() != newState) {
            return;
        }

        switch (newState) {
        case INTERRUPTED:
            // Stop repaint thread and dispose dialog
            stop();
            dispose();
            break;

        case FINISHED:
            //  Dispose dialog only if 'Close when finished option' is selected
            if(closeWhenFinishedCheckBox.isSelected()) {
                // Stop repaint thread and dispose dialog
                stop();
                dispose();
            // If not, disable components to indicate that the job is finished and leave the dialog open
            }
            else {
                JobProgress progress = source.getJobProgress();
                progress.calcJobProgress(true);
                updateProgressLabel(progress);
                updateProgressUI(progress);
                stop();

                // Change 'Stop' button's label to 'Close'
                stopButton.setText(Translator.get("close"));
                updateButtonIcon(stopButton, IconManager.getSvgIcon(IconManager.COMMON_ICON_SET, "close.svg", 16));

                // Disable components
                pauseResumeButton.setEnabled(false);

                if(transferFileJob!=null) {
                    skipButton.setEnabled(false);
                    limitSpeedCheckBox.setEnabled(false);
                    speedChooser.setEnabled(false);
                }
            }
            break;

        case PAUSED:
            pauseResumeButton.setText(Translator.get("resume"));
            updateButtonIcon(pauseResumeButton, IconManager.getInterfaceIcon(IconManager.PROGRESS_ICON_SET, RESUME_ICON));

            // Update buttons mnemonics
            buttonsChoicePanel.updateMnemonics();
            
            if(transferFileJob!=null)
                updateCurrentSpeedLabel("N/A");
            break;

        case RUNNING:
            if (oldState == FileJobState.NOT_STARTED) {
                break;
            }
            if (initialShowTimer != null && !initialShowTimer.isRunning()) {
                initialShowTimer.start();
            }
            pauseResumeButton.setText(Translator.get("pause"));
            updateButtonIcon(pauseResumeButton, IconManager.getInterfaceIcon(IconManager.PROGRESS_ICON_SET, PAUSE_ICON));

            // Update buttons mnemonics
            buttonsChoicePanel.updateMnemonics();
            break;

        default:
        }
    }

    
    // Refresh current file label in a separate thread, more frequently than other components to give a sense
    // of speed when small files are being transferred.
    // This 'pull' approach allows to throttle the number label updates which have a cost VS updating the label
    // for each file being processed (job notifications) which can hog the CPU when lots of small files
    // are being transferred.
    private void updateProgressLabel(JobProgress progress) {
        currentFileLabel.setStatus(progress.getJobStatusString());
    }
    
    private void updateProgressUI(JobProgress progress) {
        if (progress.isTransferFileJob()) {
            currentFileProgressBar.setValue(progress.getFilePercentInt());
            currentFileProgressBar.setString(progress.getFileProgressText());

            // Update total transferred label
            totalTransferredLabel.setText(
               Translator.get("progress_dialog.transferred",
                              SizeFormat.format(progress.getBytesTotal(), SizeFormat.DIGITS_MEDIUM| SizeFormat.UNIT_LONG| SizeFormat.ROUND_TO_KB),
                              SizeFormat.format(progress.getTotalBps(), SizeFormat.UNIT_SPEED| SizeFormat.DIGITS_MEDIUM| SizeFormat.UNIT_SHORT| SizeFormat.ROUND_TO_KB))
            );
            
            // Add new immediate bytes per second speed sample to speed graph and label and repaint it
            // Skip this sample if job was paused and resumed, speed would not be accurate
            if (progress.getLastTime()>progress.getJobPauseStartDate()) {
                speedGraph.addSample(progress.getCurrentBps());
                updateCurrentSpeedLabel(SizeFormat.format(progress.getCurrentBps(), SizeFormat.UNIT_SPEED| SizeFormat.DIGITS_MEDIUM| SizeFormat.UNIT_SHORT));
            }
            
        }
        
        totalProgressBar.setValue(progress.getTotalPercentInt());
        totalProgressBar.setString(progress.getTotalProgressText());

        // Update elapsed time label
        elapsedTimeLabel.setText(Translator.get("progress_dialog.elapsed_time")+": "+DurationFormat.format(progress.getEffectiveJobTime()));
    	
    }
    
    /////////////////////////////
    // JobProgress listener    //
    /////////////////////////////
    

    @Override
	public void jobProgress(FileJob source, boolean fullUpdate) {
		if (job.equals(source)) {
			updateProgressLabel(source.getJobProgress());
			if (fullUpdate) {
				updateProgressUI(source.getJobProgress());
			}
		}
		
	}

    ///////////////////////////////////
    // ActionListener implementation //
    ///////////////////////////////////

    public void actionPerformed(ActionEvent e) {
        Object source = e.getSource();

        if (source==stopButton) {
        	FileJobState jobState = job.getState();
            // Case when 'Close when finished' isn't selected, stop button's action becomes 'Close'
            if(jobState == FileJobState.FINISHED || jobState == FileJobState.INTERRUPTED)
                dispose();
            else
                job.interrupt();
        }
        else if(source==skipButton) {
            transferFileJob.skipCurrentFile();
        }
        else if(source==pauseResumeButton) {
            // Pause/resume job
            job.setPaused(job.getState() != FileJobState.PAUSED);
        }
        else if(source==hideButton) {
            job.setRunInBackground(true);
            setVisible(false);
        }
    }


    /////////////////////////////////
    // ItemListener implementation //
    /////////////////////////////////

    public void itemStateChanged(ItemEvent e) {
        Object source = e.getSource();
        if(source==limitSpeedCheckBox) {
            boolean isEnabled = limitSpeedCheckBox.isSelected();
            speedChooser.setEnabled(isEnabled);
            updateThroughputLimit();
        }
    }


    ///////////////////////////////////
    // ChangeListener implementation //
    ///////////////////////////////////

    public void stateChanged(ChangeEvent e) {
        if(e.getSource()==speedChooser) {
            updateThroughputLimit();
        }
    }


    ///////////////////////////////////////
    // Overridden WindowListener methods // 
    ///////////////////////////////////////

    @Override
    public void windowClosed(WindowEvent e) {
        super.windowClosed(e);
        
        // Stop repaint thread if it isn't already
        stop();

        // Stop job if it isn't already
        FileJobState jobState = job.getState();
        if (jobState != FileJobState.FINISHED && jobState != FileJobState.INTERRUPTED)
            job.interrupt();

        // Remember 'advanced panel' expanded state
        if (collapseExpandButton != null)
        	MuConfigurations.getPreferences().setVariable(MuPreference.PROGRESS_DIALOG_EXPANDED, collapseExpandButton.getExpandedState());

        // Remember 'close window when finished' option state
        MuConfigurations.getPreferences().setVariable(MuPreference.PROGRESS_DIALOG_CLOSE_WHEN_FINISHED, closeWhenFinishedCheckBox.isSelected());        
    }


    /**
     * Transfer speed graph.
     */
    private class SpeedGraph extends JPanel {

        private final Color GRAPH_OUTLINE_COLOR = new Color(70, 70, 70);

        private final Color GRAPH_FILL_COLOR = new Color(215, 215, 215);

        private final Color BPS_LIMIT_COLOR = new Color(204, 0, 0);

        private static final int LINE_SPACING = 6;

        private static final int NB_SAMPLES_MAX = 320;

        private static final int STROKE_WIDTH = 1;

        private java.util.List<Long> samples = new Vector<Long>(NB_SAMPLES_MAX);

        private Stroke lineStroke = new BasicStroke(STROKE_WIDTH);


        @Override
        public Dimension getPreferredSize() {
            return new Dimension(0, UiScale.scale(SPEED_GRAPH_HEIGHT));
        }


        private void addSample(long bytesPerSecond) {
            synchronized(samples) {     // Ensures that paint() is not currently accessing the Vector
                // Capacity reached, remove first sample
                if(samples.size()==NB_SAMPLES_MAX)
                    samples.remove(0);

                // Add sample to the vector
                samples.add(bytesPerSecond);
            }

            repaint();
        }


        @Override
        public void paint(Graphics g) {
            Graphics2D g2d = (Graphics2D)g;

            // Enable antialiasing, looks way better
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int width = getWidth();
            int height = getHeight();

            // Fill the background with the panel's background color
            g.setColor(getBackground());
            g.fillRect(0, 0, width, height);

            g2d.setStroke(lineStroke);

            synchronized(samples) {     // Ensures that addSample() is not currently accessing the Vector
                // Number of collected sample
                int nbSamples = samples.size();
                // Number of displayable samples based on their spacing
                int nbDisplayableSamples = (width-2*STROKE_WIDTH)/LINE_SPACING;
                // Index of the first sample
                int firstSample = nbSamples>nbDisplayableSamples?nbSamples-nbDisplayableSamples:0;
                // Number of lines to be drawn
                int nbLines = Math.min(nbSamples, nbDisplayableSamples);

                // Calculate the maximum bytes per second of all the samples to be displayed
                long maxBps = 0;
                for(int i=firstSample; i<firstSample+nbLines; i++) {
                    long sample = samples.get(i);
                    if(sample>maxBps)
                        maxBps = sample;
                }

                // Y-scale projection ratio, leave some space on both sides of the graph
                float yRatio = maxBps/((float)height-2*STROKE_WIDTH);

                // Draw throughput limit as an horizontal line, only if there is a limit
                long bpsLimit = transferFileJob.getThroughputLimit();
                if(bpsLimit>0) {
                    g.setColor(BPS_LIMIT_COLOR);
                    int y = height-STROKE_WIDTH-(int)(bpsLimit/yRatio);
                    g.drawLine(0, y, width, y);
                }

                // Fill the graph
                g.setColor(GRAPH_FILL_COLOR);
                int x = STROKE_WIDTH;
                Polygon p = new Polygon();
                int sampleOffset = firstSample;
                for(int l=0; l<nbLines; l++) {
                    p.addPoint(x, height-STROKE_WIDTH-(int)((Long) samples.get(sampleOffset++) /yRatio));
                    x+=LINE_SPACING;
                }
                p.addPoint(x-LINE_SPACING, height-1);
                p.addPoint(0, height-1);
                g.fillPolygon(p);

                // Draw the graph outline in a darker color
                g.setColor(GRAPH_OUTLINE_COLOR);
                x = STROKE_WIDTH;
                sampleOffset = firstSample;
                for(int l=0; l<nbLines-1; l++) {
                    g.drawLine(x, height-STROKE_WIDTH-(int)((Long) samples.get(sampleOffset) /yRatio),
                              (x+=LINE_SPACING), height-STROKE_WIDTH-(int)((Long) samples.get(++sampleOffset) /yRatio));
                }

                // Draw an horizontal line at the bottom of the graph
                g.drawLine(0, height-1,
                        width-1, height-1);

                // Unsuccessful rendering test using curves
    //            GeneralPath gp = new GeneralPath();
    //            int x = STROKE_WIDTH;
    //            gp.moveTo(x, height-STROKE_WIDTH-(int)(((Long)samples.elementAt(sampleOffset++)).longValue()/yRatio));
    //            x += LINE_SPACING;
    //            for(int l=1; l<nbLines-2; l+=2) {
    //                gp.quadTo(
    //                    x, height-STROKE_WIDTH-(int)(((Long)samples.elementAt(sampleOffset)).longValue()/yRatio),
    //                    x+LINE_SPACING, height-STROKE_WIDTH-(int)(((Long)samples.elementAt(sampleOffset+1)).longValue()/yRatio)
    //                );
    //
    //                sampleOffset += 2;
    //                x += 2*LINE_SPACING;
    //
    //                g2d.draw(gp);
    //            }
            }
        }
    }


}
