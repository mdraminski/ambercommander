/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.desktop.macos;

import java.io.File;
import java.util.List;

import org.testng.annotations.Test;

import com.mucommander.desktop.macos.MacOpenWith.Application;

import static org.testng.Assert.assertEquals;

public class MacOpenWithTest {
    @Test
    public void defaultWinsAcrossDuplicateInstallations() {
        var old = new Application(new File("/Volumes/A/Z.app"), "Z", "org.example.z", false);
        var current = new Application(new File("/Applications/Z.app"), "Z", "org.example.z", true);
        var b = new Application(new File("/Applications/B.app"), "B", null, false);
        var a = new Application(new File("/Applications/A.app"), "A", null, false);
        assertEquals(MacOpenWith.ordered(List.of(b, old, a, current, old, b)), List.of(current, a, b));
    }

    @Test
    public void noRegisteredApplicationIsValid() {
        assertEquals(MacOpenWith.ordered(List.of()), List.of());
    }
}
