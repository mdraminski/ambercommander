/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.desktop.windows;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class WindowsOpenWithTest {
    @Test
    void useOnlyLastExtension() {
        assertEquals(".txt", WindowsOpenWith.extension(new File("Katalog.1/Zażółć x.txt")));
        assertEquals("", WindowsOpenWith.extension(new File("folder.1/README")));
        assertEquals("", WindowsOpenWith.extension(new File("name.")));
    }

    @Test
    void defaultBeforeAlphabeticalAlternatives() {
        var names = Map.of("a.exe", "Alpha", "b.exe", "Beta", "z.exe", "Zeta");
        var apps = WindowsOpenWith.ordered(new File("a.txt"), names, "Z.EXE", "Alpha");
        assertTrue(apps.get(0).isDefault);
        assertEquals("Zeta", apps.get(0).name);
        assertEquals("Alpha", apps.get(1).name);
        assertEquals("Beta", apps.get(2).name);
        assertEquals(1, apps.stream().filter(a -> a.isDefault).count());
        assertEquals("Beta", WindowsOpenWith.ordered(new File("b.txt"), names, "", "Beta").get(0).name);
        assertTrue(WindowsOpenWith.ordered(new File("b.txt"), names, "", "").stream().noneMatch(a -> a.isDefault));
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void shellEnumeratesTextHandlers(@TempDir Path temp) throws Exception {
        File text = Files.writeString(temp.resolve("Zażółć 1.txt"), "test").toFile();
        var apps = WindowsOpenWith.applications(text);
        assertFalse(apps.isEmpty());
        assertTrue(apps.stream().noneMatch(app -> app.name.isBlank()));
        assertTrue(apps.stream().skip(1).noneMatch(app -> app.isDefault));
    }
}
