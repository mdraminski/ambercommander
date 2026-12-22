/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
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
