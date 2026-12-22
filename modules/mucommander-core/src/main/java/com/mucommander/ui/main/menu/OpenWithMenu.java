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

package com.mucommander.ui.main.menu;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import javax.swing.Action;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mucommander.command.CommandManager;
import com.mucommander.command.CommandType;
import com.mucommander.commons.file.AbstractFile;
import com.mucommander.commons.util.ui.helper.MenuToolkit;
import com.mucommander.core.desktop.DesktopManager;
import com.mucommander.desktop.DesktopAdapter.OpenWithApplication;
import com.mucommander.translator.Translator;
import com.mucommander.ui.action.ActionManager;
import com.mucommander.ui.icon.SpinningDial;
import com.mucommander.ui.main.MainFrame;

/**
 * 'Open with' menu.
 * <p>
 * It contains entries from:
 * - command list (defined in custom .xml files)
 * - applications registered for the selected file on macOS, Windows and Linux
 *
 * Note that this class doesn't yet monitor modifications to the command list.
 * </p>
 * @author Nicolas Rinaudo
 */
public class OpenWithMenu extends JMenu {
    private final MainFrame mainFrame;

    private static final Logger LOGGER = LoggerFactory.getLogger(OpenWithMenu.class);
    private CompletableFuture<List<OpenWithApplication>> lookup;

    /**
     * Creates a new Open With menu (for contextual i.e. right click when selected file is known).
     *
     * @param frame the Main frame
     * @param selectedFile a selected/clicked file, can be null then no OS-specific apps will be added to the menu
     */
    public OpenWithMenu(MainFrame frame, AbstractFile selectedFile) {
        super(Translator.get("file_menu.open_with"));
        this.mainFrame = frame;
        refresh(selectedFile);
    }

    /**
     * Creates a new Open With menu (for Main Menu when selected file is not known yet).
     *
     * @param frame the Main frame
     */
    public OpenWithMenu(MainFrame frame) {
        this(frame, null);
    }

    private void populateRegisteredCommands() {
        CommandManager.commands().stream()
        .filter(command -> command.getType() == CommandType.NORMAL_COMMAND)
        .map(command -> ActionManager.getActionInstance(command, mainFrame))
        .forEach(this::add);
    }

    /**
     * Refreshes the menu contents with a new selected file information.
     * @param selectedFile the selected file, can be null;
     */
    public void refresh(AbstractFile selectedFile) {
        if (lookup != null) {
            lookup.cancel(false);
            lookup = null;
        }
        removeAll();
        populateRegisteredCommands();
        if (selectedFile != null && DesktopManager.supportsOpenWith(selectedFile))
            loadApplications(selectedFile);
        setEnabled(getItemCount() > 0);
    }

    @Override
    public final JMenuItem add(Action a) {
        JMenuItem item = super.add(a);
        MenuToolkit.configureActionMenuItem(item);
        return item;
    }

    private void loadApplications(AbstractFile file) {
        if (getItemCount() > 0)
            addSeparator();
        var loading = super.add(Translator.get("file_menu.loading") + "...");
        var spinner = new SpinningDial();
        loading.setDisabledIcon(spinner);
        loading.setIcon(spinner);
        loading.setEnabled(false);
        spinner.setAnimated(true);

        // Post the completed list directly to Swing, without SwingWorker's batching delay.
        var request = CompletableFuture.supplyAsync(() -> DesktopManager.getOpenWithApplications(file));
        lookup = request;
        request.whenCompleteAsync((apps, error) -> {
            spinner.setAnimated(false);
            if (lookup != request)
                return;
            lookup = null;
            if (error == null)
                addApplications(apps);
            else
                LOGGER.warn("Could not load Open With applications", error);

            // Keep the popup nonempty while replacing the placeholder, including on failure.
            var other = super.add(Translator.get("file_menu.open_with_other"));
            other.addActionListener(e -> DesktopManager.chooseApplication(mainFrame.getJFrame(), file));
            remove(loading);
            var popup = getPopupMenu();
            popup.revalidate();
            if (popup.isVisible()) {
                popup.pack();
                popup.repaint();
            }
        }, SwingUtilities::invokeLater);
    }

    private void addApplications(List<OpenWithApplication> apps) {
        for (var app : apps) {
            String name = app.isDefault ? Translator.get("file_menu.open_with_default", app.name) : app.name;
            var item = super.add(new JMenuItem(name, app.icon));
            item.addActionListener(e -> app.open.accept(mainFrame.getJFrame()));
            if (app.isDefault && apps.size() > 1)
                addSeparator();
        }
        if (!apps.isEmpty())
            addSeparator();
    }
}
