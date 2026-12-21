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

package com.mucommander.ui.dialog.file;

import com.mucommander.commons.file.AbstractFile;
import com.mucommander.commons.util.ui.layout.XAlignedComponentPanel;
import com.mucommander.job.impl.PropertiesJob;
import com.mucommander.translator.Translator;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JToggleButton;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.DosFileAttributes;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

/** Read-only permission details for the selected file or folder. */
final class FilePermissionsPanel extends JPanel {
    private static final LinkOption NOFOLLOW = LinkOption.NOFOLLOW_LINKS;
    private final XAlignedComponentPanel fields = new XAlignedComponentPanel(8);
    private final Runnable resizeDialog;
    private final SwingWorker<Details, Void> worker;

    FilePermissionsPanel(AbstractFile file, Runnable resizeDialog) {
        super(new BorderLayout(0, 6));
        this.resizeDialog = resizeDialog;
        setBorder(BorderFactory.createTitledBorder(Translator.get("permissions")));
        add(fields, BorderLayout.NORTH);
        fields.addRow("", new JLabel(Translator.get("properties_dialog.permissions_loading")), 4);
        worker = new SwingWorker<Details, Void>() {
            @Override
            protected Details doInBackground() throws IOException {
                return read(PropertiesJob.localPath(file));
            }

            @Override
            protected void done() {
                if (isCancelled()) {
                    return;
                }
                try {
                    showDetails(get());
                } catch (ExecutionException e) {
                    showDetails(new Details());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        };
        worker.execute();
    }

    void cancel() {
        worker.cancel(true);
    }

    static Details read(Path path) throws IOException {
        Details details = new Details();
        if (path == null) {
            return details;
        }

        var posix = Files.getFileAttributeView(path, PosixFileAttributeView.class, NOFOLLOW);
        if (posix != null) {
            var attributes = posix.readAttributes();
            details.owner = attributes.owner().getName();
            details.group = attributes.group().getName();
            String symbolic = PosixFilePermissions.toString(attributes.permissions());
            int mode = 0;
            for (int index = 0; index < symbolic.length(); index++) {
                if (symbolic.charAt(index) != '-') {
                    mode |= 1 << (8 - index);
                }
            }
            try {
                mode = (Integer) Files.getAttribute(path, "unix:mode", NOFOLLOW) & 07777;
            } catch (UnsupportedOperationException | IllegalArgumentException ignored) {
                // A POSIX provider may expose only the nine standard permission bits.
            }
            details.mode = formatMode(mode, symbolic);
            return details;
        }

        var acl = Files.getFileAttributeView(path, AclFileAttributeView.class, NOFOLLOW);
        if (acl != null) {
            try {
                details.owner = acl.getOwner().getName();
            } catch (IOException | UnsupportedOperationException | SecurityException ignored) {
                // The provider may still supply the ACL or DOS attributes.
            }
            try {
                details.acl = acl.getAcl();
            } catch (IOException | UnsupportedOperationException | SecurityException ignored) {
                details.aclUnavailable = true;
            }
        }
        try {
            details.readOnly = Files.readAttributes(path, DosFileAttributes.class, NOFOLLOW).isReadOnly();
        } catch (IOException | UnsupportedOperationException | SecurityException ignored) {
            // Some filesystems expose ACLs without DOS attributes.
        }
        return details;
    }

    private static String formatMode(int mode, String symbolic) {
        char[] bits = symbolic.toCharArray();
        if ((mode & 04000) != 0) {
            bits[2] = bits[2] == 'x' ? 's' : 'S';
        }
        if ((mode & 02000) != 0) {
            bits[5] = bits[5] == 'x' ? 's' : 'S';
        }
        if ((mode & 01000) != 0) {
            bits[8] = bits[8] == 'x' ? 't' : 'T';
        }
        return String.format(Locale.ROOT, "%04o  ·  %s", mode, new String(bits));
    }

    private void showDetails(Details details) {
        fields.removeAll();
        addField("owner", details.owner);
        addField("group", details.group);
        addField("properties_dialog.permissions_mode", details.mode);
        if (details.readOnly != null) {
            addField("properties_dialog.permissions_read_only", Translator.get(details.readOnly ? "yes" : "no"));
        }
        if (details.acl != null) {
            showAcl(details.acl);
        } else if (details.aclUnavailable) {
            addField("properties_dialog.acl_title", Translator.get("properties_dialog.permissions_unavailable"));
        } else if (fields.getComponentCount() == 0) {
            fields.addRow("", new JLabel(Translator.get("properties_dialog.permissions_unavailable")), 4);
        }
        resizeDialog.run();
    }

    private void addField(String key, String value) {
        if (value != null) {
            JLabel label = new JLabel();
            label.putClientProperty("html.disable", true);
            label.setText(value);
            fields.addRow(Translator.get(key) + ":", label, 4);
        }
    }

    private void showAcl(List<AclEntry> entries) {
        if (entries.isEmpty()) {
            addField("properties_dialog.acl_title", Translator.get("properties_dialog.acl_empty"));
            return;
        }
        JToggleButton toggle = new JToggleButton(Translator.get("properties_dialog.acl_title"));
        fields.addRow("", toggle, 4);
        String[] columns = {"acl_account", "acl_type", "acl_rights", "acl_flags"};
        DefaultTableModel model = new DefaultTableModel(
                Arrays.stream(columns).map(key -> Translator.get("properties_dialog." + key)).toArray(), 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        for (AclEntry entry : entries) {
            model.addRow(new Object[]{entry.principal().getName(),
                    Translator.get("properties_dialog.acl_" + entry.type().name().toLowerCase(Locale.ROOT)),
                    formatNames(entry.permissions()), formatNames(entry.flags())});
        }
        JTable table = new JTable(model);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object value) {
                putClientProperty("html.disable", true);
                super.setValue(value);
            }
        });
        int[] widths = {145, 75, 265, 150};
        for (int index = 0; index < widths.length; index++) {
            table.getColumnModel().getColumn(index).setPreferredWidth(widths[index]);
        }
        table.setPreferredScrollableViewportSize(new Dimension(440, Math.min(115, table.getRowHeight() * entries.size())));
        JScrollPane scroll = new JScrollPane(table);
        scroll.setVisible(false);
        add(scroll, BorderLayout.CENTER);
        toggle.addActionListener(event -> {
            scroll.setVisible(toggle.isSelected());
            resizeDialog.run();
        });
    }

    private static String formatNames(Collection<? extends Enum<?>> values) {
        return values.stream().map(value -> value.name().toLowerCase(Locale.ROOT).replace('_', ' '))
                .collect(Collectors.joining(", "));
    }

    static final class Details {
        String owner;
        String group;
        String mode;
        Boolean readOnly;
        List<AclEntry> acl;
        boolean aclUnavailable;
    }
}
