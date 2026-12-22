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

package com.mucommander.ui.main;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.mucommander.Application;
import com.mucommander.commons.conf.ConfigurationEvent;
import com.mucommander.commons.conf.ConfigurationListener;
import com.mucommander.commons.runtime.OsFamily;
import com.mucommander.commons.runtime.OsVersion;
import com.mucommander.conf.MuConfigurations;
import com.mucommander.conf.MuPreference;
import com.mucommander.conf.MuPreferences;
import com.mucommander.extension.ExtensionManager;
import com.mucommander.preload.PreloadedJFrame;
import com.mucommander.ui.dialog.AquaDialogControls;
import com.mucommander.ui.dialog.about.AboutDialog;
import com.mucommander.ui.dialog.about.UserGuideDialog;
import com.mucommander.ui.dialog.file.AbstractCopyDialog;
import com.mucommander.ui.dialog.file.DeleteDialog;
import com.mucommander.ui.dialog.file.PropertiesDialog;
import com.mucommander.ui.dialog.file.ProgressDialog;
import com.mucommander.ui.dialog.file.TransferDestinationDialog;
import com.mucommander.ui.dialog.pref.PreferencesDialog;
import com.mucommander.ui.dialog.pref.general.GeneralPreferencesDialog;
import com.mucommander.ui.main.commandbar.CommandBar;
import com.mucommander.ui.main.frame.MainFrameBuilder;
import com.mucommander.ui.theme.OpaqueAquaPopupMenuUI;
import com.mucommander.ui.theme.ThemeAppearance;
import com.mucommander.ui.theme.ThemeData;
import com.mucommander.ui.theme.ThemeManager;
import com.mucommander.ui.theme.UiScale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.LookAndFeel;
import javax.swing.JDialog;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import javax.swing.plaf.FontUIResource;
import javax.swing.plaf.nimbus.NimbusLookAndFeel;
import javax.swing.plaf.metal.MetalLookAndFeel;
import javax.swing.plaf.metal.MetalTheme;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Window;
import java.awt.event.WindowEvent;
import java.awt.event.WindowListener;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Vector;

/**
 * Window Manager is responsible for creating, disposing, switching,
 * in other words managing :) muCommander windows.
 *
 * @author Maxence Bernard, Arik Hadas
 */
//public class WindowManager implements ActionListener, WindowListener, ActivePanelListener, LocationListener, ConfigurationListener {
public class WindowManager implements WindowListener, ConfigurationListener {
	private static final Logger LOGGER = LoggerFactory.getLogger(WindowManager.class);
	
    // - MainFrame positioning --------------------------------------------------
    // --------------------------------------------------------------------------
    // The following constants are used to compute the proper position of a new MainFrame.

    /** MainFrame (main muCommander window) instances */
    private List<MainFrame> mainFrames;
    
    /** MainFrame currently being used (that has focus),
     * or last frame to have been used if muCommander doesn't have focus */	
    private MainFrame currentMainFrame;

    /**
     * Whether additional LaFs are loaded.
     */
    private boolean additionalLafsLoaded;
    private ThemeAppearance themeAppearance = ThemeAppearance.NATIVE;
    private final String defaultLookAndFeelClass;
    private MetalTheme previousMetalTheme;
    private final Map<String, Object> nimbusOverrides = new HashMap<>();

    private static final WindowManager instance = new WindowManager();

    // - Initialization ---------------------------------------------------------
    // --------------------------------------------------------------------------
    /**
     * Installs all custom look and feels.
     */
    private static void installCustomLookAndFeels() {
        // All available custom look and feels.
        List<String> plafs = MuConfigurations.getPreferences().getListVariable(MuPreference.CUSTOM_LOOK_AND_FEELS, MuPreferences.CUSTOM_LOOK_AND_FEELS_SEPARATOR);

        // Tries to retrieve the custom look and feels list.
        if(plafs == null)
            return;

        // Goes through the list and install every custom look and feel we could find.
        // Look and feels that aren't supported under the current platform are ignored.
        for(String plaf : plafs) {
            try {installLookAndFeel(plaf);}
            catch(Throwable e) {
                LOGGER.info("Failed to install Look&Feel "+plaf, e);
            }
        }
    }

    /**
     * Creates a new instance of WindowManager.
     */
    private WindowManager() {
        mainFrames = new Vector<MainFrame>();

        UIManager.addPropertyChangeListener(event -> {
            if ("lookAndFeel".equals(event.getPropertyName())) {
                applySectionTitleFont();
            }
        });
        applySectionTitleFont();

        // Notifies Swing that look&feels must be loaded as extensions.
        // This is necessary to ensure that look and feels placed in the extensions folder
        // are accessible.
        UIManager.getDefaults().put("ClassLoader", ExtensionManager.getClassLoader());
        
        defaultLookAndFeelClass = OsFamily.LINUX.isCurrent()
                ? FlatLightLaf.class.getName() : UIManager.getLookAndFeel().getClass().getName();
        updateLookAndFeel(themeAppearance, false);

        MuConfigurations.addPreferencesListener(this);

        // Defer additional Look & Feels unless Preferences needs them sooner.
        Timer lafLoader = new Timer(5_000, event -> loadAdditionalLookAndFeels());
        lafLoader.setRepeats(false);
        lafLoader.start();
    }

    private static void applySectionTitleFont() {
        var defaults = UIManager.getLookAndFeelDefaults();
        Font font = defaults.getFont("TitledBorder.font");
        if (font == null) {
            font = defaults.getFont("Label.font");
        }
        if (font != null && !font.isBold()) {
            defaults.put("TitledBorder.font", new FontUIResource(font.deriveFont(font.getStyle() | Font.BOLD)));
        }
    }

    private void loadAdditionalLookAndFeels() {
        if (additionalLafsLoaded) {
            return;
        }

        com.formdev.flatlaf.FlatDarculaLaf.installLafInfo();
        com.formdev.flatlaf.FlatDarkLaf.installLafInfo();
        com.formdev.flatlaf.FlatLightLaf.installLafInfo();
        com.formdev.flatlaf.FlatIntelliJLaf.installLafInfo();

        if (OsFamily.MAC_OS.isCurrent() && OsVersion.MAC_OS_10_13.isCurrentLower()) {
            // don't use import, leave as it is :)
            org.violetlib.aqua.AquaLookAndFeel aquaLookAndFeel = new org.violetlib.aqua.AquaLookAndFeel();
            UIManager.installLookAndFeel(new UIManager.LookAndFeelInfo(aquaLookAndFeel.getName(), aquaLookAndFeel.getClass().getName()));
        }

        // Installs all custom look and feels.
        installCustomLookAndFeels();

        additionalLafsLoaded = true;
    }

    public static void applyThemeAppearance(ThemeAppearance appearance) {
        if (instance.themeAppearance != appearance) {
            instance.updateLookAndFeel(appearance, true);
        }
    }

    /** Applies a saved scale on the event dispatch thread without rebuilding any file panels. */
    public static void applyUiScale() {
        if (UiScale.initialize()) {
            instance.updateLookAndFeel(instance.themeAppearance, true);
            ThemeManager.refreshDisplayFonts();
            for (Window window : Window.getWindows()) {
                if (window.isShowing()) {
                    if (window instanceof GeneralPreferencesDialog || window instanceof AboutDialog || window instanceof UserGuideDialog
                            || window instanceof TransferDestinationDialog || window instanceof ProgressDialog
                            || window instanceof PropertiesDialog) {
                        window.pack();
                    }
                    window.validate();
                    window.repaint();
                }
            }
        }
    }

    /**
     * Returns the sole instance of WindowManager.
     *
     * @return the sole instance of WindowManager
     */
    public static WindowManager getInstance() {
        return instance;
    }
    
	
    /**
     * Returns the <code>MainFrame</code> instance that was last active. Note that the returned <code>MainFrame</code>
     * may or may not be currently active.
     *
     * @return the <code>MainFrame</code> instance that was last active
     */
    public static MainFrame getCurrentMainFrame() {
        return instance.currentMainFrame;
    }
	
    /**
     * Returns a <code>Vector</code> of all <code>MainFrame</code> instances currently displaying.
     *
     * @return a <code>Vector</code> of all <code>MainFrame</code> instances currently displaying
     */
    public static List<MainFrame> getMainFrames() {
        return instance.mainFrames;
    }

    /**
     * Refreshes all panels in all frames in an asynchronous manner.
     */
    public static void tryRefreshCurrentFolders() {
        // Starts with the main frame to make sure that results are immediately
        // visible to the user.
    	instance.currentMainFrame.tryRefreshCurrentFolders();
        for(MainFrame mainFrame : instance.mainFrames)
            if(mainFrame != instance.currentMainFrame)
                mainFrame.tryRefreshCurrentFolders();
    }

    /**
     * Creates a new MainFrame and makes it visible on the screen, on top of any other frames.
     *
     * @param mainFrameBuilder the mainFrame builder
     * @return the newly created MainFrame.
     */
    public static synchronized void createNewMainFrame(MainFrameBuilder mainFrameBuilder) {
        LOGGER.debug("creating a new main frame...");
        Collection<MainFrame> newMainFrames = mainFrameBuilder.build();

        // To catch user window closing actions
        newMainFrames.forEach(frame -> frame.getJFrame().addWindowListener(instance));

        // Adds the new MainFrame to the vector
        instance.mainFrames.addAll(newMainFrames);

        // Set new window's title. Window titles show window number only if there is more than one window.
        // So if a second window was just created, we update first window's title so that it shows window number (#1).
        instance.mainFrames.forEach(MainFrame::updateWindowTitle);
        LOGGER.debug("creating a new main frame - update window...");

        // Make frames visible
        newMainFrames.forEach(frame -> frame.getJFrame().setVisible(true));
        LOGGER.debug("creating a new main frame - all visible...");

        if (!instance.mainFrames.isEmpty()) {
            // get the main frame that was previously selected
            int mainFrameToSelect = mainFrameBuilder.getSelectedFrame();
            // if we cannot restore previous selection, default to the first main frame
            if (mainFrameToSelect >= instance.mainFrames.size())
                mainFrameToSelect = 0;
            instance.mainFrames.get(mainFrameToSelect).toFront();
        }
        LOGGER.debug("creating a new main frame done...");
    }

    /**
     * Returns the index of the currently selected window
     * @return index of currently selected window
     */
    public static int getCurrentWindowIndex() {
    	return instance.mainFrames.indexOf(instance.currentMainFrame);
    }
	
    /**
     * Switches to the next MainFrame, in the order of which they were created.
     */
    public static void switchToNextWindow() {
        int frameIndex = getCurrentWindowIndex();
        MainFrame mainFrame = instance.mainFrames.get((frameIndex+1) % instance.mainFrames.size());
        mainFrame.toFront();
    }

    /**
     * Switches to previous MainFrame, in the order of which they were created.
     */
    public static void switchToPreviousWindow() {
        int frameIndex = getCurrentWindowIndex();
        int nbFrames = instance.mainFrames.size();
        MainFrame mainFrame = instance.mainFrames.get((frameIndex-1+nbFrames) % nbFrames);
        mainFrame.toFront();
    }

    public static void installLookAndFeel(String className) throws ClassNotFoundException, InstantiationException, IllegalAccessException {
        LookAndFeel plaf;

        plaf = (LookAndFeel)Class.forName(className, true, ExtensionManager.getClassLoader()).newInstance();
        if(plaf.isSupportedLookAndFeel())
            UIManager.installLookAndFeel(plaf.getName(), plaf.getClass().getName());
    }

    public static String getPreferredLookAndFeel() {
        String saved = MuConfigurations.getPreferences().getVariable(MuPreference.LOOK_AND_FEEL);
        if (saved != null)
            return saved;
        return OsFamily.MAC_OS.isCurrent()
                ? UIManager.getSystemLookAndFeelClassName() : MuPreferences.THEME_DEFAULT_LOOK_AND_FEEL;
    }

    private void updateLookAndFeel(ThemeAppearance appearance, boolean refreshWindows) {
        String preferred = getPreferredLookAndFeel();
        if (MuPreferences.THEME_DEFAULT_LOOK_AND_FEEL.equals(preferred))
            preferred = null;
        String className = preferred == null ? defaultLookAndFeelClass : preferred;
        Thread thread = Thread.currentThread();
        ClassLoader previousLoader = thread.getContextClassLoader();
        ClassLoader extensionLoader = ExtensionManager.getClassLoader();
        thread.setContextClassLoader(extensionLoader);
        Map<String, Object> previousNimbusPalette = new HashMap<>();
        try {
            // A new Nimbus instance snapshots the merged defaults when its styles first load.
            nimbusOverrides.forEach((key, original) -> previousNimbusPalette.put(key, UIManager.put(key, original)));
            boolean preset = appearance.usesPresetLookAndFeel(preferred);
            Class<?> type = preset ? null : Class.forName(className, false, extensionLoader);
            boolean metal = !preset && MetalLookAndFeel.class.isAssignableFrom(type);
            previousMetalTheme = ThemeAppearance.prepareMetalTheme(appearance, metal, previousMetalTheme);

            LookAndFeel laf;
            if (preset) {
                laf = appearance.createLookAndFeel();
                UIManager.setLookAndFeel(laf);
            } else {
                if (appearance != ThemeAppearance.NATIVE && FlatLaf.class.isAssignableFrom(type)) {
                    FlatLaf flatLaf = type.asSubclass(FlatLaf.class).getConstructor().newInstance();
                    appearance.configureFlatLookAndFeel(flatLaf);
                    UIManager.setLookAndFeel(flatLaf);
                    laf = flatLaf;
                } else if (UiScale.isScaled() && NimbusLookAndFeel.class.isAssignableFrom(type)) {
                    // Nimbus caches its style fonts when it is first installed.
                    laf = type.asSubclass(NimbusLookAndFeel.class).getConstructor().newInstance();
                    UiScale.scaleSwingDefaults(laf.getDefaults());
                    UIManager.setLookAndFeel(laf);
                } else {
                    if (refreshWindows || metal || !className.equals(UIManager.getLookAndFeel().getClass().getName())) {
                        UIManager.setLookAndFeel(className);
                    }
                    laf = UIManager.getLookAndFeel();
                }
            }

            nimbusOverrides.clear();
            if (appearance != ThemeAppearance.NATIVE && !(laf instanceof FlatLaf)) {
                appearance.applySwingPalette(laf, nimbusOverrides);
            }
            installSwingControls(laf);
            appearance.applySectionPalette();
            applySectionTitleFont();
            themeAppearance = appearance;
            if (refreshWindows) {
                refreshWindowAppearance();
            }
        } catch (ReflectiveOperationException | UnsupportedLookAndFeelException | RuntimeException | LinkageError e) {
            LOGGER.warn("Could not apply Look & Feel {} with theme {}", className, appearance, e);
            if ((!refreshWindows || themeAppearance != appearance) && preferred != null) {
                // A missing extension must not prevent the chosen theme from loading.
                installThemeFallback(appearance, refreshWindows);
            } else {
                previousNimbusPalette.forEach(UIManager::put);
            }
        } finally {
            thread.setContextClassLoader(previousLoader);
        }
    }

    private void installThemeFallback(ThemeAppearance appearance, boolean refreshWindows) {
        try {
            previousMetalTheme = ThemeAppearance.prepareMetalTheme(appearance, false, previousMetalTheme);
            if (appearance == ThemeAppearance.NATIVE) {
                UIManager.setLookAndFeel(defaultLookAndFeelClass);
            } else {
                UIManager.setLookAndFeel(appearance.createLookAndFeel());
            }
            installSwingControls(UIManager.getLookAndFeel());
            nimbusOverrides.forEach(UIManager::put);
            nimbusOverrides.clear();
            appearance.applySectionPalette();
            themeAppearance = appearance;
            if (refreshWindows) {
                refreshWindowAppearance();
            }
        } catch (ReflectiveOperationException | UnsupportedLookAndFeelException e) {
            LOGGER.warn("Could not load default Look & Feel for {}", appearance, e);
        }
    }

    private static void installSwingControls(LookAndFeel laf) {
        var defaults = UIManager.getLookAndFeelDefaults();
        boolean scaled = !(laf instanceof FlatLaf) && UiScale.scaleSwingDefaults(defaults);
        if ("Aqua".equals(laf.getID())) {
            OpaqueAquaPopupMenuUI.install(defaults);
            if (scaled) {
                AquaDialogControls.installScaledComboBoxes(defaults);
            }
        }
        ThemeData.refreshSystemFonts();
    }

    private void refreshWindowAppearance() {
        mainFrames.forEach(MainFrame::updateFileTablesHeaderRenderer);
        for (Window window : Window.getWindows()) {
            if (window.isDisplayable()) {
                SwingUtilities.updateComponentTreeUI(window);
                if (window instanceof AboutDialog) {
                    ((AboutDialog) window).refreshDocuments();
                } else if (window instanceof UserGuideDialog) {
                    ((UserGuideDialog) window).refreshDocument();
                }
                if (window instanceof PreferencesDialog || window instanceof AboutDialog || window instanceof UserGuideDialog
                        || window instanceof PropertiesDialog
                        || window instanceof AbstractCopyDialog || window instanceof DeleteDialog) {
                    AquaDialogControls.installOn(((JDialog) window).getContentPane());
                }
                window.validate();
                window.repaint();
            }
        }
    }

    ////////////////////////////
    // WindowListener methods //
    ////////////////////////////

    public void windowActivated(WindowEvent e) {
        Object source = e.getSource();
        
        // Return if event doesn't originate from a MainFrame/PreloadedJFrame (e.g. ViewerFrame or EditorFrame)
        if(!(source instanceof PreloadedJFrame))
            return;

        currentMainFrame = (MainFrame) ((PreloadedJFrame)source).getMainFrameObject();
        // Let MainFrame know that it is active in the foreground
        currentMainFrame.setForegroundActive(true);

        // Resets shift mode to false, since keyReleased events may have been lost during window switching
        CommandBar commandBar = currentMainFrame.getCommandBar();
        if(commandBar!=null)
            commandBar.setAlternateActionsMode(false);
    }

    public void windowDeactivated(WindowEvent e) {
        Object source = e.getSource();

        // Workaround for JRE bug #4841881 (http://bugs.sun.com/bugdatabase/view_bug.do?bug_id=4841881) /
        // which causes Alt+Tab to focus the menu bar under certain L&F.
        // This bug has also been reported as muCommander bug #89.
        MenuSelectionManager.defaultManager().clearSelectedPath();

        // Return if event doesn't originate from a MainFrame (e.g. ViewerFrame or EditorFrame)
        if(!(source instanceof PreloadedJFrame))
            return;

        // Let MainFrame know that it is not active anymore
        ((MainFrame)((PreloadedJFrame)source).getMainFrameObject()).setForegroundActive(false);
    }

    public void windowClosing(WindowEvent e) {
    }
    
    /**
     * windowClosed is synchronized so that it doesn't get called while quit() is executing.
     */
    public synchronized void windowClosed(WindowEvent e) {
        LOGGER.trace("called");

        Object source = e.getSource();

        if(source instanceof PreloadedJFrame) {
            var mainFrame = (MainFrame) ((PreloadedJFrame) source).getMainFrameObject();
            // Remove disposed MainFrame from the MainFrame list
            int frameIndex = mainFrames.indexOf(mainFrame);

            mainFrames.remove(mainFrame);

            // Update following windows titles to reflect the MainFrame's disposal.
            // Window titles show window number only if there is more than one window.
            // So if there is only one window left, we update first window's title so that it removes window number (#1).
            int nbFrames = mainFrames.size();
            if(nbFrames==1) {
                mainFrames.get(0).updateWindowTitle();
            }
            else {
                if(frameIndex!=-1) {
                    for(int i=frameIndex; i<nbFrames; i++)
                        mainFrames.get(i).updateWindowTitle();
                }
            }
        }

        // Test if there is at least one MainFrame still showing
        if(mainFrames.size()>0)
            return;

        // Test if there is at least one window (viewer, editor...) still showing
        Frame frames[] = Frame.getFrames();
        int nbFrames = frames.length;
        Frame frame;
        for(int i=0; i<nbFrames; i++) {
            frame = frames[i];
            if(frame.isShowing()) {
                LOGGER.debug("found active frame#"+i);
                return;
            }
        }

        // No more window showing, initiate shutdown sequence
        Application.initiateShutdown();
    }

    public void windowIconified(WindowEvent e) {
    }

    public void windowDeiconified(WindowEvent e) {
    }

    public void windowOpened(WindowEvent e) {
    }


    ///////////////////////////////////
    // ConfigurationListener methods //
    ///////////////////////////////////

    /**
     * Listens to certain configuration variables.
     */
    public void configurationChanged(ConfigurationEvent event) {
        if (MuPreferences.LOOK_AND_FEEL.equals(event.getVariable())
                && themeAppearance != ThemeAppearance.COMMANDER_CLASSIC) {
            if (SwingUtilities.isEventDispatchThread()) {
                updateLookAndFeel(themeAppearance, true);
            } else {
                SwingUtilities.invokeLater(() -> updateLookAndFeel(themeAppearance, true));
            }
        }
    }

    /** Returns the complete list for Preferences. Call on the Swing event dispatch thread. */
    public UIManager.LookAndFeelInfo[] getInstalledLookAndFeels() {
        loadAdditionalLookAndFeels();
        return UIManager.getInstalledLookAndFeels();
    }
}
