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

import com.mucommander.core.desktop.DesktopManager;
import com.mucommander.translator.Translator;
import com.mucommander.ui.dialog.InformationDialog;
import com.mucommander.ui.theme.Theme;
import com.mucommander.ui.theme.ThemeAppearance;
import com.mucommander.ui.theme.ThemeManager;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.BorderFactory;
import javax.swing.JEditorPane;
import javax.swing.JScrollPane;
import javax.swing.event.HyperlinkEvent;
import javax.swing.text.JTextComponent;
import java.awt.Color;
import java.awt.Component;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

final class ProjectDocumentView {
    private static final Logger LOGGER = LoggerFactory.getLogger(ProjectDocumentView.class);

    private ProjectDocumentView() {
    }

    static void openExternalLink(Component parent, HyperlinkEvent event) {
        if (event.getEventType() == HyperlinkEvent.EventType.ACTIVATED
                && event.getURL() != null && "https".equals(event.getURL().getProtocol())) {
            openWebsite(parent, event.getURL().toExternalForm());
        }
    }

    static void openWebsite(Component parent, String url) {
        try {
            InformationDialog.showErrorDialogIfNeeded(parent, DesktopManager.browse(url));
        } catch (IOException | UnsupportedOperationException e) {
            LOGGER.warn("Could not open project link {}", url, e);
            InformationDialog.showErrorDialog(parent, Translator.get("about.website_error", url));
        }
    }

    static JEditorPane createHtmlView() {
        JEditorPane view = new JEditorPane();
        view.setContentType("text/html");
        view.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        return view;
    }

    static JScrollPane createScrollPane(JTextComponent view) {
        view.setEditable(false);
        applyDocumentColors(view);
        view.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        view.setCaretPosition(0);
        JScrollPane scroll = new JScrollPane(view, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        return scroll;
    }

    static void applyDocumentColors(JTextComponent view) {
        view.setBackground(ThemeManager.getCurrentColor(documentBackground()));
        view.setForeground(ThemeManager.getCurrentColor(Theme.FILE_FOREGROUND_COLOR));
        view.setSelectionColor(ThemeManager.getCurrentColor(Theme.FILE_TABLE_SELECTED_BACKGROUND_COLOR));
        view.setSelectedTextColor(ThemeManager.getCurrentColor(Theme.FILE_SELECTED_FOREGROUND_COLOR));
    }

    private static int documentBackground() {
        return ThemeManager.getCurrentTheme().getAppearance() == ThemeAppearance.AMBER_DARK
                ? Theme.EDITOR_BACKGROUND_COLOR : Theme.FILE_TABLE_BACKGROUND_COLOR;
    }

    static String accentColor() {
        if (ThemeManager.getCurrentTheme().getAppearance() == ThemeAppearance.COMMANDER_CLASSIC) {
            return "#ffff55";
        }
        Color background = ThemeManager.getCurrentColor(documentBackground());
        return background.getRed() + background.getGreen() + background.getBlue() < 384 ? "#ffbd67" : "#8a4400";
    }

    static String loadDocument(String filename) {
        return loadText("/about/" + filename);
    }

    static String loadText(String resource) {
        try (var stream = ProjectDocumentView.class.getResourceAsStream(resource)) {
            if (stream != null) {
                return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            }
            LOGGER.warn("Project document {} is missing", resource);
        } catch (IOException e) {
            LOGGER.warn("Could not read Project document {}", resource, e);
        }
        return Translator.get("about.document_unavailable", resource.substring(resource.lastIndexOf('/') + 1));
    }

}
