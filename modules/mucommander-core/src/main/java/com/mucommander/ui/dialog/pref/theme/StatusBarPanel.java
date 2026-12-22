/*
 * Modified for AmberCommander in 2026.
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

package com.mucommander.ui.dialog.pref.theme;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Insets;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;

import com.mucommander.ui.tabs.ThemedTabbedPane;
import com.mucommander.commons.util.ui.layout.ProportionalGridPanel;
import com.mucommander.commons.util.ui.layout.YBoxPanel;
import com.mucommander.text.SizeFormat;
import com.mucommander.translator.Translator;
import com.mucommander.ui.chooser.FontChooser;
import com.mucommander.ui.chooser.PreviewLabel;
import com.mucommander.ui.dialog.pref.PreferencesDialog;
import com.mucommander.ui.main.StatusBar;
import com.mucommander.ui.theme.ThemeData;

/**
 * @author Nicolas Rinaudo, Maxence Bernard
 */
class StatusBarPanel extends ThemeEditorPanel implements PropertyChangeListener {
    private static final int[] USAGE_COLOR_IDS = {
        ThemeData.STATUS_BAR_OK_COLOR,
        ThemeData.STATUS_BAR_WARNING_COLOR,
        ThemeData.STATUS_BAR_HIGH_USAGE_COLOR,
        ThemeData.STATUS_BAR_CRITICAL_COLOR
    };
    private static final int[] USAGE_PERCENTAGES = {25, 60, 80, 95};
    private static final long TOTAL_SIZE = 80L * 1024 * 1024 * 1024;

    private JLabel normalPreview;
    private final List<Preview> usagePreviews = new ArrayList<>();

    private static String usageLabel(int level) {
        return Translator.get("theme_editor.usage_level", USAGE_PERCENTAGES[level] / 100.0);
    }

    // - Initialisation ------------------------------------------------------------------
    // -----------------------------------------------------------------------------------
    /**
     * Creates a new file table editor.
     * @param parent   dialog containing the panel.
     * @param themeData themeData being edited.
     */
    public StatusBarPanel(PreferencesDialog parent, ThemeData themeData) {
        super(parent, Translator.get("theme_editor.statusbar_tab"), themeData);
        initUI();
    }

    private JPanel createGeneralPanel(FontChooser chooser, ColorButton foreground) {
        // Initialises the color panel.
        JPanel colorPanel = new ProportionalGridPanel(2);
        colorPanel.add(createCaptionLabel("theme_editor.text"));
        colorPanel.add(foreground);

        // Wraps the color panel in a flow layout.
        JPanel flowPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        flowPanel.add(colorPanel);
        flowPanel.setBorder(BorderFactory.createTitledBorder(Translator.get("theme_editor.colors")));

        // Creates the general panel.
        YBoxPanel mainPanel = new YBoxPanel();
        mainPanel.add(chooser);
        mainPanel.addSpace(10);
        mainPanel.add(flowPanel);

        return mainPanel;
    }

    private JPanel createUsagePanel(FontChooser chooser, ColorButton foreground, ColorButton background, ColorButton border) {
        JPanel colorPanel = new ProportionalGridPanel(2);
        colorPanel.add(new JLabel());
        colorPanel.add(createCaptionLabel("theme_editor.color"));
        colorPanel.add(createCaptionLabel("theme_editor.background"));
        colorPanel.add(background);
        colorPanel.add(createCaptionLabel("theme_editor.border"));
        colorPanel.add(border);

        for (int i = 0; i < USAGE_COLOR_IDS.length; i++) {
            PreviewLabel previewLabel = new PreviewLabel();
            previewLabel.setOverlayUnderText(true);
            previewLabel.setTextPainted(true);
            foreground.addUpdatedPreviewComponent(previewLabel);
            background.addUpdatedPreviewComponent(previewLabel);
            border.addUpdatedPreviewComponent(previewLabel);
            addFontChooserListener(chooser, previewLabel);

            colorPanel.add(new JLabel(usageLabel(i)));
            colorPanel.add(new ColorButton(parent, themeData, USAGE_COLOR_IDS[i], PreviewLabel.OVERLAY_COLOR_PROPERTY_NAME, previewLabel));
            previewLabel.addPropertyChangeListener(this);
        }

        JPanel flowPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        flowPanel.add(colorPanel);

        return flowPanel;
    }

    private void addPreviewLabel(YBoxPanel panel, JLabel preview, String label, FontChooser chooser) {
        panel.add(new JLabel(label));

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.add(preview, BorderLayout.NORTH);
        panel.add(wrapper);

        addFontChooserListener(chooser, preview);
    }

    private JPanel createPreviewPanel(FontChooser fontChooser) {
        YBoxPanel previewPanel = new YBoxPanel();

        addPreviewLabel(previewPanel, normalPreview = new JLabel(Translator.get("status_bar.selected_files", "3", "14")), Translator.get("theme_editor.normal"), fontChooser);
        normalPreview.setForeground(themeData.getColor(ThemeData.STATUS_BAR_FOREGROUND_COLOR));

        for (int level = 0; level < USAGE_PERCENTAGES.length; level++) {
            var preview = new Preview(level);
            usagePreviews.add(preview);
            addPreviewLabel(previewPanel, preview, usageLabel(level), fontChooser);
        }

        previewPanel.setBorder(BorderFactory.createTitledBorder(Translator.get("preview")));

        Insets insets = previewPanel.getInsets();
        previewPanel.setInsets(new Insets(insets.top, insets.left + 8, insets.bottom, insets.right + 6));

        return previewPanel;
    }

    /**
     * Initialises the panel's UI.
     */
    private void initUI() {
        PreviewLabel previewLabel;
        PreviewLabel borderPreviewLabel;

        FontChooser fontChooser = createFontChooser(ThemeData.STATUS_BAR_FONT);

        // Initialises the foreground color button.
        ColorButton foreground = new ColorButton(parent, themeData, ThemeData.STATUS_BAR_FOREGROUND_COLOR, PreviewLabel.FOREGROUND_COLOR_PROPERTY_NAME, previewLabel = new PreviewLabel());
        previewLabel.setTextPainted(true);
        addFontChooserListener(fontChooser, previewLabel);
        previewLabel.addPropertyChangeListener(this);

        // Initialises the background and border color buttons.
        ColorButton background = new ColorButton(parent, themeData, ThemeData.STATUS_BAR_BACKGROUND_COLOR, PreviewLabel.BACKGROUND_COLOR_PROPERTY_NAME, previewLabel = new PreviewLabel());
        ColorButton border = new ColorButton(parent, themeData, ThemeData.STATUS_BAR_BORDER_COLOR, PreviewLabel.BORDER_COLOR_PROPERTY_NAME, borderPreviewLabel = new PreviewLabel());

        // Initialises the background color preview.
        previewLabel.setTextPainted(true);
        foreground.addUpdatedPreviewComponent(previewLabel);
        border.addUpdatedPreviewComponent(previewLabel);
        addFontChooserListener(fontChooser, previewLabel);
        previewLabel.addPropertyChangeListener(this);

        // Initialises the border color preview.
        borderPreviewLabel.setTextPainted(true);
        foreground.addUpdatedPreviewComponent(borderPreviewLabel);
        background.addUpdatedPreviewComponent(borderPreviewLabel);
        addFontChooserListener(fontChooser, borderPreviewLabel);
        borderPreviewLabel.addPropertyChangeListener(this);

        JTabbedPane tabbedPane = new ThemedTabbedPane();
        tabbedPane.add(Translator.get("theme_editor.general"), createGeneralPanel(fontChooser, foreground));
        tabbedPane.add(Translator.get("theme_editor.disk_usage"), createUsagePanel(fontChooser, foreground, background, border));


        // Main layout.
        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.add(tabbedPane, BorderLayout.CENTER);
        mainPanel.add(createPreviewPanel(fontChooser), BorderLayout.EAST);

        // Aligns everything north.
        setLayout(new BorderLayout());
        add(mainPanel, BorderLayout.NORTH);
    }


    // - Modification management ---------------------------------------------------------
    // -----------------------------------------------------------------------------------
    /**
     * Ignored.
     */
    @Override
    public void commit() {}



    // - Property listening --------------------------------------------------------------
    // -----------------------------------------------------------------------------------
    /**
     * Refreshes the UI depending on the property event.
     */
    public void propertyChange(PropertyChangeEvent event) {
        switch (event.getPropertyName()) {
        case PreviewLabel.BACKGROUND_COLOR_PROPERTY_NAME:
        case PreviewLabel.BORDER_COLOR_PROPERTY_NAME:
        case PreviewLabel.OVERLAY_COLOR_PROPERTY_NAME:
            usagePreviews.forEach(Preview::repaint);
            break;
        case PreviewLabel.FOREGROUND_COLOR_PROPERTY_NAME:
            Color color = themeData.getColor(ThemeData.STATUS_BAR_FOREGROUND_COLOR);
            usagePreviews.forEach(preview -> preview.setForeground(color));
            normalPreview.setForeground(color);
            break;
        default:
            break;
        }
    }

    private class Preview extends JLabel {
        private final int level;

        Preview(int level) {
            super(Translator.get("status_bar.disk_usage",
                    SizeFormat.format(TOTAL_SIZE * USAGE_PERCENTAGES[level] / 100, StatusBar.VOLUME_INFO_SIZE_FORMAT),
                    SizeFormat.format(TOTAL_SIZE, StatusBar.VOLUME_INFO_SIZE_FORMAT)), CENTER);
            this.level = level;
            setBorder(BorderFactory.createEmptyBorder(0, 3, 5, 3));
            setForeground(themeData.getColor(ThemeData.STATUS_BAR_FOREGROUND_COLOR));
        }

        @Override
        protected void paintComponent(Graphics g) {
            g.setColor(themeData.getColor(ThemeData.STATUS_BAR_BACKGROUND_COLOR));
            g.fillRect(0, 0, getWidth(), getHeight());
            super.paintComponent(g);

            int width = Math.max(0, getWidth() - 6);
            int y = getHeight() - 4;
            g.setColor(themeData.getColor(ThemeData.STATUS_BAR_BORDER_COLOR));
            g.fillRect(3, y, width, 3);
            g.setColor(themeData.getColor(USAGE_COLOR_IDS[level]));
            g.fillRect(3, y, width * USAGE_PERCENTAGES[level] / 100, 3);
        }
    }
}
