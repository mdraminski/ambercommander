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
package com.mucommander.ui.terminal;

import com.jediterm.terminal.ui.JediTermWidget;
import com.mucommander.commons.conf.ConfigurationEvent;
import com.mucommander.commons.conf.ConfigurationListener;
import com.mucommander.commons.file.protocol.local.LocalFile;
import com.mucommander.conf.MuConfigurations;
import com.mucommander.conf.MuPreference;
import com.mucommander.conf.MuPreferences;
import com.mucommander.desktop.ActionType;
import com.mucommander.translator.Translator;
import com.mucommander.ui.action.ActionId;
import com.mucommander.ui.action.ActionKeymap;
import com.mucommander.ui.main.MainFrame;
import com.mucommander.ui.theme.ColorChangedEvent;
import com.mucommander.ui.theme.FontChangedEvent;
import com.mucommander.ui.theme.ThemeData;
import com.mucommander.ui.theme.ThemeListener;
import com.mucommander.ui.theme.ThemeManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.JButton;
import javax.swing.JSplitPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;
import javax.swing.plaf.basic.BasicSplitPaneDivider;
import javax.swing.plaf.basic.BasicSplitPaneUI;

import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.Timer;
import java.util.TimerTask;

import static com.jediterm.terminal.ui.TerminalPanelHelper.reinitFontAndResize;

/**
 * This class integrates Terminal (via TerminalWidget) into bottom pane of provided vertical split pane.
 */
public class TerminalIntegration implements ThemeListener {

    protected final Logger LOGGER = LoggerFactory.getLogger(TerminalIntegration.class);

    private final MainFrame mainFrame;

    private final JSplitPane verticalSplitPane;

    private JediTermWidget terminal;

    private static final double DEFAULT_DIVIDER_RATIO = 0.7;
    private static final String CHANGE_DIR_FORMAT = " cd \"%s\"" + System.lineSeparator(); // leading space added deliberately to skip history (sometimes doesn't work, tho :/)

    private String cwd; // keep it as String or as MonitoredFile maybe?
    private double dividerRatio = DEFAULT_DIVIDER_RATIO;

    private final ConfigurationListener shellConfigurationListener;

    /**
     * Integrates Terminal in provided verticalSplitPane belonging to a given mainFrame.
     * @param mainFrame mainFrame instance
     * @param verticalSplitPane the JSplitPane instance of mainFrame
     */
    public TerminalIntegration(MainFrame mainFrame, JSplitPane verticalSplitPane) {
        this.mainFrame = mainFrame;
        this.verticalSplitPane = verticalSplitPane;
        ThemeManager.addCurrentThemeListener(this);
        verticalSplitPane.setResizeWeight(1.0);
        prepareVerticalSplitPaneForTerminal();
        verticalSplitPane.addPropertyChangeListener("UI", event -> prepareVerticalSplitPaneForTerminal());
        shellConfigurationListener = new ConfigurationListener() {
            @Override
            public void configurationChanged(ConfigurationEvent event) {
                switch (event.getVariable()) {
                case MuPreferences.CUSTOM_SHELL:
                    if (!MuConfigurations.getPreferences().getVariable(
                            MuPreference.USE_CUSTOM_SHELL, MuPreferences.DEFAULT_USE_CUSTOM_SHELL)) {
                        return;
                    }
                case MuPreferences.USE_CUSTOM_SHELL:
                    SwingUtilities.invokeLater(TerminalIntegration.this::refreshShell);
                }
            }
        };
        MuConfigurations.addPreferencesListener(shellConfigurationListener);
        mainFrame.getJFrame().addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                MuConfigurations.removePreferencesListener(shellConfigurationListener);
                if (terminal != null) {
                    terminal.close();
                    terminal = null;
                }
            }
        });
    }

    @Override
    public void fontChanged(FontChangedEvent event) {
        if (event.getFontId() == ThemeData.TERMINAL_FONT) {
            refreshTerminalAppearance();
        }
    }

    @Override
    public void colorChanged(ColorChangedEvent event) {
        if (isTerminalColor(event.getColorId())) {
            refreshTerminalAppearance();
        }
    }

    private static boolean isTerminalColor(int colorId) {
        return colorId == ThemeData.TERMINAL_FOREGROUND_COLOR
                || colorId == ThemeData.TERMINAL_BACKGROUND_COLOR
                || colorId == ThemeData.TERMINAL_SELECTED_FOREGROUND_COLOR
                || colorId == ThemeData.TERMINAL_SELECTED_BACKGROUND_COLOR;
    }

    private void refreshTerminalAppearance() {
        JediTermWidget activeTerminal = terminal;
        if (activeTerminal == null) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            if (terminal != activeTerminal) {
                return;
            }
            reinitFontAndResize(activeTerminal);
            activeTerminal.revalidate();
            activeTerminal.repaint();
        });
    }

    public void toggleTerminal() {
        if (isVisible()) {
            hideTerminal();
        } else {
            showTerminal(true);
        }
    }

    public boolean isVisible() {
        return terminal != null && verticalSplitPane.getBottomComponent() == terminal;
    }

    public double getDividerRatio() {
        int usableHeight = verticalSplitPane.getHeight() - verticalSplitPane.getDividerSize();
        if (isVisible() && usableHeight > terminal.getMinimumSize().height) {
            double currentRatio = 1.0 - (double) terminal.getHeight() / usableHeight;
            if (isValidDividerRatio(currentRatio)) {
                return currentRatio;
            }
        }
        return dividerRatio;
    }

    public void restoreLayout(boolean visible, double savedRatio) {
        dividerRatio = isValidDividerRatio(savedRatio) ? savedRatio : DEFAULT_DIVIDER_RATIO;
        if (visible) {
            mainFrame.getJFrame().addWindowListener(new WindowAdapter() {
                @Override
                public void windowOpened(WindowEvent event) {
                    mainFrame.getJFrame().removeWindowListener(this);
                    if (mainFrame.getJFrame().isShowing() && !isVisible()) {
                        showTerminal(false);
                    }
                }
            });
        }
    }

    private static boolean isValidDividerRatio(double ratio) {
        return ratio > 0 && ratio < 1;
    }

    private KeyAdapter termCloseKeyHandler() {
        return new KeyAdapter() {
            public void keyPressed(KeyEvent keyEvent) {
                KeyStroke pressedKeyStroke = KeyStroke.getKeyStrokeForEvent(keyEvent);
                KeyStroke accelerator = ActionKeymap.getAccelerator(
                        ActionId.asTerminalAction(ActionType.ToggleTerminal.getId()));
                KeyStroke alternateAccelerator = ActionKeymap.getAlternateAccelerator(
                        ActionId.asTerminalAction(ActionType.ToggleTerminal.getId()));
                if (pressedKeyStroke.equals(accelerator) || pressedKeyStroke.equals(alternateAccelerator)) {
                    keyEvent.consume();
                    SwingUtilities.invokeLater(TerminalIntegration.this::toggleTerminal);
                } else if (!terminal.getTtyConnector().isConnected()) {
                    // just close terminal if it is not active/connected (for example when sb typed 'exit')
                    SwingUtilities.invokeLater(TerminalIntegration.this::hideTerminal);
                }
            }
        };
    }

    private JediTermWidget getTerminal(String initialPath) {
        var terminal = TerminalWidget.createTerminal(initialPath, termCloseKeyHandler());
        cwd = initialPath;
        return terminal;
    }

    private String getLocalPanelPath() {
        var folder = mainFrame.getActivePanel().getCurrentFolder();
        return folder != null && LocalFile.SCHEMA.equals(folder.getURL().getScheme())
                ? folder.getAbsolutePath() : null;
    }

    private void showTerminal(boolean requestFocus) {
        try {
            var newCwd = getLocalPanelPath();
            // The process may have ended while the panel was hidden.
            if (terminal == null || !terminal.getTtyConnector().isConnected()) {
                releaseTerminal();
                Cursor originalCursor = mainFrame.getJFrame().getCursor();
                try {
                    mainFrame.getJFrame().setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
                    terminal = getTerminal(newCwd == null ? System.getProperty("user.home") : newCwd);
                    terminal.getTerminalPanel().addFocusListener(new FocusAdapter() {
                        @Override
                        public void focusGained(FocusEvent event) {
                            syncCWD(getLocalPanelPath());
                        }
                    });
                    terminal.setMinimumSize(new Dimension(0,
                            (int) (terminal.getFontMetrics(terminal.getFont()).getHeight() * 2 * 1.2)));
                } finally {
                    mainFrame.getJFrame().setCursor(originalCursor);
                }
            }

            if (!isVisible()) {
                verticalSplitPane.setBottomComponent(terminal);
                verticalSplitPane.setDividerLocation(dividerRatio);
                mainFrame.getJFrame().getRootPane().putClientProperty(MainFrame.TERMINAL_VISIBLE_PROPERTY, true);
            }
            if (requestFocus) {
                JediTermWidget shownTerminal = terminal;
                SwingUtilities.invokeLater(() -> {
                    if (terminal == shownTerminal && isVisible()) {
                        shownTerminal.requestFocusInWindow();
                    }
                });
            }
        } catch (Exception e) {
            LOGGER.error("Caught exception while trying to show Terminal", e);
            hideTerminal();
        }
    }

    private void refreshShell() {
        if (terminal == null) {
            return;
        }
        boolean wasVisible = isVisible();
        releaseTerminal();
        if (wasVisible) {
            showTerminal(false);
            if (!isVisible()) {
                mainFrame.getJFrame().getRootPane().putClientProperty(MainFrame.TERMINAL_VISIBLE_PROPERTY, false);
            }
        }
    }

    private void releaseTerminal() {
        if (terminal != null) {
            if (isVisible()) {
                dividerRatio = getDividerRatio();
                verticalSplitPane.setBottomComponent(null);
            }
            terminal.close();
            terminal = null;
        }
    }

    private void syncCWD(String newCwd) {
        if (newCwd != null && isVisible() && !newCwd.equals(cwd)) {
            // TODO check somehow if term is busy..... or find another way to set CWD
            // TODO cont'd: In Idea they've got TerminalUtil#hasRunningCommands for that...
            try {
                var cmd = String.format(CHANGE_DIR_FORMAT, newCwd);
                terminal.getTtyConnector().write(cmd);
                cwd = newCwd;
            } catch (IOException e) {
                LOGGER.error("Cannot sync table's CWD with terminal", e);
            }
        }
    }

    private void hideTerminal() {
        if (!isVisible()) {
            return;
        }
        dividerRatio = getDividerRatio();
        verticalSplitPane.setBottomComponent(null);
        if (!terminal.getTtyConnector().isConnected()) {
            releaseTerminal();
        }
        mainFrame.getJFrame().getRootPane().putClientProperty(MainFrame.TERMINAL_VISIBLE_PROPERTY, false);
        mainFrame.getActiveTable().requestFocusInWindow();
    }

    private void alterSplitPaneButton(String buttonName, JSplitPane splitPane, Runnable action, String tooltip) {
        try {
            Field field = BasicSplitPaneDivider.class.getDeclaredField(buttonName);
            field.setAccessible(true);
            JButton button = (JButton) field.get(((BasicSplitPaneUI) splitPane.getUI()).getDivider());
            if (button != null) {
                button.setToolTipText(tooltip);
                // The default listener moves the divider before we can remember its position.
                for (var listener : button.getActionListeners()) {
                    button.removeActionListener(listener);
                }
                button.addActionListener(event -> action.run());
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOGGER.debug("Could not customize the terminal divider button", e);
        }
    }

    private void alterSplitPaneDivider(JSplitPane splitPane, Runnable action, String tooltip) {

        try {
            // https://stackoverflow.com/a/27432464/1715521
            BasicSplitPaneUI splitUI = ((BasicSplitPaneUI) splitPane.getUI());
            splitPane.setToolTipText(tooltip);

            splitUI.getDivider().addMouseListener(new MouseAdapter() {

                Timer tooltipTimer;

                public void mouseClicked(MouseEvent e) {
                    SwingUtilities.invokeLater(action);
                }

                // force tooltip when mouse enters divider
                public void mouseEntered(MouseEvent e) {
                    if (tooltipTimer != null) {
                        return;
                    }
                    tooltipTimer = new java.util.Timer();
                    tooltipTimer.schedule(new TimerTask() {
                        @Override
                        public void run() {
                            showTooltip(splitPane, splitUI, e.getX(), e.getY());
                            cancelTimer();
                        }
                    }, 1000L);
                }

                public void mouseExited(MouseEvent e) {
                    cancelTimer();
                }

                private void cancelTimer() {
                    Timer t = tooltipTimer;
                    if (t != null) {
                        t.cancel();
                        tooltipTimer = null;
                    }
                }
            });
        } catch (Exception e) {
            LOGGER.error("Problem running reflection on vertical split pane: {}", e.getMessage(), e);
        }
    }

    private void showTooltip(JSplitPane splitPane, BasicSplitPaneUI splitUI, int x, int y) {
        // https://stackoverflow.com/a/39803911/1715521
        final ToolTipManager ttm = ToolTipManager.sharedInstance();
        final int orgInitDelay = ttm.getInitialDelay();
        final int orgDismDelay = ttm.getInitialDelay();
        ttm.setInitialDelay(0);
        ttm.setDismissDelay(4000);
        ttm.mouseMoved(new MouseEvent(splitPane, 0, 0, 0,
                splitUI.getDivider().getX() + x,
                splitUI.getDivider().getY() + y, 0, false));
        SwingUtilities.invokeLater(() -> {
            ttm.setInitialDelay(orgInitDelay);
            ttm.setDismissDelay(orgDismDelay);
        });
    }

    private void prepareVerticalSplitPaneForTerminal() {
        alterSplitPaneButton("leftButton", verticalSplitPane,
                () -> showTerminal(true),
                Translator.get(ActionType.ToggleTerminal + ".show"));
        alterSplitPaneButton("rightButton", verticalSplitPane,
                this::hideTerminal,
                Translator.get(ActionType.ToggleTerminal + ".hide"));
        alterSplitPaneDivider(
                verticalSplitPane,
                this::toggleTerminal,
                Translator.get(ActionType.ToggleTerminal + ".toggle"));
    }
}
