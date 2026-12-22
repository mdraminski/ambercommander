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

package com.mucommander.ui.main.toolbar;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.util.Hashtable;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import javax.swing.Action;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JToolBar;
import javax.swing.UIManager;

import com.mucommander.commons.conf.ConfigurationEvent;
import com.mucommander.commons.conf.ConfigurationListener;
import com.mucommander.commons.file.FileURL;
import com.mucommander.commons.runtime.OsFamily;
import com.mucommander.commons.util.ui.button.RolloverButtonAdapter;
import com.mucommander.conf.MuConfigurations;
import com.mucommander.conf.MuPreference;
import com.mucommander.conf.MuPreferences;
import com.mucommander.core.desktop.DesktopManager;
import com.mucommander.desktop.ActionType;
import com.mucommander.translator.Translator;
import com.mucommander.ui.action.ActionId;
import com.mucommander.ui.action.ActionManager;
import com.mucommander.ui.action.MuAction;
import com.mucommander.ui.action.impl.GoBackAction;
import com.mucommander.ui.action.impl.GoForwardAction;
import com.mucommander.ui.action.impl.OpenLocationAction;
import com.mucommander.ui.button.NonFocusableButton;
import com.mucommander.ui.button.PopupButton;
import com.mucommander.ui.icon.IconManager;
import com.mucommander.ui.main.MainFrame;

/**
 * This class is the icon toolbar attached to a MainFrame, triggering events when buttons are clicked.
 *
 * @author Maxence Bernard, Arik Hadas
 */
public class ToolBar extends JToolBar implements ConfigurationListener, MouseListener, ToolBarAttributesListener {

    private MainFrame mainFrame;
    private final Map<JButton, MuAction> toolbarActions = new HashMap<>();
    private final JButton moreButton = new JButton();
    private int firstHidden;
    private JPopupMenu overflowMenu;

    /** Holds a reference to the RolloverButtonAdapter instance so that it doesn't get garbage-collected */
    private RolloverButtonAdapter rolloverButtonAdapter;

    /** Dimension of button separators */
    private static final Dimension SEPARATOR_DIMENSION = new Dimension(10, 16);
    private static final Dimension COMPACT_SEPARATOR_DIMENSION = new Dimension(6, 16);

    /** Current icon scale value */
    // The math.max(1.0f, ...) part is to workaround a bug which cause(d) this value to be set to 0.0 in the configuration file.
    private static float scaleFactor = Math.max(1.0f, MuConfigurations.getPreferences().getVariable(MuPreference.TOOLBAR_ICON_SCALE,
                                                                        MuPreferences.DEFAULT_TOOLBAR_ICON_SCALE));


    /**
     * Creates a new toolbar and attaches it to the given frame.
     */
    public ToolBar(MainFrame mainFrame) {
        this.mainFrame = mainFrame;

        // Decoration properties
        setBorderPainted(false);
        setFloatable(false);
        putClientProperty("JToolBar.isRollover", Boolean.TRUE);

        // Listen to mouse events in order to popup a menu when toolbar is right-clicked
        addMouseListener(this);

        // Listen to configuration changes to reload toolbar buttons when icon size has changed
        MuConfigurations.addPreferencesListener(this);

        // Rollover-enable the button and hold a reference to the RolloverButtonAdapter instance so that it doesn't
        // get garbage-collected
        rolloverButtonAdapter = new RolloverButtonAdapter();

        String moreLabel = Translator.get("toolbar.more");
        moreButton.setToolTipText(moreLabel);
        moreButton.getAccessibleContext().setAccessibleName(moreLabel);
        moreButton.putClientProperty("JButton.segmentPosition", "only");
        moreButton.setContentAreaFilled(false);
        decorateButton(moreButton);
        setButtonIcon(moreButton, IconManager.getSvgIcon(IconManager.COMMON_ICON_SET, "toolbar-more.svg", 16));
        moreButton.addActionListener(event -> showOverflowMenu());
        addButtons(ToolBarAttributes.getActions());
        
        ToolBarAttributes.addToolBarAttributesListener(this);
    }
    
    private void addButtons(ActionId[] actionIds) {
        for (ActionId actionId : actionIds) {
            if(actionId==null)
                addSeparator(SEPARATOR_DIMENSION);
            else {
                // Get a MuAction instance
                MuAction action = ActionManager.getActionInstance(actionId, mainFrame);
                // Do not add buttons for actions that do not have an icon
                if (action != null && action.getIcon() != null) {
                    addButton(action);
                }
            }
        }

        firstHidden = getComponentCount();
        updateSegments(getComponents(), firstHidden);
        moreButton.setVisible(false);
        add(moreButton);
    }

    private static void updateSegments(Component[] components, int visibleCount) {
        if (!OsFamily.MAC_OS.isCurrent()) {
            return;
        }
        for (int i = 0; i < visibleCount; i++) {
            if (components[i] instanceof JButton) {
                boolean previous = i > 0 && components[i - 1] instanceof JButton;
                boolean next = i + 1 < visibleCount && components[i + 1] instanceof JButton;
                String position = previous ? (next ? "middle" : "last") : (next ? "first" : "only");
                ((JButton) components[i]).putClientProperty("JButton.segmentPosition", position);
            }
        }
    }

    /**
     * Adds a button to this toolbar using the given action.
     */
    private void addButton(MuAction action) {
        JButton button;

        if(action instanceof GoBackAction || action instanceof GoForwardAction)
            button = new HistoryPopupButton(action);
        else
            button = new NonFocusableButton(action);

        // Remove label
        button.setText(null);

        // Add tooltip using the action's label and accelerator
        String toolTipText = action.getLabel();
        String acceleratorText = action.getAcceleratorText();
        if(acceleratorText!=null)
            toolTipText += " ("+acceleratorText+")";
        button.setToolTipText(toolTipText);

        // Sets the button icon, taking into account the icon scale factor
        setButtonIcon(button);
        decorateButton(button);
        toolbarActions.put(button, action);
        add(button);
    }

    private void decorateButton(JButton button) {
        if(OsFamily.MAC_OS.isCurrent()) {
            button.putClientProperty("JButton.buttonType", "segmentedTextured");
            button.setRolloverEnabled(true);
        }
        // On other platforms, use a custom rollover effect
        else {
            // Init rollover
            RolloverButtonAdapter.setButtonDecoration(button);
            button.addMouseListener(rolloverButtonAdapter);
        }
    }

    /**
     * Sets the specified button's icon to the proper scale.
     *
     * @param button the button to update
     */
    private void setButtonIcon(JButton button) {
        // Note: the action's icon must not be changed and remain in its original, non-scaled size
        setButtonIcon(button, IconManager.getScaledIcon((ImageIcon)button.getAction().getValue(Action.SMALL_ICON), scaleFactor));
    }

    private void setButtonIcon(JButton button, ImageIcon icon) {
        if(!OsFamily.MAC_OS.isCurrent())     // Add padding around the icon so the button feels less crowded
            icon = IconManager.getPaddedIcon(icon, new Insets(3, 4, 3, 4));

        button.setIcon(icon);
        button.setDisabledIcon(IconManager.isVectorIcon(icon) ? icon : null);
        applyButtonSize(button, false);
        revalidate();
    }

    @Override
    public void doLayout() {
        var components = getComponents();
        int actionCount = components.length - 1; // More is always the last component.
        if (actionCount < 0 || getWidth() <= 0) {
            super.doLayout();
            return;
        }

        var insets = getInsets();
        int available = getWidth() - insets.left - insets.right;
        int normalWidth = 0;
        int compactWidth = 0;
        for (int i = 0; i < actionCount; i++) {
            normalWidth += itemWidth(components[i], false);
            compactWidth += itemWidth(components[i], true);
        }
        boolean compact = normalWidth > available;
        int visibleCount = actionCount;
        if (compact && compactWidth > available) {
            int budget = available - itemWidth(moreButton, true);
            int width = 0;
            visibleCount = 0;
            for (int i = 0; i < actionCount; i++) {
                width += itemWidth(components[i], true);
                if (width > budget) {
                    break;
                }
                // Don’t leave a trailing separator before the More button.
                if (components[i] instanceof JButton) {
                    visibleCount = i + 1;
                }
            }
        }

        for (int i = 0; i < actionCount; i++) {
            Component component = components[i];
            component.setVisible(i < visibleCount);
            if (component instanceof JButton) {
                applyButtonSize((JButton) component, compact);
            } else {
                var separator = (Separator) component;
                Dimension size = compact ? COMPACT_SEPARATOR_DIMENSION : SEPARATOR_DIMENSION;
                if (!size.equals(separator.getSeparatorSize())) {
                    separator.setSeparatorSize(size);
                }
            }
        }
        if (visibleCount != firstHidden) {
            closeOverflowMenu();
            updateSegments(components, visibleCount);
            firstHidden = visibleCount;
        }
        applyButtonSize(moreButton, true);
        moreButton.setVisible(visibleCount < actionCount);
        super.doLayout();
    }

    private static int itemWidth(Component component, boolean compact) {
        if (component instanceof JButton) {
            var button = (JButton) component;
            Dimension size = buttonSize(button, compact);
            return size == null ? button.getUI().getPreferredSize(button).width : size.width;
        }
        return (compact ? COMPACT_SEPARATOR_DIMENSION : SEPARATOR_DIMENSION).width;
    }

    private static Dimension buttonSize(JButton button, boolean compact) {
        var icon = button.getIcon();
        if (icon == null) {
            return null;
        }
        if ("Aqua".equals(UIManager.getLookAndFeel().getID())) {
            // Aqua can reinstall zero-inset toolbar borders when the look and feel changes.
            return new Dimension(icon.getIconWidth() + (compact ? 8 : 24), icon.getIconHeight() + 12);
        }
        if (compact) {
            Dimension normal = button.getUI().getPreferredSize(button);
            return new Dimension(Math.min(normal.width, icon.getIconWidth() + 8), normal.height);
        }
        return null;
    }

    private static void applyButtonSize(JButton button, boolean compact) {
        Dimension size = buttonSize(button, compact);
        Dimension configuredSize = button.isPreferredSizeSet() ? button.getPreferredSize() : null;
        if (!Objects.equals(size, configuredSize)) {
            button.setMinimumSize(size);
            button.setPreferredSize(size);
            button.setMaximumSize(size);
        }
    }

    private void showOverflowMenu() {
        closeOverflowMenu();
        var menu = new JPopupMenu();
        var components = getComponents();
        boolean separatorPending = false;
        for (int i = firstHidden; i < components.length - 1; i++) {
            MuAction action = toolbarActions.get(components[i]);
            if (action == null) {
                separatorPending = menu.getComponentCount() > 0;
            } else {
                if (separatorPending) {
                    menu.addSeparator();
                    separatorPending = false;
                }
                menu.add(new JMenuItem(action));
            }
        }
        if (menu.getComponentCount() > 0) {
            overflowMenu = menu;
            var size = menu.getPreferredSize();
            menu.show(moreButton, moreButton.getWidth() - size.width, moreButton.getHeight());
        }
    }

    private void closeOverflowMenu() {
        if (overflowMenu != null) {
            overflowMenu.setVisible(false);
            overflowMenu = null;
        }
    }

    ///////////////////////////////////
    // ConfigurationListener methods //
    ///////////////////////////////////

    /**
     * Listens to certain configuration variables.
     */
    public void configurationChanged(ConfigurationEvent event) {
        String var = event.getVariable();

        // Rescale buttons icon
        if (var.equals(MuPreferences.TOOLBAR_ICON_SCALE)) {
            scaleFactor = event.getFloatValue();
            toolbarActions.keySet().forEach(this::setButtonIcon);
        }
    }


    ///////////////////////////
    // MouseListener methods //
    ///////////////////////////

    public void mouseClicked(MouseEvent e) {
        Object source = e.getSource();

        // Right clicking on the toolbar brings up a popup menu
        if(source == this) {
            if (DesktopManager.isRightMouseButton(e)) {
                //			if (e.isPopupTrigger()) {	// Doesn't work under Mac OS X (CTRL+click doesn't return true)
                JPopupMenu popupMenu = new JPopupMenu();
                popupMenu.add(ActionManager.getActionInstance(ActionType.ToggleToolBar, mainFrame));
                popupMenu.show(this, e.getX(), e.getY());
                popupMenu.setVisible(true);
            }
        }
    }

    public void mouseEntered(MouseEvent e) {
        Object source = e.getSource();
        if(source instanceof JButton)
            ((JButton)source).setBorderPainted(true);
    }

    public void mouseExited(MouseEvent e) {
        Object source = e.getSource();
        if(source instanceof JButton)
            ((JButton)source).setBorderPainted(false);
    }

    public void mouseReleased(MouseEvent e) {
    }

    public void mousePressed(MouseEvent e) {
    }

    
    ///////////////////////////////////////
    // ToolBarAttributesListener methods //
    ///////////////////////////////////////
    
	public void toolBarActionsChanged() {
        closeOverflowMenu();
        removeAll();
        toolbarActions.clear();
        addButtons(ToolBarAttributes.getActions());
        revalidate();
        repaint();
	}

    /**
     * PopupButton used for 'Go back' and 'Go forward' actions which displays the list of back/forward folders in the
     * popup menu and allows to recall them by clicking on them.
     */
    private class HistoryPopupButton extends PopupButton {

        private MuAction action;

        private HistoryPopupButton(MuAction action) {
            super(action);
            this.action = action;
        }

        @Override
        public JPopupMenu getPopupMenu() {
            FileURL history[] = action instanceof GoBackAction?
                    mainFrame.getActivePanel().getFolderHistory().getBackFolders()
                    :mainFrame.getActivePanel().getFolderHistory().getForwardFolders();

            // If no back/forward folder, do not display popup menu
            if(history.length==0)
                return null;

            JPopupMenu popupMenu = new JPopupMenu();
            int historyLen = history.length;
            for(int i=0; i<historyLen; i++)
                popupMenu.add(new OpenLocationAction(mainFrame, new Hashtable<>(), history[i]));

            return popupMenu;
        }
    }
}
