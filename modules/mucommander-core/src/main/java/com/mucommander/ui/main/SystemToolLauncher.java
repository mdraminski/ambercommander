/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.main;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mucommander.commons.runtime.OsFamily;

final class SystemToolLauncher {
    private static final Logger LOGGER = LoggerFactory.getLogger(SystemToolLauncher.class);

    private SystemToolLauncher() {}

    static boolean openMonitor() {
        try {
            if (OsFamily.MAC_OS.isCurrent()) {
                var process = start("/usr/bin/open", "-b", "com.apple.ActivityMonitor");
                return !process.waitFor(5, TimeUnit.SECONDS) || process.exitValue() == 0;
            }
            if (OsFamily.WINDOWS.isCurrent()) {
                String systemRoot = System.getenv("SystemRoot");
                if (systemRoot == null || !Desktop.isDesktopSupported())
                    return false;
                Desktop.getDesktop().open(Path.of(systemRoot, "System32", "Taskmgr.exe").toFile());
                return true;
            }
            if (OsFamily.LINUX.isCurrent())
                return openLinuxMonitor();
        } catch (IOException | UnsupportedOperationException | IllegalArgumentException | SecurityException e) {
            LOGGER.debug("Could not open the system monitor", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return false;
    }

    static boolean canOpenDiskManager() {
        if (OsFamily.MAC_OS.isCurrent())
            return true;
        if (OsFamily.WINDOWS.isCurrent())
            return System.getenv("SystemRoot") != null && Desktop.isDesktopSupported();
        return OsFamily.LINUX.isCurrent() && findLinuxDiskManager() != null;
    }

    static boolean openDiskManager() {
        try {
            if (OsFamily.MAC_OS.isCurrent()) {
                var process = start("/usr/bin/open", "-b", "com.apple.DiskUtility");
                return !process.waitFor(5, TimeUnit.SECONDS) || process.exitValue() == 0;
            }
            if (OsFamily.WINDOWS.isCurrent() && canOpenDiskManager()) {
                Desktop.getDesktop().open(Path.of(System.getenv("SystemRoot"), "System32", "diskmgmt.msc").toFile());
                return true;
            }
            if (OsFamily.LINUX.isCurrent()) {
                var tool = findLinuxDiskManager();
                return tool != null && tryLinuxTool(tool.toString());
            }
        } catch (IOException | UnsupportedOperationException | IllegalArgumentException | SecurityException e) {
            LOGGER.debug("Could not open the disk manager", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return false;
    }

    private static Path findLinuxDiskManager() {
        String desktop = System.getenv().getOrDefault("XDG_CURRENT_DESKTOP", "").toUpperCase(Locale.ROOT);
        String[] commands = desktop.contains("KDE")
                ? new String[] {"partitionmanager", "gnome-disks"}
                : new String[] {"gnome-disks", "partitionmanager"};
        String path = System.getenv().getOrDefault("PATH", "");
        for (String command : commands) {
            for (String directory : path.split(File.pathSeparator)) {
                if (directory.isBlank())
                    continue;
                Path executable = Path.of(directory, command);
                if (Files.isRegularFile(executable) && Files.isExecutable(executable))
                    return executable.toAbsolutePath();
            }
        }
        return null;
    }

    static boolean openSystemSettings() {
        try {
            if (OsFamily.MAC_OS.isCurrent()) {
                var process = start("/usr/bin/open", "-b", "com.apple.systempreferences");
                return !process.waitFor(5, TimeUnit.SECONDS) || process.exitValue() == 0;
            }
            if (OsFamily.WINDOWS.isCurrent() && Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(URI.create("ms-settings:"));
                return true;
            }
            if (OsFamily.LINUX.isCurrent()) {
                String desktop = System.getenv().getOrDefault("XDG_CURRENT_DESKTOP",
                        System.getenv().getOrDefault("DESKTOP_SESSION", ""));
                for (String command : linuxSettingsCommands(desktop)) {
                    if (tryLinuxTool(command)) {
                        return true;
                    }
                }
            }
        } catch (IOException | UnsupportedOperationException | IllegalArgumentException | SecurityException e) {
            LOGGER.debug("Could not open system settings", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return false;
    }

    static List<String> linuxSettingsCommands(String desktop) {
        var commands = new LinkedHashSet<String>();
        for (String session : desktop.toUpperCase(Locale.ROOT).split(":")) {
            if (session.contains("KDE") || session.contains("PLASMA")) {
                commands.addAll(List.of("systemsettings", "systemsettings5"));
            } else if (session.contains("XFCE")) {
                commands.add("xfce4-settings-manager");
            } else if (session.contains("CINNAMON")) {
                commands.add("cinnamon-settings");
            } else if (session.contains("MATE")) {
                commands.add("mate-control-center");
            } else if (session.contains("LXQT")) {
                commands.add("lxqt-config");
            } else if (session.contains("GNOME") || session.contains("UNITY")) {
                commands.add("gnome-control-center");
            }
        }
        commands.addAll(List.of("gnome-control-center", "systemsettings", "systemsettings5", "xfce4-settings-manager",
                "cinnamon-settings", "mate-control-center", "lxqt-config"));
        return List.copyOf(commands);
    }

    static boolean openDateAndTimeSettings() {
        try {
            if (OsFamily.MAC_OS.isCurrent()) {
                var process = start("/usr/bin/open", "x-apple.systempreferences:com.apple.preference.datetime");
                return !process.waitFor(5, TimeUnit.SECONDS) || process.exitValue() == 0;
            }
            if (OsFamily.WINDOWS.isCurrent() && Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(URI.create("ms-settings:dateandtime"));
                return true;
            }
            if (OsFamily.LINUX.isCurrent()) {
                String desktop = System.getenv().getOrDefault("XDG_CURRENT_DESKTOP", "").toUpperCase(Locale.ROOT);
                if (desktop.contains("KDE")) {
                    return tryLinuxTool("kcmshell6", "kcm_clock") || tryLinuxTool("kcmshell5", "clock");
                }
                return tryLinuxTool("gnome-control-center", "datetime");
            }
        } catch (IOException | UnsupportedOperationException | IllegalArgumentException | SecurityException e) {
            LOGGER.debug("Could not open the system date and time settings", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return false;
    }

    private static boolean openLinuxMonitor() throws InterruptedException {
        String desktop = System.getenv("XDG_CURRENT_DESKTOP");
        if (desktop != null && desktop.equalsIgnoreCase("KDE") && tryLinuxTool("plasma-systemmonitor"))
            return true;
        for (String command : new String[] {"gnome-system-monitor", "plasma-systemmonitor", "xfce4-taskmanager",
                "mate-system-monitor", "ksysguard", "lxqt-taskmanager", "lxtask"}) {
            if (tryLinuxTool(command))
                return true;
        }
        return false;
    }

    private static boolean tryLinuxTool(String... command) throws InterruptedException {
        try {
            var process = start(command);
            return !process.waitFor(500, TimeUnit.MILLISECONDS) || process.exitValue() == 0;
        } catch (IOException e) {
            return false;
        }
    }

    private static Process start(String... command) throws IOException {
        return new ProcessBuilder(command)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();
    }
}
