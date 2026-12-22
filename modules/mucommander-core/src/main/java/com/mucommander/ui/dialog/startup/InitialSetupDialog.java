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

package com.mucommander.ui.dialog.startup;

import com.mucommander.RuntimeConstants;
import com.mucommander.ui.icon.IconManager;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.UIManager;

import com.mucommander.commons.util.ui.dialog.FocusDialog;
import com.mucommander.commons.util.ui.layout.YBoxPanel;
import com.mucommander.conf.MuConfigurations;
import com.mucommander.conf.MuPreference;
import com.mucommander.conf.MuPreferences;
import com.mucommander.translator.Translator;
import com.mucommander.ui.main.WindowManager;
import com.mucommander.ui.theme.Theme;
import com.mucommander.ui.theme.ThemeManager;

/**
 * Dialog box allowing users to select misc. setup options for muCommander.
 * @author Nicolas Rinaudo
 */
public class InitialSetupDialog extends FocusDialog implements ActionListener {
    // - Instance fields -----------------------------------------------------------------
    // -----------------------------------------------------------------------------------
    /** All available look and feels. */
    private UIManager.LookAndFeelInfo lfInfo[];
    /** Used to select a startup theme. */
    private JComboBox<Theme> themeComboBox;
    /** Used to select a look and feel. */
    private JComboBox<String> lfComboBox;
    /** Used to select an icon style. */
    private JComboBox<String> iconStyleComboBox;
    /** Used to validate the user's choice. */
    private JButton   okButton;



    // - Initialisation ------------------------------------------------------------------
    // -----------------------------------------------------------------------------------
    /**
     * Creates the dialog's theme panel.
     * @return the dialog's theme panel.
     */
    private JPanel createThemePanel() {
        // Initialises the theme panel.
        JPanel themePanel = new YBoxPanel(); // Theme panel.
        themePanel.setAlignmentX(LEFT_ALIGNMENT);
        themePanel.setBorder(BorderFactory.createTitledBorder(Translator.get("prefs_dialog.themes")));

        // Adds the panel description.
        JPanel tempPanel = new JPanel(new FlowLayout(FlowLayout.LEFT)); // Temporary panel used to hold the dialog's description.
        tempPanel.add(new JLabel(Translator.get("setup.theme") + ':'));
        themePanel.add(tempPanel);

        var themes = ThemeManager.getAvailableThemes();
        themes.sort(Theme.DISPLAY_ORDER);
        themeComboBox = new JComboBox<>(themes);
        themeComboBox.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                String name = value == null ? "" : ((Theme) value).getDisplayName();
                return super.getListCellRendererComponent(list, name, index, isSelected, cellHasFocus);
            }
        });
        themeComboBox.setSelectedItem(ThemeManager.getCurrentTheme());
        themeComboBox.addActionListener(this);
        themePanel.add(themeComboBox);

        return themePanel;
    }

    /**
     * Creates the dialog's look and feel panel.
     * @return the dialog's look and feel panel.
     */
    private JPanel createLookAndFeelPanel() {
        // Initialises the theme panel.
        JPanel lfPanel = new YBoxPanel(); // Look and feel panel.
        lfPanel.setAlignmentX(LEFT_ALIGNMENT);
        lfPanel.setBorder(BorderFactory.createTitledBorder(Translator.get("prefs_dialog.look_and_feel")));

        // Adds the panel description.
        JPanel tempPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));  // Temporary panel used to hold the dialog's description.
        tempPanel.add(new JLabel(Translator.get("setup.look_and_feel") + ':'));
        lfPanel.add(tempPanel);

        // Initializes the L&F combo box.
        lfComboBox = new JComboBox<>();
        lfInfo = UIManager.getInstalledLookAndFeels();
        String preferred = WindowManager.getPreferredLookAndFeel();
        int selectedIndex = 0;
        lfComboBox.addItem(Translator.get("prefs_dialog.theme_default_look_and_feel"));
        for (int i = 0; i < lfInfo.length; i++) {
            if (lfInfo[i].getClassName().equals(preferred)) {
                selectedIndex = i + 1;
            }
            lfComboBox.addItem(lfInfo[i].getName());
        }
        lfComboBox.setSelectedIndex(selectedIndex);
        lfComboBox.addActionListener(this);
        lfPanel.add(lfComboBox);

        return lfPanel;
    }

    private JPanel createIconStylePanel() {
        String title = Translator.get("prefs_dialog.icon_style");
        var panel = new YBoxPanel();
        panel.setAlignmentX(LEFT_ALIGNMENT);
        panel.setBorder(BorderFactory.createTitledBorder(title));

        iconStyleComboBox = new JComboBox<>(new String[] {
                Translator.get("prefs_dialog.icons_flat"), Translator.get("prefs_dialog.icons_colorful")
        });
        iconStyleComboBox.getAccessibleContext().setAccessibleName(title);
        boolean colorful = MuConfigurations.getPreferences().getVariable(
                MuPreference.COLORFUL_ICONS, MuPreferences.DEFAULT_COLORFUL_ICONS);
        iconStyleComboBox.setSelectedIndex(colorful ? 1 : 0);
        iconStyleComboBox.addActionListener(this);
        panel.add(iconStyleComboBox);
        return panel;
    }

    /**
     * Creates the dialog's main panel.
     * @return the dialog's main panel.
     */
    private JPanel createMainPanel() {
        YBoxPanel mainPanel;
        JPanel    okPanel;

        mainPanel   = new YBoxPanel();
        JLabel branding = new JLabel(RuntimeConstants.APP_NAME,
                IconManager.getIcon(IconManager.MUCOMMANDER_ICON_SET, "icon48_24.png"), JLabel.LEADING);
        branding.setIconTextGap(12);
        branding.setFont(branding.getFont().deriveFont(java.awt.Font.BOLD, 20f));
        mainPanel.add(branding);
        mainPanel.addSpace(12);
        mainPanel.add(new JLabel(Translator.get("setup.intro")));
        mainPanel.addSpace(10);
        mainPanel.add(createThemePanel());
        mainPanel.addSpace(10);
        mainPanel.add(createLookAndFeelPanel());
        mainPanel.addSpace(10);
        mainPanel.add(createIconStylePanel());
        mainPanel.addSpace(10);

        okPanel = new JPanel();
        okPanel.setLayout(new FlowLayout(FlowLayout.TRAILING));
        okPanel.add(okButton = new JButton(Translator.get("ok")));
        okButton.addActionListener(this);

        mainPanel.add(okPanel);

        return mainPanel;
    }

    /**
     * Creates a new InitialSetupDialog.
     * @param owner dialog's owner.
     */
    public InitialSetupDialog(Frame owner) {
        super(owner, Translator.get("setup.title"), owner);

        getContentPane().add(createMainPanel(), BorderLayout.CENTER);
        setResizable(false);
        setInitialFocusComponent(themeComboBox);
        setKeyboardDisposalEnabled(false);
        getRootPane().setDefaultButton(okButton);
    }


    private String getSelectedLookAndFeel() {
        int index = lfComboBox.getSelectedIndex();
        return index > 0 ? lfInfo[index - 1].getClassName() : MuPreferences.THEME_DEFAULT_LOOK_AND_FEEL;
    }

    private void applyIconStyle() {
        boolean colorful = iconStyleComboBox.getSelectedIndex() == 1;
        MuConfigurations.getPreferences().setVariable(MuPreference.COLORFUL_ICONS, colorful);
        IconManager.setColorfulIcons(colorful);
    }

    // - ActionListener code -------------------------------------------------------------
    // -----------------------------------------------------------------------------------
    public void actionPerformed(ActionEvent e) {
        if(e.getSource() == themeComboBox)
            ThemeManager.setCurrentTheme((Theme)themeComboBox.getSelectedItem());
        else if(e.getSource() == lfComboBox)
            MuConfigurations.getPreferences().setVariable(MuPreference.LOOK_AND_FEEL, getSelectedLookAndFeel());
        else if(e.getSource() == iconStyleComboBox)
            applyIconStyle();
        else if(e.getSource() == okButton) {
            ThemeManager.setCurrentTheme((Theme)themeComboBox.getSelectedItem());
            MuConfigurations.getPreferences().setVariable(MuPreference.LOOK_AND_FEEL, getSelectedLookAndFeel());
            applyIconStyle();
            dispose();
        }
    }
}
