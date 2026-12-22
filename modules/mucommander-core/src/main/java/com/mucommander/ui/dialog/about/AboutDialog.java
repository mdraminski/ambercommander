/*
 * Modified for AmberCommander in 2026. Original authors: Maxence Bernard, Nicolas Rinaudo.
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

package com.mucommander.ui.dialog.about;

import com.mucommander.ui.tabs.ThemedTabbedPane;
import com.mucommander.Activator;
import com.mucommander.RuntimeConstants;
import com.mucommander.commons.util.ui.dialog.FocusDialog;
import com.mucommander.core.desktop.DesktopManager;
import com.mucommander.desktop.ActionType;
import com.mucommander.translator.Translator;
import com.mucommander.ui.action.ActionProperties;
import com.mucommander.ui.dialog.AquaDialogControls;
import com.mucommander.ui.icon.IconManager;
import com.mucommander.ui.main.MainFrame;
import com.mucommander.ui.theme.UiScale;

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
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FlowLayout;
import java.awt.image.BaseMultiResolutionImage;

import static com.mucommander.ui.dialog.about.ProjectDocumentView.accentColor;
import static com.mucommander.ui.dialog.about.ProjectDocumentView.applyDocumentColors;
import static com.mucommander.ui.dialog.about.ProjectDocumentView.createHtmlView;
import static com.mucommander.ui.dialog.about.ProjectDocumentView.createScrollPane;
import static com.mucommander.ui.dialog.about.ProjectDocumentView.loadDocument;
import static com.mucommander.ui.dialog.about.ProjectDocumentView.loadText;

/** Displays AmberCommander release information and the bundled project documents. */
public class AboutDialog extends FocusDialog {
    private static final int CHANGELOG_TAB = 2;
    private static final int LICENCE_TAB = 3;
    private final JTabbedPane documents = new ThemedTabbedPane();
    private final JLabel title = new JLabel(RuntimeConstants.APP_NAME);

    public AboutDialog(MainFrame mainFrame) {
        super(mainFrame.getJFrame(), ActionProperties.getActionLabel(ActionType.ShowAbout), mainFrame.getJFrame());

        JPanel content = (JPanel) getContentPane();
        content.setLayout(new BorderLayout(0, 14));
        content.setBorder(BorderFactory.createEmptyBorder(16, 16, 12, 16));
        content.add(createHeader(), BorderLayout.NORTH);

        JEditorPane system = createHtmlView();
        system.setText(AboutSystemInfo.toHtml(accentColor()));
        system.addHyperlinkListener(event -> ProjectDocumentView.openExternalLink(this, event));
        documents.addTab(Translator.get("about.system"), createScrollPane(system));
        documents.addTab(Translator.get("about.readme"), createDocument(ProjectDocument.README));
        documents.addTab(Translator.get("about.changelog"), createDocument("CHANGELOG.md"));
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
        AquaDialogControls.installOn(content);
        refreshDocuments();
    }

    private JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout(16, 0));
        ImageIcon regular = IconManager.getIcon(IconManager.MUCOMMANDER_ICON_SET, "icon64_24.png");
        ImageIcon retina = IconManager.getIcon(IconManager.MUCOMMANDER_ICON_SET, "icon128_24.png");
        header.add(new JLabel(new ImageIcon(new BaseMultiResolutionImage(regular.getImage(), retina.getImage()))),
                BorderLayout.LINE_START);

        String version = Translator.get("about.version", RuntimeConstants.VERSION);
        if (Activator.portable) {
            version += " (" + Translator.get("portable") + ")";
        }
        JLabel release = new JLabel(version);
        JLabel author = new JLabel(Translator.get("about.copyright", RuntimeConstants.APP_AUTHOR));
        author.setToolTipText(Translator.get("about.author", RuntimeConstants.APP_AUTHOR));

        JPanel information = new JPanel();
        information.setLayout(new BoxLayout(information, BoxLayout.PAGE_AXIS));
        information.add(title);
        information.add(Box.createVerticalStrut(3));
        information.add(release);
        information.add(Box.createVerticalStrut(3));
        information.add(author);
        information.add(Box.createVerticalStrut(3));
        // Preserve the upstream name through the translator's application branding.
        information.add(new JLabel(Translator.get("about.origins", "muCommander", "trolCommander")));
        information.add(Box.createVerticalStrut(6));
        var links = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 0));
        links.setAlignmentX(LEFT_ALIGNMENT);
        links.add(websiteLink("about.website", RuntimeConstants.HOMEPAGE_URL));
        links.add(websiteLink("about.website_mirror", RuntimeConstants.WEBSITE_MIRROR_URL));
        links.add(websiteLink("about.source_on_github", RuntimeConstants.GITHUB_URL));
        information.add(links);
        header.add(information, BorderLayout.CENTER);
        return header;
    }

    private JButton websiteLink(String labelKey, String url) {
        var button = new JButton(Translator.get(labelKey));
        button.setToolTipText(url);
        button.setEnabled(DesktopManager.canBrowse(url));
        button.addActionListener(event -> ProjectDocumentView.openWebsite(this, url));
        return button;
    }

    private JScrollPane createDocument(String filename) {
        JEditorPane view = createHtmlView();
        view.setText(ProjectDocument.toHtml(loadDocument(filename), accentColor()));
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
                UserGuideDialog.open(this, null);
            } else {
                ProjectDocumentView.openExternalLink(this, event);
            }
        });
        return createScrollPane(view);
    }

    private static JScrollPane createLicence() {
        JTextArea view = new JTextArea(loadText(RuntimeConstants.LICENSE));
        view.setLineWrap(true);
        view.setWrapStyleWord(true);
        return createScrollPane(view);
    }

    public void refreshDocuments() {
        Font labelFont = new JLabel().getFont();
        title.setFont(labelFont.deriveFont(Font.BOLD, labelFont.getSize2D() + UiScale.scale(8)));
        for (int i = 0; i < documents.getTabCount(); i++) {
            JScrollPane scroll = (JScrollPane) documents.getComponentAt(i);
            var view = (JTextComponent) scroll.getViewport().getView();
            view.setFont(i == LICENCE_TAB
                    ? new Font(Font.MONOSPACED, Font.PLAIN, labelFont.getSize()).deriveFont(labelFont.getSize2D())
                    : labelFont);
            scroll.setPreferredSize(UiScale.scale(new Dimension(620, 410)));
            applyDocumentColors(view);
        }
    }
}
