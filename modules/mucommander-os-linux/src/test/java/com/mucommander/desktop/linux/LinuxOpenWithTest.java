/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */

package com.mucommander.desktop.linux;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

@EnabledOnOs(OS.LINUX)
class LinuxOpenWithTest {
    @Test
    void gioLookupDoesNotRequireAGraphicalSession(@TempDir Path temp) throws Exception {
        var file = Files.writeString(temp.resolve("Zażółć 1.txt"), "test").toFile();
        var apps = LinuxOpenWith.applications(file);
        assertTrue(apps.stream().skip(1).noneMatch(app -> app.isDefault));
        assertFalse(LinuxOpenWith.launch("amber-test-missing-application.desktop", file));
    }
}
