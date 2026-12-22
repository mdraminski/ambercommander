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

import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Map;
import javax.swing.SwingUtilities;

import com.mucommander.commons.file.AbstractFile;
import com.mucommander.commons.file.archive.AbstractArchiveEntryFile;
import com.mucommander.commons.file.protocol.local.LocalFile;
import com.mucommander.commons.file.util.FileSet;
import com.mucommander.core.desktop.DesktopManager;
import com.mucommander.desktop.ActionType;
import com.mucommander.ui.action.AbstractActionDescriptor;
import com.mucommander.ui.action.ActionCategory;
import com.mucommander.ui.action.ActionDescriptor;
import com.mucommander.ui.dialog.InformationDialog;
import com.mucommander.ui.main.MainFrame;
import com.mucommander.ui.main.table.FileTable;

public final class ShareAction extends SelectedFilesAction {
    public ShareAction(MainFrame mainFrame, Map<String, Object> properties) {
        super(mainFrame, properties);
    }

    static boolean canShare(AbstractFile file) {
        return file != null && file.hasAncestor(LocalFile.class)
                && !file.hasAncestor(AbstractArchiveEntryFile.class)
                && file.getTopAncestor().getUnderlyingFileObject() instanceof File && !file.isDirectory();
    }

    @Override
    protected boolean getFileTableCondition(FileTable table) {
        var model = table.getFileTableModel();
        if (model.getNbMarkedFiles() == 0)
            return canShare(table.getSelectedFile(false, true));
        return model.getMarkedFiles().stream().allMatch(ShareAction::canShare);
    }

    @Override
    public void performAction(FileSet files) {
        var documents = new ArrayList<File>(files.size());
        for (AbstractFile file : files) {
            if (!canShare(file))
                return;
            documents.add((File) file.getTopAncestor().getUnderlyingFileObject());
        }
        var parent = mainFrame.getJFrame();
        var table = mainFrame.getActiveTable();
        var sharing = DesktopManager.shareFiles(parent, documents);
        table.setNativePopupVisible(true);
        sharing.whenComplete((chosen, error) -> SwingUtilities.invokeLater(() -> {
            table.setNativePopupVisible(false);
            if (error != null)
                InformationDialog.showErrorDialog(parent);
            else if (!chosen)
                restoreFocus(table);
        }));
    }

    private void restoreFocus(FileTable table) {
        var parent = mainFrame.getJFrame();
        if (!table.isShowing() || table != mainFrame.getActiveTable())
            return;

        // AppKit can report cancellation before AWT receives WINDOW_GAINED_FOCUS.
        // Never activate our window over another application or switch panels.
        if (parent.isFocused()) {
            table.requestFocusInWindow();
        } else {
            parent.addWindowFocusListener(new WindowAdapter() {
                @Override
                public void windowGainedFocus(WindowEvent event) {
                    parent.removeWindowFocusListener(this);
                    if (table.isShowing() && table == mainFrame.getActiveTable())
                        table.requestFocusInWindow();
                }
            });
        }
    }

    @Override
    public ActionDescriptor getDescriptor() {
        return new Descriptor();
    }

    public static final class Descriptor extends AbstractActionDescriptor {
        public String getId() { return ActionType.Share.getId(); }
        public ActionCategory getCategory() { return ActionCategory.FILES; }
    }
}
