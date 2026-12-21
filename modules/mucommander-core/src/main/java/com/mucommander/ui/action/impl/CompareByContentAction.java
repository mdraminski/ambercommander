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


package com.mucommander.ui.action.impl;

import com.mucommander.commons.file.AbstractFile;
import com.mucommander.commons.file.protocol.local.LocalFile;
import com.mucommander.desktop.ActionType;
import com.mucommander.translator.Translator;
import com.mucommander.ui.action.AbstractActionDescriptor;
import com.mucommander.ui.action.ActionCategory;
import com.mucommander.ui.action.MuAction;
import com.mucommander.ui.dialog.InformationDialog;
import com.mucommander.ui.main.MainFrame;
import com.mucommander.ui.main.table.FileTable;
import com.mucommander.ui.main.table.FileTableModel;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.ProgressMonitor;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;

/** Compares the bytes of same-name files in both pane listings. */
public class CompareByContentAction extends MuAction {
    private static final Logger LOGGER = LoggerFactory.getLogger(CompareByContentAction.class);
    private static final int BUFFER_SIZE = 64 * 1024;

    public CompareByContentAction(MainFrame mainFrame, Map<String, Object> properties) {
        super(mainFrame, properties);
    }

    @Override
    public void performAction() {
        if (!hasTwoFilePanes()) {
            InformationDialog.showWarningDialog(mainFrame.getJFrame(), Translator.get("compare_content.two_panes"));
            return;
        }
        if (!isEnabled()) {
            return;
        }

        setEnabled(false);
        var worker = new ComparisonWorker(mainFrame.getLeftPanel().getFileTable(),
                mainFrame.getRightPanel().getFileTable());
        worker.start();
    }

    private boolean hasTwoFilePanes() {
        return !mainFrame.isSinglePanel() && !mainFrame.isOppositePanePreviewVisible();
    }

    private static Map<String, AbstractFile> filesByName(AbstractFile[] files) {
        Map<String, AbstractFile> result = new LinkedHashMap<>();
        Set<String> duplicateNames = new HashSet<>();
        for (AbstractFile file : files) {
            if (!file.isDirectory() && result.putIfAbsent(file.getName(), file) != null) {
                duplicateNames.add(file.getName());
            }
        }
        // Search results can contain multiple files with the same name.
        duplicateNames.forEach(result::remove);
        return result;
    }

    private static void requireRegularLocalFile(AbstractFile file) throws IOException {
        if (LocalFile.SCHEMA.equals(file.getURL().getScheme())) {
            Object underlying = file.getUnderlyingFileObject();
            if (underlying instanceof File && !Files.isRegularFile(((File) underlying).toPath())) {
                throw new IOException("Not a regular file: " + file.getAbsolutePath());
            }
        }
    }

    private static final class Pair {
        final AbstractFile left;
        final AbstractFile right;

        Pair(AbstractFile left, AbstractFile right) {
            this.left = left;
            this.right = right;
        }
    }

    private static final class Comparison {
        final List<Pair> different = new ArrayList<>();
        int compared;
        int unreadable;
    }

    private final class ComparisonWorker extends SwingWorker<Comparison, Void> {
        private final FileTable leftTable;
        private final FileTable rightTable;
        private final FileTableModel leftModel;
        private final FileTableModel rightModel;
        private final long leftVersion;
        private final long rightVersion;
        private final AbstractFile[] leftFiles;
        private final AbstractFile[] rightFiles;
        private final ProgressMonitor monitor;
        private final Timer progressTimer;

        ComparisonWorker(FileTable leftTable, FileTable rightTable) {
            this.leftTable = leftTable;
            this.rightTable = rightTable;
            leftModel = leftTable.getFileTableModel();
            rightModel = rightTable.getFileTableModel();
            leftVersion = leftModel.getListingVersion();
            rightVersion = rightModel.getListingVersion();
            leftFiles = leftModel.getCachedFiles();
            rightFiles = rightModel.getCachedFiles();
            monitor = new ProgressMonitor(mainFrame.getJFrame(), Translator.get("compare_content.progress"), null, 0, 100);
            progressTimer = new Timer(150, event -> updateProgress());
        }

        void start() {
            execute();
            progressTimer.start();
        }

        private boolean listingIsCurrent() {
            return mainFrame.getJFrame().isDisplayable() && hasTwoFilePanes()
                    && leftVersion == leftModel.getListingVersion() && rightVersion == rightModel.getListingVersion();
        }

        private void updateProgress() {
            if (!listingIsCurrent() || monitor.isCanceled()) {
                cancel(true);
            } else {
                monitor.setProgress(getProgress());
            }
        }

        @Override
        protected Comparison doInBackground() {
            var left = filesByName(leftFiles);
            var right = filesByName(rightFiles);
            left.keySet().retainAll(right.keySet());

            var result = new Comparison();
            byte[] leftBuffer = new byte[BUFFER_SIZE];
            byte[] rightBuffer = new byte[BUFFER_SIZE];
            for (var entry : left.entrySet()) {
                if (isCancelled()) {
                    break;
                }
                var pair = new Pair(entry.getValue(), right.get(entry.getKey()));
                try {
                    if (!sameContent(pair, leftBuffer, rightBuffer)) {
                        result.different.add(pair);
                    }
                    result.compared++;
                } catch (IOException | SecurityException ex) {
                    result.unreadable++;
                    LOGGER.debug("Could not compare {} and {}", pair.left, pair.right, ex);
                }
                setProgress((int) (100L * (result.compared + result.unreadable) / left.size()));
            }
            return result;
        }

        private boolean sameContent(Pair pair, byte[] leftBuffer, byte[] rightBuffer) throws IOException {
            requireRegularLocalFile(pair.left);
            requireRegularLocalFile(pair.right);
            try (var left = pair.left.getInputStream(); var right = pair.right.getInputStream()) {
                while (!isCancelled()) {
                    int leftCount = left.readNBytes(leftBuffer, 0, leftBuffer.length);
                    int rightCount = right.readNBytes(rightBuffer, 0, rightBuffer.length);
                    if (leftCount != rightCount
                            || Arrays.mismatch(leftBuffer, 0, leftCount, rightBuffer, 0, rightCount) >= 0) {
                        return false;
                    }
                    if (leftCount < leftBuffer.length) {
                        return true;
                    }
                }
            }
            throw new CancellationException();
        }

        @Override
        protected void done() {
            progressTimer.stop();
            boolean cancelled = isCancelled() || monitor.isCanceled();
            monitor.close();
            setEnabled(true);
            if (cancelled || !listingIsCurrent()) {
                return;
            }
            try {
                applyResult(get());
            } catch (ExecutionException ex) {
                InformationDialog.showErrorDialog(mainFrame.getJFrame(), getDescriptor().getLabel(),
                        Translator.get("compare_content.failed"), null, ex.getCause());
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        }

        private void applyResult(Comparison result) {
            for (Pair pair : result.different) {
                leftModel.setFileMarked(pair.left, true);
                rightModel.setFileMarked(pair.right, true);
            }
            if (!result.different.isEmpty()) {
                leftTable.repaint();
                rightTable.repaint();
                leftTable.fireMarkedFilesChangedEvent();
                rightTable.fireMarkedFilesChangedEvent();
            }

            String summary = result.compared == 0 && result.unreadable == 0
                    ? Translator.get("compare_content.no_pairs")
                    : Translator.get("compare_content.summary", result.compared, result.different.size());
            mainFrame.getStatusBar().setStatusInfo(summary);
            if (result.unreadable > 0) {
                InformationDialog.showWarningDialog(mainFrame.getJFrame(), getDescriptor().getLabel(),
                        Translator.get("compare_content.unreadable", result.unreadable));
            }
        }
    }

    @Override
    public Descriptor getDescriptor() {
        return new Descriptor();
    }

    public static class Descriptor extends AbstractActionDescriptor {
        @Override
        public String getId() {
            return ActionType.CompareByContent.getId();
        }

        @Override
        public ActionCategory getCategory() {
            return ActionCategory.SELECTION;
        }
    }
}
