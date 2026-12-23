/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.diskusage;

import org.testng.annotations.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import static org.testng.Assert.*;

public class DiskUsageScannerTest {
    @Test
    public void totalsPathsOrderAndCancellation() throws Exception {
        Path root = Files.createTempDirectory("disk-usage");
        Path folder = root.resolve("sub");
        Path empty = folder.resolve("empty");
        Path file = folder.resolve("data");
        Path small = root.resolve("small");
        Path link = folder.resolve("link");
        try {
            Files.createDirectories(empty);
            Files.write(file, new byte[256]);
            Files.write(small, new byte[64]);
            boolean links = !System.getProperty("os.name").startsWith("Windows");
            if (links) Files.createSymbolicLink(link, root);
            DiskUsageScanner scan = new DiskUsageScanner(() -> false);
            scan.scan(root);
            assertEquals(scan.errors, 0L);
            assertEquals(scan.root.bytes, 320L);
            assertEquals(scan.root.files, links ? 3L : 2L);
            assertEquals(scan.root.folders, 2L);
            assertEquals(scan.root.children.get(1).path(), small);
            DiskUsageScanner.Node sub = scan.root.children.get(0);
            assertEquals(sub.fraction(), .8, .0001);
            assertEquals(sub.children.get(0).path(), file);
            assertTrue(sub.children.get(1).children.isEmpty());
            assertEquals(sub.children.get(1).fraction(), 0.0);
            AtomicInteger visits = new AtomicInteger();
            DiskUsageScanner stopped = new DiskUsageScanner(() -> visits.incrementAndGet() > 2);
            stopped.scan(root);
            assertEquals(stopped.files + stopped.folders, 0L);
        } finally {
            for (Path p : new Path[]{link, file, small, empty, folder, root}) Files.deleteIfExists(p);
        }
    }
}
