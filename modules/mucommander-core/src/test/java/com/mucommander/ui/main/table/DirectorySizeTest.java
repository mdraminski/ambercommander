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
    private static class ScanFixture extends FileTableModel implements FileTableModel.SizeView {
        final java.awt.Container parent = new java.awt.Container();
        CalculateDirectorySizeWorker current;

        @Override public java.awt.Container getParent() { return parent; }
        @Override public void fireMarkedFilesChangedEvent() {}
        @Override public void repaint() {}

        // Control callback ordering without depending on file system or EDT timing.
        @Override void executeScan(CalculateDirectorySizeWorker worker) { current = worker; }

        Object size(int index) {
            return getValueAt(getFirstMarkableRow() + index, Column.SIZE.ordinal());
        }
    }

    @Test
    public void refreshDuringScanDiscardsLateResults1550() throws Exception {
        com.mucommander.text.CustomDateFormat.updateDateFormat();
        Path root = Files.createTempDirectory("scan-refresh");
        Path first = Files.createDirectory(root.resolve("first"));
        Path second = Files.createDirectory(root.resolve("second"));
        Path data = Files.write(first.resolve("data"), new byte[128]);
        try {
            var provider = new LocalProtocolProvider();
            AbstractFile folder = provider.getFile(FileURL.getFileURL(root.toString()), Map.of());
            AbstractFile[] children = {provider.getFile(FileURL.getFileURL(first.toString()), Map.of()),
                    provider.getFile(FileURL.getFileURL(second.toString()), Map.of())};
            var model = new ScanFixture();
            model.setCurrentFolder(folder, children.clone());
            Object unknown = model.size(0);
            model.startDirectorySizeCalculation(model);
            var old = model.current;
            old.process(List.of(32L));
            assertNotEquals(model.size(0), unknown);
            model.setCurrentFolder(folder, children.clone());
            assertTrue(old.isCancelled());
            assertNull(model.getDirectoryScanProgress());
            assertEquals(model.size(0), unknown);
            assertEquals(model.size(1), unknown);
            assertEquals(model.parent.getCursor().getType(), java.awt.Cursor.DEFAULT_CURSOR);

            model.startDirectorySizeCalculation(model);
            var fresh = model.current;
            old.process(List.of(64L));
            model.directorySizeFinished(old, model, 64L);
            assertSame(model.current, fresh);
            assertEquals(model.getDirectoryScanProgress().bytes, 0L);
            assertEquals(model.getDirectoryScanProgress().total, 2);
            Long full = fresh.doInBackground();
            assertEquals(full, Long.valueOf(128));
            model.directorySizeFinished(fresh, model, full);
            assertEquals(model.size(0), com.mucommander.text.SizeFormat.format(128, FileTableModel.getSizeFormat()));

            var batch = model.getDirectoryScanProgress();
            assertEquals(batch.completed, 1);
            assertEquals(batch.bytes, 128L);
            model.current.process(List.of(42L));
            assertEquals(model.getDirectoryScanProgress().bytes, 170L);
            model.cancelDirectoryScan(batch.id);
            assertNull(model.getDirectoryScanProgress());
            assertEquals(model.size(1), unknown);
            model.startDirectorySizeCalculation(model);
            model.cancelDirectoryScan(batch.id);
            assertEquals(model.getDirectoryScanProgress().total, 1);
            assertEquals(model.getDirectoryScanProgress().bytes, 0L);
            assertEquals(model.getDirectoryScanProgress().folder, "second");
            model.cancelDirectoryScan(model.getDirectoryScanProgress().id);
        } finally {
            Files.delete(data);
            Files.delete(first);
            Files.delete(second);
            Files.delete(root);
        }
    }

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
