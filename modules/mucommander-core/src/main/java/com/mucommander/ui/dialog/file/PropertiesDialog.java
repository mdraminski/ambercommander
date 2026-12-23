/*
 * Modified for AmberCommander in 2026. Original author: Maxence Bernard.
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

import com.mucommander.commons.file.AbstractFile;
import com.mucommander.commons.file.protocol.local.LocalFile;
import com.mucommander.commons.file.util.FileSet;
import com.mucommander.commons.util.ui.dialog.DialogToolkit;
import com.mucommander.commons.util.ui.dialog.FocusDialog;
import com.mucommander.ui.dialog.AquaDialogControls;
import com.mucommander.commons.util.ui.layout.XAlignedComponentPanel;
import com.mucommander.commons.util.ui.layout.YBoxPanel;
import com.mucommander.commons.util.ui.helper.ScreenServices;
import com.mucommander.core.desktop.DesktopManager;
import com.mucommander.desktop.ActionType;
import com.mucommander.job.impl.PropertiesJob;
import com.mucommander.text.SizeFormat;
import com.mucommander.translator.Translator;
import com.mucommander.ui.action.ActionProperties;
import com.mucommander.ui.icon.FileIcons;
import com.mucommander.ui.icon.IconManager;
import com.mucommander.ui.icon.SpinningDial;
import com.mucommander.ui.main.MainFrame;
import com.mucommander.ui.text.FileLabel;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingWorker;
import javax.swing.text.JTextComponent;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;

/** Properties and optional inspection sections for the selected items. */
public class PropertiesDialog extends FocusDialog {
    private static final Dimension ICON_DIMENSION = new Dimension(64, 64);

    private final JLabel counterLabel = new JLabel();
    private final JLabel sizeLabel = new JLabel(Translator.get("properties_dialog.calculating"));
    private final JLabel scanWarning = new JLabel();
    private final SpinningDial dial = new SpinningDial();
    private final JButton okCancelButton = new JButton(Translator.get("cancel"));
    private final FolderUsagePanel usagePanel;
    private final JScrollPane content;
    private final FilePermissionsPanel permissionsPanel;
    private final SwingWorker<PropertiesJob.Summary, PropertiesJob.Summary> scan;

    public PropertiesDialog(MainFrame mainFrame, FileSet files) {
        super(mainFrame.getJFrame(),
                files.size() > 1 ? ActionProperties.getActionLabel(ActionType.ShowFileProperties)
                        : Translator.get("properties_dialog.file_properties", files.elementAt(0).getName()),
                mainFrame.getJFrame());

        List<AbstractFile> selection = new ArrayList<>(files.size());
        for (int i = 0; i < files.size(); i++) {
            selection.add(files.elementAt(i));
        }
        AbstractFile singleFile = selection.size() == 1 ? selection.get(0) : null;
        boolean analyzeFolder = singleFile != null && singleFile.isDirectory() && !singleFile.isSymlink();

        JPanel summary = new JPanel(new BorderLayout(8, 0));
        JLabel icon = new JLabel(getFileIcon(singleFile));
        icon.setVerticalAlignment(JLabel.TOP);
        summary.add(icon, BorderLayout.WEST);
        XAlignedComponentPanel fields = new XAlignedComponentPanel(10);
        if (singleFile == null || analyzeFolder) {
            counterLabel.setText(Translator.get("properties_dialog.calculating"));
            // Measure localized scan values at the current UI scale before the first pack.
            reserveWidth(counterLabel, formatCounts(8_888_888, 888_888));
            reserveWidth(sizeLabel, formatSize(888_888_888_888_888L));
            fields.addRow(Translator.get("properties_dialog.contents") + ":", counterLabel, 6);
        }
        fields.addRow(Translator.get("location") + ":", new FileLabel(files.getBaseFolder(), true), 6);
        JPanel size = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
        size.add(sizeLabel);
        size.add(new JLabel(dial));
        fields.addRow(Translator.get("size") + ":", size, 6);
        if (singleFile != null && singleFile.hasAncestor(LocalFile.class)) {
            DesktopManager.getExtendedFileProperties(singleFile).forEach(info -> {
                if (!(info.second instanceof JTextComponent) || !((JTextComponent) info.second).getText().isBlank()) {
                    fields.addRow(info.first, info.second, 6);
                }
            });
        }
        scanWarning.setVisible(false);
        fields.addRow("", scanWarning, 4);
        summary.add(fields, BorderLayout.CENTER);

        YBoxPanel sections = new YBoxPanel(8);
        sections.setBorder(BorderFactory.createEmptyBorder(8, 8, 4, 8));
        sections.add(summary);

        permissionsPanel = singleFile == null ? null : new FilePermissionsPanel(singleFile, this::resizeToSections);
        if (permissionsPanel != null) {
            sections.add(permissionsPanel);
        }

        usagePanel = analyzeFolder ? new FolderUsagePanel() : null;
        if (usagePanel != null) {
            sections.add(usagePanel);
            if (PropertiesJob.localPath(singleFile) != null) {
                JButton analyze = new JButton(Translator.get("DiskUsageAnalyzer.label"),
                        IconManager.getSvgIcon(IconManager.ACTION_ICON_SET, "DiskUsageAnalyzer.svg", 16));
                analyze.addActionListener(event -> {
                    dispose();
                    com.mucommander.ui.diskusage.DiskUsageDialog.open(mainFrame, singleFile);
                });
                JPanel actions = new JPanel(new FlowLayout(FlowLayout.TRAILING, 0, 0));
                actions.add(analyze);
                sections.add(actions);
            }
        }

        content = new JScrollPane(sections);
        content.getVerticalScrollBar().setUnitIncrement(sizeLabel.getFontMetrics(sizeLabel.getFont()).getHeight());
        content.setBorder(BorderFactory.createEmptyBorder());
        getContentPane().add(content, BorderLayout.CENTER);
        getContentPane().add(DialogToolkit.createOKPanel(okCancelButton, getRootPane(),
                event -> dispose()), BorderLayout.SOUTH);
        AquaDialogControls.installOn(getContentPane());
        setInitialFocusComponent(okCancelButton);
        constrainToUsableScreen();

        int displayLimit = PropertiesJob.configuredLimit();
        scan = new SwingWorker<PropertiesJob.Summary, PropertiesJob.Summary>() {
            @Override
            protected PropertiesJob.Summary doInBackground() {
                return PropertiesJob.scan(selection, analyzeFolder, displayLimit, this::isCancelled, summary -> publish(summary));
            }

            @Override
            protected void process(List<PropertiesJob.Summary> snapshots) {
                if (!isCancelled()) {
                    updateLabels(snapshots.get(snapshots.size() - 1));
                    // Grow only when a value outgrows its reservation, not every 300 ms.
                    boolean grew = reserveWidth(counterLabel, counterLabel.getText());
                    if (reserveWidth(sizeLabel, sizeLabel.getText()) || grew) {
                        resizeToSections();
                    }
                }
            }

            @Override
            protected void done() {
                if (isCancelled()) {
                    return;
                }
                counterLabel.setPreferredSize(null);
                sizeLabel.setPreferredSize(null);
                try {
                    PropertiesJob.Summary result = get();
                    updateLabels(result);
                    if (result.unreadable > 0) {
                        scanWarning.setText(Translator.get("properties_dialog.partial",
                                Long.toString(result.unreadable)));
                        scanWarning.setVisible(true);
                    }
                    if (usagePanel != null) {
                        usagePanel.showUsage(result);
                    }
                } catch (ExecutionException e) {
                    sizeLabel.setText(Translator.get("properties_dialog.usage_unavailable"));
                    if (usagePanel != null) {
                        usagePanel.showMessage("properties_dialog.usage_unavailable");
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    dial.setAnimated(false);
                    okCancelButton.setText(Translator.get("ok"));
                    resizeToSections();
                }
            }
        };
        dial.setAnimated(true);
        scan.execute();
    }

    private static Icon getFileIcon(AbstractFile singleFile) {
        if (singleFile != null) {
            return FileIcons.getPropertiesIcon(singleFile, ICON_DIMENSION);
        }
        return IconManager.getSvgIcon(IconManager.COMMON_ICON_SET, "many_files.svg", ICON_DIMENSION.width);
    }

    private static boolean reserveWidth(JLabel label, String sample) {
        Dimension size = label.getPreferredSize();
        int width = label.getFontMetrics(label.getFont()).stringWidth(sample)
                + label.getInsets().left + label.getInsets().right;
        if (width <= size.width) {
            return false;
        }
        label.setPreferredSize(new Dimension(width, size.height));
        return true;
    }

    private static String formatCounts(long files, long folders) {
        String count = Translator.get("nb_files", Long.toString(files));
        return folders == 0 ? count : count + ", " + Translator.get("nb_folders", Long.toString(folders));
    }

    private static String formatSize(long bytes) {
        return SizeFormat.format(bytes, SizeFormat.DIGITS_MEDIUM | SizeFormat.UNIT_LONG | SizeFormat.INCLUDE_SPACE)
                + " (" + SizeFormat.format(bytes, SizeFormat.DIGITS_FULL | SizeFormat.UNIT_LONG | SizeFormat.INCLUDE_SPACE)
                + ")";
    }

    private void updateLabels(PropertiesJob.Summary summary) {
        counterLabel.setText(formatCounts(summary.files, summary.folders));
        sizeLabel.setText(formatSize(summary.bytes));
    }

    @Override
    public void pack() {
        // Reserve scrollbar width before packing. macOS can defer the constrained resize.
        var screen = ScreenServices.getUsableScreenBounds(isShowing() ? this : getOwner());
        boolean tall = getPreferredSize().height > screen.height;
        content.setVerticalScrollBarPolicy(tall ? JScrollPane.VERTICAL_SCROLLBAR_ALWAYS
                : JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        super.pack();
    }

    private void resizeToSections() {
        if (isShowing()) {
            pack();
        }
    }

    @Override
    public void dispose() {
        if (scan != null) {
            scan.cancel(true);
            dial.setAnimated(false);
        }
        if (permissionsPanel != null) {
            permissionsPanel.cancel();
        }
        super.dispose();
    }
}
