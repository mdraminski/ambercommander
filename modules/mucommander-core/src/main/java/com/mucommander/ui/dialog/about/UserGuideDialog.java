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

package com.mucommander.ui.dialog.about;

import com.mucommander.commons.util.ui.dialog.FocusDialog;
import com.mucommander.translator.Translator;
import com.mucommander.ui.dialog.AquaDialogControls;
import com.mucommander.ui.theme.UiScale;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.event.HyperlinkEvent;
import java.awt.BorderLayout;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.Window;

/** Displays the bundled User Guide, including links from contextual help buttons. */
public final class UserGuideDialog extends FocusDialog {
    private final JEditorPane view = ProjectDocumentView.createHtmlView();
    private final JScrollPane scroll = ProjectDocumentView.createScrollPane(view);

    private UserGuideDialog(Frame owner) {
        super(owner, Translator.get("GoToDocumentation.label"), owner);
    }

    private UserGuideDialog(Dialog owner) {
        super(owner, Translator.get("GoToDocumentation.label"), owner);
    }

    public static void open(Window owner, String topic) {
        var dialog = owner instanceof Dialog ? new UserGuideDialog((Dialog) owner) : new UserGuideDialog((Frame) owner);
        dialog.initGuide();
        if (topic != null && !topic.isBlank()) {
            SwingUtilities.invokeLater(() -> dialog.view.scrollToReference(topic));
        }
        dialog.showDialog();
    }

    private void initGuide() {
        var content = (JPanel) getContentPane();
        content.setLayout(new BorderLayout(0, 12));
        content.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));

        view.setText(ProjectDocument.toGuideHtml(ProjectDocumentView.loadDocument(ProjectDocument.USER_GUIDE),
                ProjectDocumentView.accentColor()));
        view.setCaretPosition(0);
        view.addHyperlinkListener(event -> {
            String target = event.getDescription();
            if (event.getEventType() == HyperlinkEvent.EventType.ACTIVATED && target != null && target.startsWith("#")) {
                view.scrollToReference(target.substring(1));
            } else {
                ProjectDocumentView.openExternalLink(this, event);
            }
        });
        content.add(scroll, BorderLayout.CENTER);

        JButton close = new JButton(Translator.get("close"));
        close.addActionListener(event -> dispose());
        JPanel footer = new JPanel(new BorderLayout());
        footer.add(close, BorderLayout.LINE_END);
        content.add(footer, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(close);
        setInitialFocusComponent(close);
        AquaDialogControls.installOn(content);
        refreshDocument();
    }

    public void refreshDocument() {
        view.setFont(new JLabel().getFont());
        ProjectDocumentView.applyDocumentColors(view);
        scroll.setPreferredSize(UiScale.scale(new Dimension(620, 480)));
    }
}
