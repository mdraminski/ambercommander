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

package com.mucommander.ui.main.tabs;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.basic.BasicButtonUI;

import com.mucommander.ui.icon.IconManager;
import com.mucommander.ui.main.FolderPanel;
import com.mucommander.ui.theme.UiScale;

/**
* This panel is the header of the presented tabs under Java 1.6 and above.
* The panel contains a button for closing the tab.
* 
* @author Arik Hadas, Maxence Bernard
*/
public class FileTableTabHeader extends JPanel implements ActionListener {
	
	private FolderPanel folderPanel;
	
	private JLabel lockedIcon;
    private final JLabel titleLabel;

	private static final String CLOSE_ICON_NAME = "close.svg";
    private static final int CLOSE_ICON_SIZE = 12;
    
    public static final String LOCKED_ICON_NAME = "lock.svg";
    public static final int LOCKED_ICON_SIZE = 12;

    FileTableTabHeader(FolderPanel folderPanel, boolean closable, FileTableTab tab) {
        super(new GridBagLayout());

        this.folderPanel = folderPanel;
        setOpaque(false);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.LINE_START;
        gbc.gridy = 0;

        // Locked tab icon
        lockedIcon = new LockedIcon();
        gbc.weightx = 0;    // required otherwise extra width may be redistributed around the button
        gbc.gridx = 0;
        lockedIcon.setVisible(false);
        add(lockedIcon, gbc);
        
        // Label
        titleLabel = new JLabel() {
            @Override
            public void updateUI() {
                super.updateUI();
                Font font = UIManager.getFont("Label.font");
                if (font != null) {
                    setFont(font.deriveFont(Math.max(1f, font.getSize2D() - UiScale.scale(2))));
                }
            }

            @Override
            public Color getForeground() {
                Color selected = selectedTabForeground();
                return selected == null ? super.getForeground() : selected;
            }
        };
        // Add extra space between the label and the button
        titleLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 5));
        gbc.weightx = 1;
        gbc.gridx = 1;
        add(titleLabel, gbc);

        if (closable && !tab.isLocked()) {
        	// Close tab button
        	JButton closeButton = new CloseButton();
        	closeButton.addActionListener(this);
        	gbc.weightx = 1;    // required otherwise extra width may be redistributed around the button
        	gbc.gridx = 2;
        	add(closeButton, gbc);
        }

        setText(tab.getDisplayableTitle());
        
        lockedIcon.setVisible(tab.isLocked());
    }

    private void setText(String text) {
        // Truncate the title if it is too long.
        // Note: 31 is the maximum title length displayed in tabs by Firefox and Safari at the time of this writing
        if(text.length()>31)
            text = text.substring(0, 32) + "…";

        titleLabel.setText(text);

    	validate();
    }
    
    private Color selectedTabForeground() {
        Color foreground = UIManager.getColor("AmberCommander.aquaSelectedTabForeground");
        if (foreground == null) {
            return null;
        }
        var tabs = (FileTableTabbedPane) SwingUtilities.getAncestorOfClass(FileTableTabbedPane.class, this);
        int selected = tabs == null ? -1 : tabs.getSelectedIndex();
        return selected >= 0 && selected < tabs.getTabCount() && tabs.getTabComponentAt(selected) == this
                ? foreground : null;
    }

    /********************************
	 * ActionListener Implementation
	 ********************************/
    
	public void actionPerformed(ActionEvent e) {
    	folderPanel.getTabs().close(this);
	}
    
    /**************************************************
	 * Buttons which are presented in the tab's header
	 **************************************************/
    private class CloseButton extends JButton {
        private final JLabel iconPaintSource = new JLabel();
        private Icon aquaIcon;

        public CloseButton() {
            setPreferredSize(new Dimension(CLOSE_ICON_SIZE, CLOSE_ICON_SIZE));
            //Make the button looks the same for all Laf's
            setUI(new BasicButtonUI());
            //Make it transparent
            setContentAreaFilled(false);
            //No need to be focusable
            setFocusable(false);
            setBorderPainted(false);
            Icon closeIcon = IconManager.getMonochromeIcon(
                    IconManager.getSvgIcon(IconManager.COMMON_ICON_SET, CLOSE_ICON_NAME, CLOSE_ICON_SIZE));
            setIcon(closeIcon);
            if (closeIcon != null) {
                aquaIcon = new Icon() {
                    @Override
                    public int getIconWidth() {
                        return closeIcon.getIconWidth();
                    }

                    @Override
                    public int getIconHeight() {
                        return closeIcon.getIconHeight();
                    }

                    @Override
                    public void paintIcon(Component component, Graphics graphics, int x, int y) {
                        if (selectedTabForeground() == null) {
                            paintCloseBackground(graphics, x, y);
                        }
                        iconPaintSource.setForeground(UIManager.getColor("AmberCommander.aquaSelectedTabForeground"));
                        closeIcon.paintIcon(iconPaintSource, graphics, x, y);
                    }
                };
            }
            //Making nice rollover effect
            setRolloverEnabled(true);
        }


        @Override
        public Icon getIcon() {
            return aquaIcon != null && UIManager.getColor("AmberCommander.aquaTabCloseBackground") != null
                    ? aquaIcon : super.getIcon();
        }

        private void paintCloseBackground(Graphics graphics, int x, int y) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(UIManager.getColor("AmberCommander.aquaTabCloseBackground"));
                g.fillRoundRect(x + 1, y + 1, CLOSE_ICON_SIZE - 2, CLOSE_ICON_SIZE - 2, 4, 4);
            } finally {
                g.dispose();
            }
        }

        // Remove default insets
        @Override
        public Insets getInsets() {
            return new Insets(0,0,0,0);
        }

        @Override
        public Color getForeground() {
            Color foreground = UIManager.getColor("TabbedPane.foreground");
            return foreground == null ? super.getForeground() : foreground;
        }

        // Keep the compact transparent button UI when changing themes.
        @Override
        public void updateUI() {
        }
    }
    
    private class LockedIcon extends JLabel {
   	 
        public LockedIcon() {
            super(IconManager.getSvgIcon(IconManager.COMMON_ICON_SET, LOCKED_ICON_NAME, LOCKED_ICON_SIZE));
            setPreferredSize(new Dimension(LOCKED_ICON_SIZE, LOCKED_ICON_SIZE));
            //No need to be focusable
            setFocusable(false);
        }

        // Remove default insets
        @Override
        public Insets getInsets() {
            return new Insets(0,0,0,0);
        }
    }
}
