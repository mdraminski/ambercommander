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

package com.mucommander.ui.dialog.customization;

import com.mucommander.commons.util.ui.layout.YBoxPanel;
import com.mucommander.desktop.ActionType;
import com.mucommander.translator.Translator;
import com.mucommander.ui.action.ActionId;
import com.mucommander.ui.action.ActionManager;
import com.mucommander.ui.action.ActionProperties;
import com.mucommander.ui.main.MainFrame;
import com.mucommander.ui.main.commandbar.CommandBarAttributes;
import com.mucommander.ui.main.commandbar.CommandBarButtonForDisplay;
import com.mucommander.ui.main.commandbar.CommandBarIO;
import com.mucommander.ui.text.RecordingKeyStrokeTextField;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

import static com.mucommander.ui.dialog.customization.CommandBarLayout.Row.ALTERNATE;
import static com.mucommander.ui.dialog.customization.CommandBarLayout.Row.AVAILABLE;
import static com.mucommander.ui.dialog.customization.CommandBarLayout.Row.REGULAR;

/**
 * Dialog used to customize the command-bar.
 * 
 * @author Arik Hadas
 */
public class CommandBarDialog extends CustomizeDialog {
	
    private CommandBarLayout layout;
    private CommandBarDrag.ButtonList available, regular, alternate;
    private RecordingKeyStrokeTextField modifierField;
    private static final int MODIFIER_FIELD_MAX_LENGTH = 6;

    public CommandBarDialog(MainFrame mainFrame) {
        super(mainFrame.getJFrame(), ActionProperties.getActionLabel(ActionType.CustomizeCommandBar));
    }

    @Override
    protected void componentChanged() {
        setCommitButtonsEnabled(!layout.regular.isEmpty() && (
                !layout.regular.equals(Arrays.asList(CommandBarAttributes.getActions()))
                || !layout.alternate.equals(Arrays.asList(CommandBarAttributes.getAlternateActions()))
                || !modifierField.getKeyStroke().equals(CommandBarAttributes.getModifier())));
    }

    @Override
    protected void commit() {
        CommandBarAttributes.setAttributes(layout.regular.toArray(ActionId[]::new),
                layout.alternate.toArray(ActionId[]::new), modifierField.getKeyStroke());
        CommandBarIO.setModified();
    }

    @Override
    protected JPanel createCustomizationPanel() {
        layout = new CommandBarLayout(CommandBarAttributes.getActions(), CommandBarAttributes.getAlternateActions());
        Map<ActionId, CommandBarButtonForDisplay> buttons = new HashMap<>();
        for (ActionId id : ActionManager.getActionIds()) {
            if (!ActionProperties.getActionDescriptor(id).isParameterized())
                buttons.put(id, CommandBarButtonForDisplay.create(id));
        }
        // Keep configured actions available even if they were not in the default pool.
        for (ActionId id : layout.regular)
            buttons.computeIfAbsent(id, CommandBarButtonForDisplay::create);
        for (ActionId id : layout.alternate)
            if (id != null)
                buttons.computeIfAbsent(id, CommandBarButtonForDisplay::create);

        var sorted = buttons.keySet().stream()
                .sorted(Comparator.comparing(id -> buttons.get(id).getText(), Comparator.nullsLast(String::compareTo)))
                .collect(Collectors.toList());
        Runnable refresh = () -> {
            available.setListData(sorted.stream().filter(id -> !layout.regular.contains(id)
                    && !layout.alternate.contains(id)).toArray(ActionId[]::new));
            regular.setListData(layout.regular.isEmpty() ? new ActionId[1] : layout.regular.toArray(ActionId[]::new));
            alternate.setListData(layout.alternate.isEmpty() ? new ActionId[1] : layout.alternate.toArray(ActionId[]::new));
        };
        var drag = new CommandBarDrag(layout, () -> {
            refresh.run();
            componentChanged();
        });
        available = drag.new ButtonList(AVAILABLE, buttons);
        regular = drag.new ButtonList(REGULAR, buttons);
        alternate = drag.new ButtonList(ALTERNATE, buttons);
        refresh.run();

        JPanel panel = new JPanel(new BorderLayout());
        panel.add(createAvailableButtonsPanel(), BorderLayout.CENTER);
        panel.add(createCommandBarPanel(), BorderLayout.SOUTH);
        return panel;
    }

	protected JPanel createAvailableButtonsPanel() {
		JPanel panel = new JPanel(new GridLayout(1,0));
		panel.setBorder(BorderFactory.createTitledBorder(Translator.get("command_bar_customize_dialog.available_actions")));
		
		JScrollPane scrollPane = new JScrollPane(available, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		scrollPane.setBorder(null);
		panel.add(scrollPane);
		
		return panel;
	}
	
	private JPanel createCommandBarPanel() {
		YBoxPanel panel = new YBoxPanel();
		panel.setBorder(BorderFactory.createTitledBorder(Translator.get("preview")));
		
		panel.add(Box.createRigidArea(new Dimension(0, 5)));
		
		YBoxPanel listsPanel = new YBoxPanel();
		listsPanel.add(regular);
		listsPanel.add(alternate);

		JScrollPane scrollPane = new JScrollPane(listsPanel, JScrollPane.VERTICAL_SCROLLBAR_NEVER, JScrollPane.HORIZONTAL_SCROLLBAR_ALWAYS);
		scrollPane.setBorder(null);
		panel.add(scrollPane);

		panel.add(Box.createRigidArea(new Dimension(0, 5)));
		
		panel.add(new JLabel("(" + Translator.get("command_bar_dialog.help") + ")"));
		
		panel.add(Box.createRigidArea(new Dimension(0, 5)));
		
		JPanel modifierPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
		modifierField = new RecordingKeyStrokeTextField(MODIFIER_FIELD_MAX_LENGTH, CommandBarAttributes.getModifier()) {
			
			@Override
            public void setText(String t) {
				super.setText(t);
				componentChanged();
			}
			
			@Override
            public void keyPressed(KeyEvent e) {
				int pressedKeyCode = e.getKeyCode();
				// Accept modifier keys only
				if (pressedKeyCode == KeyEvent.VK_CONTROL || pressedKeyCode == KeyEvent.VK_ALT
						|| pressedKeyCode == KeyEvent.VK_META || pressedKeyCode == KeyEvent.VK_SHIFT)
					super.keyPressed(e);
			}
		};
		
		modifierPanel.add(new JLabel(Translator.get("command_bar_customize_dialog.modifier")));
		modifierPanel.add(modifierField);
		panel.add(modifierPanel);
		
		return panel;
	}
}
