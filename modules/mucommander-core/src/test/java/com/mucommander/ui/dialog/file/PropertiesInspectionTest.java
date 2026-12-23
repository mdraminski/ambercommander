/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.dialog.file;

import com.mucommander.commons.file.FileFactory;
import com.mucommander.job.impl.PropertiesJob;
import org.testng.SkipException;
import org.testng.annotations.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertTrue;

public class PropertiesInspectionTest {
    @Test
    public void summaryAndLargestEntriesIncludeHiddenAndNestedFiles() throws IOException {
        Path root = Files.createTempDirectory("amber-properties-usage");
        try {
            Path nested = Files.createDirectory(root.resolve("nested"));
            Files.write(nested.resolve("child"), new byte[100]);
            Files.write(root.resolve(".hidden"), new byte[50]);
            for (int i = 1; i <= 5; i++) {
                Files.write(root.resolve("file-" + i), new byte[i]);
            }

            var result = PropertiesJob.scan(List.of(FileFactory.getFile(root.toString())),
                    true, 5, () -> false, update -> {});
            assertEquals(result.bytes, 165);
            assertEquals(result.files, 7);
            assertEquals(result.folders, 1);
            assertEquals(result.unreadable, 0);
            assertEquals(result.entries, 7);
            assertEquals(result.largest.stream().map(entry -> entry.name).collect(Collectors.toList()),
                    List.of("nested", ".hidden", "file-5", "file-4", "file-3"));
            assertEquals(result.bytes - result.largest.stream().mapToLong(entry -> entry.bytes).sum(), 3);
        } finally {
            try (var paths = Files.walk(root)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).collect(Collectors.toList())) {
                    Files.delete(path);
                }
            }
        }
    }

    @Test
    public void breakdownLimitOnlyChangesDisplayedEntries() throws IOException {
        Path root = Files.createTempDirectory("amber-breakdown");
        try {
            for (int i = 1; i <= 52; i++)
                Files.write(root.resolve("file-" + i), new byte[i]);
            var selection = List.of(FileFactory.getFile(root.toString()));
            assertEquals(PropertiesJob.scan(selection, true, () -> false, update -> {}).largest.size(), 7);
            for (int limit : new int[]{1, 7, 50}) {
                var result = PropertiesJob.scan(selection, true, limit, () -> false, update -> {});
                assertEquals(result.entries, 52);
                assertEquals(result.bytes, 1378);
                assertEquals(result.largest.size(), limit);
                for (int i = 0; i < limit; i++)
                    assertEquals(result.largest.get(i).name, "file-" + (52 - i));
            }
        } finally {
            try (var paths = Files.walk(root)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).collect(Collectors.toList()))
                    Files.delete(path);
            }
        }
    }

    @Test
    public void inaccessibleSelectionIsReportedSeparatelyFromAnEmptyFolder() throws IOException {
        Path root = Files.createTempDirectory("amber-properties-missing");
        try {
            var directory = FileFactory.getFile(root.toString());
            Files.delete(root);
            var result = PropertiesJob.scan(List.of(directory), true, () -> false, update -> {});
            assertEquals(result.entries, 0);
            assertEquals(result.unreadable, 1);
        } finally {
            Files.deleteIfExists(root);
        }
    }

    @Test
    public void readsGroupAndOtherBitsFromTheFilesystem() throws IOException {
        Path file = Files.createTempFile("amber-properties-mode", ".txt");
        try {
            if (Files.getFileAttributeView(file, PosixFileAttributeView.class) == null) {
                throw new SkipException("POSIX mode is not available on this filesystem");
            }
            Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-r-----"));
            var permissions = FilePermissionsPanel.read(file);
            assertEquals(permissions.mode, "0640  ·  rw-r-----");
            assertNotNull(permissions.owner);
            assertNotNull(permissions.group);
            assertTrue(!permissions.group.isBlank());
        } finally {
            Files.deleteIfExists(file);
        }
    }
}
