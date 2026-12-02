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

import com.mucommander.ui.tabs.ThemedTabbedPane;
import com.mucommander.Activator;
import com.mucommander.RuntimeConstants;
import com.mucommander.commons.util.ui.dialog.FocusDialog;
import com.mucommander.core.desktop.DesktopManager;
import com.mucommander.desktop.ActionType;
import com.mucommander.translator.Translator;
import com.mucommander.ui.action.ActionProperties;
import com.mucommander.ui.dialog.DarkAquaDialogControls;
import com.mucommander.ui.dialog.InformationDialog;
import com.mucommander.ui.icon.IconManager;
import com.mucommander.ui.main.MainFrame;
import com.mucommander.ui.theme.Theme;
import com.mucommander.ui.theme.ThemeAppearance;
import com.mucommander.ui.theme.ThemeManager;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JEditorPane;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.text.JTextComponent;
import javax.swing.event.HyperlinkEvent;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.image.BaseMultiResolutionImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Displays AmberCommander release information and the bundled project documents. */
public class AboutDialog extends FocusDialog {
    private static final Logger LOGGER = LoggerFactory.getLogger(AboutDialog.class);
    private static final String DOCUMENT_PATH = "/about/";
    private static final int CHANGELOG_TAB = 2;
    private static final int LICENCE_TAB = 3;
    private final JTabbedPane documents = new ThemedTabbedPane();

    public AboutDialog(MainFrame mainFrame) {
        super(mainFrame.getJFrame(), ActionProperties.getActionLabel(ActionType.ShowAbout), mainFrame.getJFrame());

        JPanel content = (JPanel) getContentPane();
        content.setLayout(new BorderLayout(0, 14));
        content.setBorder(BorderFactory.createEmptyBorder(16, 16, 12, 16));
        content.add(createHeader(), BorderLayout.NORTH);

        JEditorPane system = createHtmlView();
        system.setText(AboutSystemInfo.toHtml(accentColor()));
        system.addHyperlinkListener(this::openExternalLink);
        documents.addTab(Translator.get("about.system"), createScrollPane(system));
        documents.addTab(Translator.get("about.readme"), createDocument(ProjectDocument.README, documents));
        documents.addTab(Translator.get("about.changelog"), createDocument("CHANGELOG.md", documents));
        documents.addTab(Translator.get("about.licence"), createLicence());
        content.add(documents, BorderLayout.CENTER);

        JButton close = new JButton(Translator.get("close"));
        close.addActionListener(event -> dispose());

        JPanel footer = new JPanel(new BorderLayout());
        footer.add(close, BorderLayout.LINE_END);
        content.add(footer, BorderLayout.SOUTH);

        setResizable(true);
        getRootPane().setDefaultButton(close);
        setInitialFocusComponent(close);
        DarkAquaDialogControls.installOn(content);
    }

    private JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout(16, 0));
        ImageIcon regular = IconManager.getIcon(IconManager.MUCOMMANDER_ICON_SET, "icon64_24.png");
        ImageIcon retina = IconManager.getIcon(IconManager.MUCOMMANDER_ICON_SET, "icon128_24.png");
        header.add(new JLabel(new ImageIcon(new BaseMultiResolutionImage(regular.getImage(), retina.getImage()))),
                BorderLayout.LINE_START);

        JLabel title = new JLabel(RuntimeConstants.APP_NAME);
        title.setFont(title.getFont().deriveFont(Font.BOLD, title.getFont().getSize2D() + 8));
        String version = Translator.get("about.version", RuntimeConstants.VERSION);
        if (Activator.portable) {
            version += " (" + Translator.get("portable") + ")";
        }
        JLabel release = new JLabel(version);
        JLabel author = new JLabel(Translator.get("about.author", RuntimeConstants.APP_AUTHOR));

        JPanel information = new JPanel();
        information.setLayout(new BoxLayout(information, BoxLayout.PAGE_AXIS));
        information.add(title);
        information.add(Box.createVerticalStrut(3));
        information.add(release);
        information.add(Box.createVerticalStrut(3));
        information.add(author);
        information.add(Box.createVerticalStrut(6));
        if (DesktopManager.canBrowse(RuntimeConstants.HOMEPAGE_URL)) {
            JButton website = new JButton(Translator.get("about.website"));
            website.setToolTipText(RuntimeConstants.HOMEPAGE_URL);
            website.addActionListener(event -> openWebsite(RuntimeConstants.HOMEPAGE_URL));
            information.add(website);
        } else {
            JTextArea website = new JTextArea(RuntimeConstants.HOMEPAGE_URL);
            website.setEditable(false);
            website.setOpaque(false);
            website.setFont(release.getFont());
            information.add(website);
        }
        header.add(information, BorderLayout.CENTER);
        return header;
    }

    private JScrollPane createDocument(String filename, JTabbedPane documents) {
        JEditorPane view = createHtmlView();
        view.setText(ProjectDocument.toHtml(loadText(DOCUMENT_PATH + filename), accentColor()));
        view.addHyperlinkListener(event -> {
            if (event.getEventType() != HyperlinkEvent.EventType.ACTIVATED) {
                return;
            }
            String target = event.getDescription();
            if ("CHANGELOG.md".equals(target)) {
                documents.setSelectedIndex(CHANGELOG_TAB);
            } else if ("LICENSE".equals(target)) {
                documents.setSelectedIndex(LICENCE_TAB);
            } else if (ProjectDocument.README.equals(filename) && ProjectDocument.USER_GUIDE.equals(target)) {
                String guide = "[Back to README](" + ProjectDocument.README + ")\n\n"
                        + loadText(DOCUMENT_PATH + ProjectDocument.USER_GUIDE);
                view.setText(ProjectDocument.toHtml(guide, accentColor()));
                view.setCaretPosition(0);
            } else if (ProjectDocument.README.equals(filename) && ProjectDocument.README.equals(target)) {
                view.setText(ProjectDocument.toHtml(loadText(DOCUMENT_PATH + filename), accentColor()));
                view.setCaretPosition(0);
            } else {
                openExternalLink(event);
            }
        });
        return createScrollPane(view);
    }

    private void openExternalLink(HyperlinkEvent event) {
        if (event.getEventType() == HyperlinkEvent.EventType.ACTIVATED
                && event.getURL() != null && "https".equals(event.getURL().getProtocol())) {
            openWebsite(event.getURL().toExternalForm());
        }
    }

    private static JEditorPane createHtmlView() {
        JEditorPane view = new JEditorPane();
        view.setContentType("text/html");
        view.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        view.setFont(new JLabel().getFont());
        return view;
    }

    private static JScrollPane createLicence() {
        JTextArea view = new JTextArea(loadText(DOCUMENT_PATH + "LICENSE")
                + "\n\n" + loadText("/META-INF/LICENSE-LUCIDE.txt"));
        view.setFont(new Font(Font.MONOSPACED, Font.PLAIN, view.getFont().getSize()));
        view.setLineWrap(true);
        view.setWrapStyleWord(true);
        return createScrollPane(view);
    }

    private static JScrollPane createScrollPane(JTextComponent view) {
        view.setEditable(false);
        applyDocumentColors(view);
        view.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        view.setCaretPosition(0);
        JScrollPane scroll = new JScrollPane(view, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setPreferredSize(new Dimension(620, 410));
        return scroll;
    }

    public void refreshDocumentColors() {
        for (int i = 0; i < documents.getTabCount(); i++) {
            JScrollPane scroll = (JScrollPane) documents.getComponentAt(i);
            applyDocumentColors((JTextComponent) scroll.getViewport().getView());
        }
    }

    private static void applyDocumentColors(JTextComponent view) {
        view.setBackground(ThemeManager.getCurrentColor(documentBackground()));
        view.setForeground(ThemeManager.getCurrentColor(Theme.FILE_FOREGROUND_COLOR));
        view.setSelectionColor(ThemeManager.getCurrentColor(Theme.FILE_TABLE_SELECTED_BACKGROUND_COLOR));
        view.setSelectedTextColor(ThemeManager.getCurrentColor(Theme.FILE_SELECTED_FOREGROUND_COLOR));
    }

    private static int documentBackground() {
        return ThemeManager.getCurrentTheme().getAppearance() == ThemeAppearance.AMBER_DARK
                ? Theme.EDITOR_BACKGROUND_COLOR : Theme.FILE_TABLE_BACKGROUND_COLOR;
    }

    private static String accentColor() {
        if (ThemeManager.getCurrentTheme().getAppearance() == ThemeAppearance.COMMANDER_CLASSIC) {
            return "#ffff55";
        }
        Color background = ThemeManager.getCurrentColor(documentBackground());
        return background.getRed() + background.getGreen() + background.getBlue() < 384 ? "#ffbd67" : "#8a4400";
    }

    private static String loadText(String resource) {
        try (var stream = AboutDialog.class.getResourceAsStream(resource)) {
            if (stream != null) {
                return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            }
            LOGGER.warn("About document {} is missing", resource);
        } catch (IOException e) {
            LOGGER.warn("Could not read About document {}", resource, e);
        }
        return Translator.get("about.document_unavailable", resource.substring(resource.lastIndexOf('/') + 1));
    }

    private void openWebsite(String url) {
        try {
            InformationDialog.showErrorDialogIfNeeded(this, DesktopManager.browse(url));
        } catch (IOException | UnsupportedOperationException e) {
            LOGGER.warn("Could not open About link {}", url, e);
            InformationDialog.showErrorDialog(this, Translator.get("about.website_error", url));
        }
    }
}
