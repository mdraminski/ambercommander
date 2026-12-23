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
    public void navigationAndLargestFoldersUseSnapshotAndSelectedMetric() {
        Path path = Path.of("snapshot").toAbsolutePath();
        DiskUsageScanner.Node root = new DiskUsageScanner.Node(path,null,true);
        new DiskUsageScanner.Node(path.resolve("large-file"),root,false).bytes = 100;
        for (int i=1; i<=7; i++) {
            DiskUsageScanner.Node folder = new DiskUsageScanner.Node(path.resolve("item"+i),root,true);
            folder.bytes = i;
            folder.allocated = 8-i;
        }
        root.sortEntries(true, () -> false);
        assertSame(root.findFolder(path),root);
        assertNull(root.findFolder(path.getParent()));
        assertNull(root.findFolder(path.resolve("large-file")));
        assertNull(root.findFolder(path.resolve("missing")));
        assertEquals(root.largestFolders(false,5).size(),5);
        assertSame(root.largestFolders(false,5).get(0),root.findFolder(path.resolve("item7")));
        assertSame(root.largestFolders(true,5).get(0),root.findFolder(path.resolve("item1")));
        assertEquals(root.largestFolders(true,5).get(4).name,"item5");
    }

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
            assertEquals(sub.fraction(false), .8, .0001);
            assertEquals(sub.children.get(0).path(), file);
            assertTrue(sub.children.get(1).children.isEmpty());
            assertEquals(sub.children.get(1).fraction(false), 0.0);
            AtomicInteger visits = new AtomicInteger();
            DiskUsageScanner stopped = new DiskUsageScanner(() -> visits.incrementAndGet() > 2);
            stopped.scan(root);
            assertEquals(stopped.files + stopped.folders, 0L);
        } finally {
            for (Path p : new Path[]{link, file, small, empty, folder, root}) Files.deleteIfExists(p);
        }
    }

    @Test
    public void hardLinksShareAllocationButKeepLogicalLengths() throws Exception {
        Path root = Files.createTempDirectory("disk-links");
        Path file = root.resolve("file");
        Path link = root.resolve("link");
        try {
            Files.write(file, new byte[16384]);
            DiskUsageScanner single = new DiskUsageScanner(() -> false);
            single.scan(root);
            if (!single.available) throw new org.testng.SkipException("Allocation not supported");
            Files.createLink(link, file);
            DiskUsageScanner both = new DiskUsageScanner(() -> false);
            both.scan(root);
            assertTrue(both.available);
            assertEquals(both.root.bytes, 32768L);
            assertEquals(both.root.allocated, single.root.allocated);
            assertEquals(both.root.entries(true).get(1).allocated, 0L);
            assertEquals(both.root.entries(false).get(0).fraction(false), .5);
        } finally {
            Files.deleteIfExists(link);
            Files.deleteIfExists(file);
            Files.deleteIfExists(root);
        }
    }

    @Test
    public void ordersAndFractionsFollowSelectedMetric() {
        DiskUsageScanner.Node parent = new DiskUsageScanner.Node(Path.of("root"), null, true);
        DiskUsageScanner.Node sparse = new DiskUsageScanner.Node(Path.of("sparse"), parent, false);
        parent.bytes = 100;
        parent.allocated = 20;
        sparse.bytes = 80;
        sparse.allocated = 0;
        DiskUsageScanner.Node dense = new DiskUsageScanner.Node(Path.of("dense"), parent, false);
        dense.bytes = dense.allocated = 20;
        parent.sortEntries(true, () -> false);
        assertSame(parent.entries(false).get(0), sparse);
        assertSame(parent.entries(true).get(0), dense);
        assertEquals(dense.fraction(true), 1.0);
        assertEquals(sparse.fraction(false), .8);
        assertEquals(sparse.fraction(true), 0.0);
        parent.allocated = 0;
        assertEquals(sparse.fraction(true), 0.0);
    }

    @Test
    public void rejectReplacementAndRootAsDeletionTargets() throws Exception {
        Path root = Files.createTempDirectory("disk-identity");
        Path file = root.resolve("file");
        Path moved = root.resolve("moved");
        try {
            Files.write(file, new byte[12]);
            DiskUsageScanner scan = new DiskUsageScanner(() -> false);
            scan.scan(root);
            assertFalse(scan.root.canDelete());
            DiskUsageScanner.Node target = scan.root.children.get(0);
            if (target.canDelete()) assertTrue(target.matchesScan());
            Files.move(file, moved);
            Files.write(file, new byte[12]);
            assertFalse(target.matchesScan());
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(moved);
            Files.deleteIfExists(root);
        }
    }

    @Test
    public void labelBoundsRespectRingThicknessAndSectorAngle() {
        assertEquals(SunburstPanel.labelWidth(100, 112, 90, 14), 0);
        assertEquals(SunburstPanel.labelWidth(100, 160, 1, 14), 0);
        assertTrue(SunburstPanel.labelWidth(100, 160, 75, 28) > 60);
        assertTrue(SunburstPanel.labelWidth(100, 160, 75, 28)
                < SunburstPanel.labelWidth(100, 160, 75, 14));
    }
}
