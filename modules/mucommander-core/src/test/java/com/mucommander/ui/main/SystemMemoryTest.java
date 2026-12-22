/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.main;

import java.util.List;

import org.testng.annotations.Test;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNull;

public class SystemMemoryTest {
    @Test
    public void usesLinuxAvailableMemoryIncludingReclaimableCache() {
        var memory = SystemMemory.parseLinux("MemTotal: 16000 kB\nMemFree: 1000 kB\nMemAvailable: 6000 kB\n");
        assertEquals(memory.total, 16000L * 1024);
        assertEquals(memory.available, 6000L * 1024);
        assertNull(SystemMemory.parseLinux("MemTotal: 16000 kB\nMemFree: 1000 kB\n"));
        assertNull(SystemMemory.parseLinux("MemTotal: 16000 kB\nMemAvailable: 17000 kB\n"));
    }

    @Test
    public void usesMacPageSizeAndSubtractsPurgeablePages() {
        long pageSize = 16384;
        var memory = SystemMemory.parseMac(100 * pageSize, "Mach Virtual Memory Statistics: (page size of 16384 bytes)\n"
                + "Anonymous pages: 40.\nPages purgeable: 10.\nPages wired down: 20.\nPages occupied by compressor: 15.\n");
        assertEquals(memory.total, 100 * pageSize);
        assertEquals(memory.available, 35 * pageSize);
        assertNull(SystemMemory.parseMac(100 * pageSize, "Mach Virtual Memory Statistics: (page size of 16384 bytes)\n"));
    }

    @Test
    public void prefersTheActiveLinuxDesktopWithFallbacks() {
        assertEquals(SystemToolLauncher.linuxSettingsCommands("KDE:Plasma").subList(0, 3),
                List.of("systemsettings", "systemsettings5", "gnome-control-center"));
        assertEquals(SystemToolLauncher.linuxSettingsCommands("X-Cinnamon").get(0), "cinnamon-settings");
        assertEquals(SystemToolLauncher.linuxSettingsCommands("XFCE").get(0), "xfce4-settings-manager");
        assertEquals(SystemToolLauncher.linuxSettingsCommands("MATE").get(0), "mate-control-center");
        assertEquals(SystemToolLauncher.linuxSettingsCommands("LXQt").get(0), "lxqt-config");
        assertEquals(SystemToolLauncher.linuxSettingsCommands("ubuntu:GNOME").get(0), "gnome-control-center");
    }
}
