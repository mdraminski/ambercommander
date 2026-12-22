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

package com.mucommander.ui.main.commandbar;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;

import javax.swing.AbstractButton;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.LookAndFeel;
import javax.swing.ImageIcon;
import javax.swing.UIManager;
import javax.swing.plaf.BorderUIResource;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicGraphicsUtils;

import com.formdev.flatlaf.FlatClientProperties;

import com.mucommander.commons.conf.ConfigurationEvent;
import com.mucommander.commons.conf.ConfigurationListener;
import com.mucommander.commons.runtime.OsFamily;
import com.mucommander.conf.MuConfigurations;
import com.mucommander.conf.MuPreference;
import com.mucommander.conf.MuPreferences;
import com.mucommander.translator.Translator;
import com.mucommander.ui.action.ActionId;
import com.mucommander.ui.action.ActionManager;
import com.mucommander.ui.action.MuAction;
import com.mucommander.ui.action.impl.CloseWindowAction;
import com.mucommander.ui.action.impl.MkdirAction;
import com.mucommander.ui.action.impl.RefreshAction;
import com.mucommander.ui.action.impl.ToggleTerminalAction;
import com.mucommander.ui.button.NonFocusableButton;
import com.mucommander.ui.icon.IconManager;
import com.mucommander.ui.main.MainFrame;
import com.mucommander.ui.text.KeyStrokeUtils;
import com.mucommander.ui.theme.UiScale;

/**
 * Button that located in command-bar.
 * Button in command-bar are associated with an MuAction and could have an alternative action,
 * i.e an action that would replace the regular button's action when a modifier key is pressed.
 * 
 * @author Arik Hadas
 */
public class CommandBarButton extends NonFocusableButton implements ConfigurationListener {

	/** ID of the button's action */
	private ActionId actionId;
    private String fullLabel;
    private String compactLabel;
    private String shortcutLabel;
	
	/** Current icon scale factor */
    // The math.max(1.0f, ...) part is to workaround a bug which cause(d) this value to be set to 0.0 in the configuration file.
    protected static float scaleFactor = Math.max(1.0f, MuConfigurations.getPreferences().getVariable(MuPreference.COMMAND_BAR_ICON_SCALE,
                                                                        MuPreferences.DEFAULT_COMMAND_BAR_ICON_SCALE));
	
    public static CommandBarButton create(ActionId actionId, MainFrame mainFrame) {
		return actionId == null ? null : new CommandBarButton(actionId, mainFrame);
	}
	
	protected CommandBarButton(ActionId actionId, MainFrame mainFrame) {
        if(OsFamily.MAC_OS.isCurrent()) {
            putClientProperty("JComponent.sizeVariant", "small");
            putClientProperty("JButton.buttonType", "textured");
        }
        else {
            setMargin(new Insets(3,4,3,4));
        }
        
        putClientProperty(FlatClientProperties.STYLE_CLASS, "amberCommandBar");
        this.actionId = actionId;
        
        setButtonAction(actionId, mainFrame);
        
        // For Mac OS X whose default minimum width for buttons is enormous
        setMinimumSize(new Dimension(40, (int) getPreferredSize().getHeight()));
        
        // Listen to configuration changes to reload command bar buttons when icon size has changed
        MuConfigurations.addPreferencesListener(this);
	}
	
	/**
     * Sets the given button's action, custom label showing the accelerator and icon taking into account the scale factor.
     */
	public void setButtonAction(ActionId actionId, MainFrame mainFrame) {
    	MuAction action = ActionManager.getActionInstance(actionId, mainFrame);
    	
    	setAction(action);
    	
        updateIcon(action.getIcon());
	}

    @Override
    public void updateUI() {
        super.updateUI();
        if (UIManager.getInt("AmberCommander.commandBarGap") > 0) {
            setContentAreaFilled(true);
            if (UIManager.getColor("AmberCommander.commandBar.foreground") != null) {
                setUI(new ThemedCommandButtonUI());
            }
        }
        // Aqua can keep a concrete font for the small variant across delegate changes.
        setFont(UIManager.getFont("Button.font"));
    }

    private void updateIcon(ImageIcon source) {
        ImageIcon icon = IconManager.getScaledIcon(source, scaleFactor);
        setIcon(icon);
        setDisabledIcon(IconManager.isVectorIcon(icon) ? icon : null);
    }

    @Override
    public void setText(String text) {
        MuAction action = (MuAction) getAction();
        String shortcut = action == null ? null : action.getAcceleratorText();
        if (action instanceof ToggleTerminalAction) {
            text = Translator.get("terminal");
            if (action.getAlternateAccelerator() != null) {
                shortcut = KeyStrokeUtils.getKeyStrokeDisplayableRepresentation(action.getAlternateAccelerator());
            }
        } else if (action instanceof MkdirAction) {
            text = Translator.get("command_bar.new_folder");
        } else if (action instanceof CloseWindowAction) {
            text = Translator.get("close");
        }
        String suffix = shortcut == null ? "" : " [" + shortcut + ']';
        if (action instanceof MkdirAction || action instanceof ToggleTerminalAction
                || action instanceof RefreshAction || action instanceof CloseWindowAction) {
            fullLabel = text + suffix;
            compactLabel = action instanceof MkdirAction ? Translator.get("command_bar.new_folder_compact") + suffix : null;
            shortcutLabel = suffix.stripLeading();
            fitLabel();
        } else {
            fullLabel = null;
            super.setText(shortcut == null ? text : text + suffix);
        }
    }

    void fitLabel() {
        if (fullLabel == null) {
            return;
        }
        var insets = getInsets();
        int available = getWidth() - insets.left - insets.right;
        if (getIcon() != null) {
            available -= getIcon().getIconWidth() + getIconTextGap();
        }
        String text = fullLabel;
        if (getWidth() > 0 && getFont() != null) {
            var metrics = getFontMetrics(getFont());
            if (metrics.stringWidth(text) > available) {
                text = compactLabel != null && metrics.stringWidth(compactLabel) <= available ? compactLabel : shortcutLabel;
            }
        }
        super.setText(text);
        setToolTipText(fullLabel);
    }

    @Override
    protected void actionPropertyChanged(Action action, String propertyName) {
        super.actionPropertyChanged(action, propertyName);
        if (Action.ACCELERATOR_KEY.equals(propertyName)
                || (action instanceof ToggleTerminalAction && MuAction.ALTERNATE_ACCELERATOR_PROPERTY_KEY.equals(propertyName))) {
            setText((String) action.getValue(Action.NAME));
        }
    }

    /** Keeps command buttons themed when the selected look and feel uses its own painters. */
    private static class ThemedCommandButtonUI extends BasicButtonUI {
        @Override
        protected void installDefaults(AbstractButton button) {
            super.installDefaults(button);
            LookAndFeel.installProperty(button, "opaque", false);
            int vertical = UiScale.scale(4);
            int horizontal = UiScale.scale(8);
            button.setBorder(new BorderUIResource.EmptyBorderUIResource(vertical, horizontal, vertical, horizontal));
            button.setForeground(color("foreground"));
            button.setRolloverEnabled(true);
        }

        @Override
        public void paint(Graphics graphics, JComponent component) {
            AbstractButton button = (AbstractButton) component;
            var model = button.getModel();
            boolean hovered = model.isRollover() || model.isPressed();
            Color background = !button.isEnabled() ? color("disabledBackground")
                    : model.isPressed() ? color("pressedBackground")
                    : hovered ? color("hoverBackground") : color("background");
            Color border = !button.isEnabled() ? color("disabledBorderColor")
                    : hovered ? color("hoverBorderColor") : color("borderColor");

            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(background);
                g.fillRoundRect(0, 0, button.getWidth() - 1, button.getHeight() - 1, 8, 8);
                g.setColor(border);
                g.drawRoundRect(0, 0, button.getWidth() - 1, button.getHeight() - 1, 8, 8);
            } finally {
                g.dispose();
            }
            super.paint(graphics, component);
        }

        @Override
        protected void paintText(Graphics graphics, AbstractButton button, Rectangle bounds, String text) {
            graphics.setColor(button.isEnabled() ? button.getForeground() : color("disabledText"));
            BasicGraphicsUtils.drawStringUnderlineCharAt(graphics, text, button.getDisplayedMnemonicIndex(),
                    bounds.x, bounds.y + graphics.getFontMetrics().getAscent());
        }

        private static Color color(String key) {
            return UIManager.getColor("AmberCommander.commandBar." + key);
        }
    }

    /**
     * Return the id of the button's action
     * 
     * @return id of the button's action
     */
    public ActionId getActionId() {
    	return actionId;
    }
    
    ///////////////////////////////////
    // ConfigurationListener methods //
    ///////////////////////////////////

    /**
     * Listens to certain configuration variables.
     */
    public void configurationChanged(ConfigurationEvent event) {
        String var = event.getVariable();

        // Reload butons icon if the icon scale factor has changed
        if (var.equals(MuPreferences.COMMAND_BAR_ICON_SCALE)) {
            scaleFactor = event.getFloatValue();

            // Change the button's icon but NOT the action's icon which has to remain in its original non-scaled size
            updateIcon(((MuAction) getAction()).getIcon());
        }
    }
}
