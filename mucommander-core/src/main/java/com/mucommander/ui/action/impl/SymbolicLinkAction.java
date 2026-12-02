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
import com.mucommander.commons.file.FileFactory;
import com.mucommander.commons.file.protocol.local.LocalFile;
import com.mucommander.desktop.ActionType;
import com.mucommander.translator.Translator;
import com.mucommander.ui.action.AbstractActionDescriptor;
import com.mucommander.ui.action.ActionCategory;
import com.mucommander.ui.action.MuAction;
import com.mucommander.ui.dialog.InformationDialog;
import com.mucommander.ui.main.FolderPanel;
import com.mucommander.ui.main.MainFrame;

import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.GridLayout;
import java.io.File;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;

/** Creates, retargets, or navigates local symbolic links. */
public class SymbolicLinkAction extends MuAction {
    private final Descriptor descriptor;

    public SymbolicLinkAction(MainFrame mainFrame, Map<String, Object> properties, ActionType type) {
        super(mainFrame, properties);
        descriptor = new Descriptor(type);
    }

    @Override
    public void performAction() {
        FolderPanel panel = mainFrame.getActivePanel();
        AbstractFile selected = panel.getFileTable().getSelectedFile(false, true);
        if (descriptor.type == ActionType.CreateSymbolicLink) {
            Path folder = localPath(panel.getCurrentFolder());
            if (folder == null || !Files.isDirectory(folder)) {
                showError("local_folder_required", null);
                return;
            }
            showEditor(panel, folder, null, null, selected == null ? "" : selected.getName());
            return;
        }

        Path link = localPath(selected);
        if (link == null || !Files.isSymbolicLink(link)) {
            showError("selection_required", null);
            return;
        }
        try {
            if (descriptor.type == ActionType.EditSymbolicLink) {
                Path target = Files.readSymbolicLink(link);
                showEditor(panel, link.getParent(), link, target, target.toString());
            } else {
                goToTarget(panel, link.toRealPath());
            }
        } catch (IOException | UnsupportedOperationException | SecurityException ex) {
            showError(descriptor.type == ActionType.EditSymbolicLink ? "edit_failed" : "target_unavailable", ex);
        }
    }

    private void showEditor(FolderPanel panel, Path folder, Path link, Path originalTarget, String targetText) {
        boolean create = link == null;
        JPanel fields = new JPanel(new GridLayout(0, 1, 0, 4));
        JTextField nameField = new JTextField(create ? "" : link.getFileName().toString(), 32);
        nameField.setEditable(create);
        addField(fields, "name", nameField);
        JTextField targetField = new JTextField(targetText, 32);
        addField(fields, "target", targetField);
        fields.add(new JLabel(Translator.get("symbolic_link.target_hint")));

        String[] options = {Translator.get(create ? "create" : "save"), Translator.get("cancel")};
        while (JOptionPane.showOptionDialog(mainFrame.getJFrame(), fields, descriptor.getLabel(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]) == 0) {
            Path destination = create ? childPath(folder, nameField.getText()) : link;
            if (destination == null) {
                showError("invalid_name", null);
                continue;
            }

            Path target;
            try {
                if (targetField.getText().isEmpty()) {
                    showError("invalid_target", null);
                    continue;
                }
                target = Path.of(targetField.getText());
            } catch (InvalidPathException ex) {
                showError("invalid_target", ex);
                continue;
            }

            try {
                if (create) {
                    Files.createSymbolicLink(destination, target);
                } else {
                    if (!Files.isSymbolicLink(link) || !Files.readSymbolicLink(link).equals(originalTarget)) {
                        showError("changed", null);
                        return;
                    }
                    if (!originalTarget.equals(target)) {
                        replaceLink(link, originalTarget, target);
                    }
                }
                panel.tryRefreshCurrentFolder(FileFactory.getFile(destination.toString()));
                return;
            } catch (FileAlreadyExistsException ex) {
                showError("exists", null);
            } catch (IOException | UnsupportedOperationException | SecurityException ex) {
                showError(create ? "create_failed" : "edit_failed", ex);
            }
        }
    }

    private static void addField(JPanel fields, String key, JTextField input) {
        JLabel label = new JLabel(Translator.get("symbolic_link." + key));
        label.setLabelFor(input);
        fields.add(label);
        fields.add(input);
    }

    private static Path childPath(Path folder, String text) {
        try {
            Path name = Path.of(text);
            if (text.isEmpty() || name.getRoot() != null || name.getNameCount() != 1
                    || !text.equals(name.toString()) || ".".equals(text) || "..".equals(text)) {
                return null;
            }
            return folder.resolve(name);
        } catch (InvalidPathException ex) {
            return null;
        }
    }

    private static Path localPath(AbstractFile file) {
        if (file == null || !LocalFile.SCHEMA.equals(file.getURL().getScheme())) {
            return null;
        }
        Object localFile = file.getUnderlyingFileObject();
        return localFile instanceof File ? ((File) localFile).toPath() : null;
    }

    private static void replaceLink(Path link, Path originalTarget, Path target) throws IOException {
        // Keep the staging link in the same folder so a relative target has the same meaning.
        Path temporary = link.resolveSibling(".amber-link-" + UUID.randomUUID());
        Files.createSymbolicLink(temporary, target);
        try {
            if (!Files.isSymbolicLink(link) || !Files.readSymbolicLink(link).equals(originalTarget)) {
                throw new IOException(Translator.get("symbolic_link.changed"));
            }
            Files.move(temporary, link, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void goToTarget(FolderPanel panel, Path target) {
        AbstractFile file = FileFactory.getFile(target.toString());
        if (Files.isDirectory(target)) {
            panel.tryChangeCurrentFolder(file);
        } else {
            panel.tryChangeCurrentFolder(file.getParent(), file, false);
        }
    }

    private void showError(String key, Exception cause) {
        InformationDialog.showErrorDialog(mainFrame.getJFrame(), descriptor.getLabel(),
                Translator.get("symbolic_link." + key), cause == null ? null : cause.getLocalizedMessage());
    }

    @Override
    public Descriptor getDescriptor() {
        return descriptor;
    }

    public static class Descriptor extends AbstractActionDescriptor {
        private final ActionType type;

        public Descriptor(ActionType type) {
            this.type = type;
        }

        @Override
        public String getId() {
            return type.getId();
        }

        @Override
        public ActionCategory getCategory() {
            return type == ActionType.GoToLinkTarget ? ActionCategory.NAVIGATION : ActionCategory.FILES;
        }
    }
}
