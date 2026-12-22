/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.action.impl;

import java.nio.file.Files;
import java.util.List;

import com.mucommander.commons.file.FileFactory;
import org.testng.annotations.Test;

import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

public class ShareActionTest {
    @Test
    public void onlyLocalFilesCanBeSharedTogether() throws Exception {
        var dir = Files.createTempDirectory("amber-share");
        var first = dir.resolve("Photo 01.png");
        var second = dir.resolve("Zażółć.txt");
        try {
            var a = FileFactory.getFile(Files.createFile(first).toString());
            var b = FileFactory.getFile(Files.createFile(second).toString());
            var folder = FileFactory.getFile(dir.toString());
            assertFalse(ShareAction.canShare(null));
            assertTrue(ShareAction.canShare(a));
            assertTrue(List.of(a, b).stream().allMatch(ShareAction::canShare));
            assertFalse(List.of(a, folder).stream().allMatch(ShareAction::canShare));
        } finally {
            Files.deleteIfExists(second);
            Files.deleteIfExists(first);
            Files.delete(dir);
        }
    }
}
