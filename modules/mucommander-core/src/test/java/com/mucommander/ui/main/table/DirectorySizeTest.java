/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Based on the trolCommander folder sizes feature by Oleg Trifonov and contributors.
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.main.table;

import com.mucommander.commons.file.AbstractFile;
import com.mucommander.commons.file.FileURL;
import com.mucommander.commons.file.protocol.local.LocalProtocolProvider;
import com.mucommander.job.impl.PropertiesJob;
import org.testng.SkipException;
import org.testng.annotations.Test;

import java.awt.Color;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.testng.Assert.*;

public class DirectorySizeTest {
    @Test
    public void colorsSingleAndPairedScansByTheSameThresholds() {
        assertEquals(DirectorySizeColor.forSize(0, 0), DirectorySizeColor.ZERO);
        assertEquals(DirectorySizeColor.forSize(100, 100), DirectorySizeColor.RED);
        assertEquals(DirectorySizeColor.forSize(75, 100), DirectorySizeColor.RED);
        assertEquals(DirectorySizeColor.forSize(74, 100), DirectorySizeColor.ORANGE);
        assertEquals(DirectorySizeColor.forSize(50, 100), DirectorySizeColor.ORANGE);
        assertEquals(DirectorySizeColor.forSize(49, 100), DirectorySizeColor.YELLOW);
        assertEquals(DirectorySizeColor.forSize(25, 100), DirectorySizeColor.YELLOW);
        assertEquals(DirectorySizeColor.forSize(24, 100), DirectorySizeColor.GREEN);
        assertEquals(DirectorySizeColor.forSize(Long.MAX_VALUE / 2, Long.MAX_VALUE), DirectorySizeColor.YELLOW);
    }

    @Test
    public void emptyFolderBlueAdaptsToTheTheme() {
        assertEquals(DirectorySizeColor.ZERO.against(Color.WHITE, Color.WHITE), new Color(0x174684));
        Color dark = new Color(0x242931);
        Color onDark = DirectorySizeColor.ZERO.against(dark, dark);
        assertNotNull(onDark);
        assertTrue(onDark.getBlue() > onDark.getRed());
        assertTrue(onDark.getRed() > 0x17);
        assertNull(DirectorySizeColor.ZERO.against(Color.BLACK, Color.WHITE));
    }

    @Test
    public void localWalkDistinguishesEmptyFolderFromMissingDirectory() throws IOException {
        Path root = Files.createTempDirectory("amber-folder-size");
        Path nested = root.resolve("nested");
        Path file = nested.resolve("payload");
        try {
            AbstractFile folder = new LocalProtocolProvider().getFile(FileURL.getFileURL(root.toString()), Map.of());
            assertEquals(new CalculateDirectorySizeWorker(null, null, folder).doInBackground(), Long.valueOf(0));

            Files.createDirectory(nested);
            Files.write(file, new byte[128]);
            assertEquals(new CalculateDirectorySizeWorker(null, null, folder).doInBackground(), Long.valueOf(128));

            Files.delete(file);
            Files.delete(nested);
            Files.delete(root);
            expectThrows(NoSuchFileException.class,
                    () -> new CalculateDirectorySizeWorker(null, null, folder).doInBackground());
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(nested);
            Files.deleteIfExists(root);
        }
    }
    @Test
    public void localScansAgreeWithoutFollowingNestedLinks() throws IOException {
        Path fixture = Files.createTempDirectory("amber-folder-links");
        try {
            Path root = Files.createDirectory(fixture.resolve("root"));
            Path folder = Files.createDirectory(root.resolve("child"));
            Files.write(folder.resolve("payload"), new byte[128]);
            Path outside = Files.write(fixture.resolve("outside"), new byte[256]);
            Path rootLink;
            try {
                Files.createSymbolicLink(root.resolve("linked-file"), outside);
                Files.createSymbolicLink(root.resolve("cycle"), root);
                Files.createSymbolicLink(root.resolve("dangling"), fixture.resolve("missing"));
                rootLink = Files.createSymbolicLink(fixture.resolve("linked-root"), root);
            } catch (IOException | UnsupportedOperationException e) {
                throw new SkipException("Symbolic links are unavailable in this test environment", e);
            }

            AbstractFile local = new LocalProtocolProvider().getFile(FileURL.getFileURL(root.toString()), Map.of());
            AbstractFile link = new LocalProtocolProvider().getFile(FileURL.getFileURL(rootLink.toString()), Map.of());
            assertEquals(new CalculateDirectorySizeWorker(null, null, local).doInBackground(), Long.valueOf(128));
            assertEquals(new CalculateDirectorySizeWorker(null, null, link).doInBackground(), Long.valueOf(128));
            var summary = PropertiesJob.scan(List.of(local), true, () -> false, update -> {});
            assertEquals(summary.bytes, 128);
            assertEquals(summary.folders, 1);
            assertEquals(summary.files, 4);
            assertEquals(summary.unreadable, 0);
            assertEquals(summary.entries, 4);
            assertEquals(summary.largest.get(0).name, "child");
            assertEquals(summary.largest.get(0).bytes, 128);
            assertEquals(PropertiesJob.scan(List.of(link), false, () -> false, update -> {}).bytes, 0);
        } finally {
            try (var paths = Files.walk(fixture)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).collect(Collectors.toList())) {
                    Files.delete(path);
                }
            }
        }
    }
}
