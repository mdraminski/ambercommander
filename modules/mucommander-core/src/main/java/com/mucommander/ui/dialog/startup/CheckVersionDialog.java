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
import com.mucommander.VersionChecker;
import com.mucommander.conf.MuConfigurations;
import com.mucommander.conf.MuPreference;
import com.mucommander.conf.MuPreferences;
import com.mucommander.core.desktop.DesktopManager;
import com.mucommander.translator.Translator;
import com.mucommander.ui.dialog.DialogAction;
import com.mucommander.ui.dialog.InformationDialog;
import com.mucommander.ui.dialog.QuestionDialog;
import com.mucommander.ui.layout.InformationPane;
import com.mucommander.ui.main.MainFrame;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.JCheckBox;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * This class takes care of retrieving the information about the latest AmberCommander version from a remote server and
 * displaying the result to the end user.
 *
 * @author Maxence Bernard
 */
public class CheckVersionDialog extends QuestionDialog implements Runnable {
    private static final Logger LOGGER = LoggerFactory.getLogger(CheckVersionDialog.class);

    /**
     * Parent MainFrame instance
     */
    private final MainFrame mainFrame;

    /**
     * true if the user manually clicked on the 'Check for updates' menu item,
     * false if the update check was automatically triggered on startup
     */
    private final boolean userInitiated;

    /**
     * Dialog's width has to be at least 240
     */
    private final static Dimension MINIMUM_DIALOG_DIMENSION = new Dimension(320, 0);

    public enum CheckVersionAction implements DialogAction {

        OK(Translator.get("ok")),
        VIEW_RELEASE(Translator.get("version_dialog.view_release")),
        OPEN_RELEASES(Translator.get("version_dialog.open_releases"));

        private final String actionName;

        CheckVersionAction(String actionName) {
            this.actionName = actionName;
        }

        @Override
        public String getActionName() {
            return actionName;
        }
    }

    /**
     * Checks for updates and notifies the user of the outcome. The check itself is performed in a separate thread
     * to prevent the app from waiting for the request's result.
     *
     * @param userInitiated true if the user manually clicked on the 'Check for updates' menu item,
     *                      false if the update check was automatically triggered on startup. If the check was automatically triggered,
     *                      the user won't be notified if there is no new version (current version is the latest).
     */
    public CheckVersionDialog(MainFrame mainFrame, boolean userInitiated) {
        super(mainFrame.getJFrame(), "", mainFrame.getJFrame());
        this.mainFrame = mainFrame;
        this.userInitiated = userInitiated;

        // Do all the hard work in a separate thread
        new Thread(this, "CheckVersionDialog").start();
    }


    /**
     * Checks for updates and notifies the user of the outcome.
     */
    @Override
    public void run() {
        try {
            var version = VersionChecker.getInstance();
            if (version.isNewVersionAvailable()) {
                SwingUtilities.invokeLater(() -> showResult("version_dialog.new_version_title", null,
                        version.getDownloadURL(), CheckVersionAction.VIEW_RELEASE, version.getReleaseVersion()));
            } else if (userInitiated) {
                publishResult("version_dialog.no_new_version_title", "version_dialog.no_new_version", null, null);
            } else {
                SwingUtilities.invokeLater(this::dispose);
            }
        } catch (VersionChecker.NoPublishedReleaseException e) {
            if (userInitiated) {
                publishResult("version_dialog.no_release_title", "version_dialog.no_release", null, null);
            } else {
                SwingUtilities.invokeLater(this::dispose);
            }
        } catch (Exception e) {
            LOGGER.debug("Could not check for AmberCommander updates", e);
            if (userInitiated) {
                publishResult("version_dialog.not_available_title", null, VersionChecker.RELEASES_URL,
                        CheckVersionAction.OPEN_RELEASES);
            } else {
                SwingUtilities.invokeLater(this::dispose);
            }
        }
    }

    private void publishResult(String titleKey, String messageKey, String url, CheckVersionAction secondaryAction) {
        SwingUtilities.invokeLater(() -> showResult(titleKey, messageKey, url, secondaryAction, null));
    }

    private void showResult(String titleKey, String messageKey, String url,
                            CheckVersionAction secondaryAction, String releaseVersion) {
        Container contentPane = getContentPane();
        contentPane.setLayout(new BorderLayout());
        setTitle(Translator.get(titleKey));

        List<DialogAction> actions = new ArrayList<>();
        actions.add(CheckVersionAction.OK);
        boolean canBrowse = url != null && DesktopManager.canBrowse(url);
        if (canBrowse) {
            actions.add(secondaryAction);
        }

        String message;
        if (releaseVersion != null) {
            message = Translator.get("version_dialog.update_versions", releaseVersion, RuntimeConstants.VERSION);
            if (!canBrowse)
                message += "\n" + url;
        } else if (secondaryAction == CheckVersionAction.VIEW_RELEASE) {
            message = canBrowse ? Translator.get("version_dialog.new_version")
                    : Translator.get("version_dialog.new_version_url", url);
        } else if (secondaryAction == CheckVersionAction.OPEN_RELEASES) {
            message = canBrowse ? Translator.get("version_dialog.not_available")
                    : Translator.get("version_dialog.not_available_url", url);
        } else {
            message = Translator.get(messageKey);
        }
        init(new InformationPane(message, null, Font.PLAIN, InformationPane.INFORMATION_ICON), actions, 0);

        JCheckBox showNextTimeCheckBox = new JCheckBox(Translator.get("prefs_dialog.check_for_updates_on_startup"),
                MuConfigurations.getPreferences().getVariable(MuPreference.CHECK_FOR_UPDATE,
                        MuPreferences.DEFAULT_CHECK_FOR_UPDATE));
        addComponent(showNextTimeCheckBox);

        setMinimumSize(MINIMUM_DIALOG_DIMENSION);

        // Show dialog and get user action
        DialogAction action = getActionValue();

        if (canBrowse && action == secondaryAction) {
            try {
                InformationDialog.showErrorDialogIfNeeded(mainFrame.getJFrame(), DesktopManager.browse(url));
            } catch (IOException | UnsupportedOperationException e) {
                LOGGER.warn("Could not open AmberCommander release page", e);
                InformationDialog.showErrorDialog(mainFrame.getJFrame());
            }
        }

        // Remember user preference
        MuConfigurations.getPreferences().setVariable(MuPreference.CHECK_FOR_UPDATE, showNextTimeCheckBox.isSelected());
    }
}
