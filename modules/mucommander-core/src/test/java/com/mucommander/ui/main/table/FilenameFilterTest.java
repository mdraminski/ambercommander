/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.main.table;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.Map;

import com.mucommander.commons.file.AbstractFile;
import com.mucommander.commons.file.FileURL;
import com.mucommander.commons.file.protocol.local.LocalProtocolProvider;
import com.mucommander.text.CustomDateFormat;
import org.testng.annotations.Test;

import static org.testng.Assert.*;

public class FilenameFilterTest {
    @Test
    public void matchesFragmentsAndWholeNamePatternsCaseInsensitively() {
        var filter = new FilenameFilterExpression(" *.jpg, *.HEIC, Umowa, img-?.png, *.c++ ");
        assertTrue(filter.matches("DSC001.JPG"));
        assertTrue(filter.matches("zdjęcie.heic"));
        assertTrue(filter.matches("nowa-umowa-2026.pdf"));
        assertTrue(filter.matches("IMG-🍂.png"));
        assertTrue(filter.matches("demo.c++"));
        assertTrue(new FilenameFilterExpression("zdjęcie").matches(
                Normalizer.normalize("nowe-ZDJĘCIE.jpg", Normalizer.Form.NFD)));
        assertFalse(filter.matches("demo.cc"));
        assertFalse(filter.matches("img-12.png"));
        assertFalse(filter.matches("photo.jpg.backup"));
        assertTrue(new FilenameFilterExpression(" , ").matches("all files"));
    }

    @Test
    public void keepsFoldersAndVisibleMarksButPermanentlyUnmarksHiddenFiles() throws IOException {
        CustomDateFormat.updateDateFormat();
        Path root = Files.createTempDirectory("amber-file-filter");
        Path photos = root.resolve("Photos");
        Path report = root.resolve("Report.pdf");
        Path image = root.resolve("image.HEIC");
        Path secondImage = photos.resolve("second.heic");
        Path secondReport = photos.resolve("second.pdf");
        try {
            Files.createDirectory(photos);
            Files.write(report, new byte[3]);
            Files.write(image, new byte[7]);
            Files.createFile(secondImage);
            Files.createFile(secondReport);

            var model = new FileTableModel();
            var otherPanel = new FileTableModel();
            model.setCurrentFolder(local(root), new AbstractFile[]{local(report), local(image), local(photos)});
            otherPanel.setCurrentFolder(local(root), new AbstractFile[]{local(report), local(image), local(photos)});
            int first = model.getFirstMarkableRow();
            model.setRowMarked(first, true);
            model.setRowMarked(first + 1, true);

            model.setFilenameFilter(new FilenameFilterExpression("*.heic"));
            assertEquals(model.getFileCount(), 2);
            assertEquals(model.getCachedFiles().length, 2);
            assertEquals(model.getMatchingFiles(), 1);
            assertEquals(model.getTotalFiles(), 2);
            assertEquals(model.getFileAt(1).getName(), "Photos");
            assertEquals(model.getMarkedFiles().size(), 1);
            assertEquals(model.getMarkedFiles().elementAt(0).getName(), "image.HEIC");
            assertEquals(model.getTotalMarkedSize(), 7L);
            assertEquals(otherPanel.getFileCount(), 3);

            // Rebuilding display values while filtering must also refresh the hidden entries.
            model.fillCellCache();
            model.setFilenameFilter(new FilenameFilterExpression(""));
            assertEquals(model.getValueAt(first, Column.NAME.ordinal()), "Report.pdf");
            assertFalse(model.isRowMarked(first));
            assertTrue(model.isRowMarked(first + 1));

            model.setFilenameFilter(new FilenameFilterExpression("*.heic"));
            model.setCurrentFolder(local(photos), new AbstractFile[]{local(secondImage), local(secondReport)});
            assertEquals(model.getFileCount(), 1);
            assertEquals(model.getFileAt(0).getName(), "second.heic");
        } finally {
            Files.deleteIfExists(secondImage);
            Files.deleteIfExists(secondReport);
            Files.deleteIfExists(report);
            Files.deleteIfExists(image);
            Files.deleteIfExists(photos);
            Files.deleteIfExists(root);
        }
    }

    @Test
    public void quickSearchNarrowsTheFilteredPanelAndRestoresMarksAndFolders() throws IOException {
        CustomDateFormat.updateDateFormat();
        Path root = Files.createTempDirectory("amber-quick-search");
        Path photos = root.resolve("Photos");
        Path image = root.resolve("Sun.jpg");
        Path report = root.resolve("Sun.pdf");
        try {
            Files.createDirectory(photos);
            Files.createFile(image);
            Files.createFile(report);
            var model = new FileTableModel();
            model.setCurrentFolder(local(root), new AbstractFile[]{local(report), local(image), local(photos)});
            model.setFilenameFilter(new FilenameFilterExpression("*.jpg"));
            model.setRowMarked(model.getFirstMarkableRow(), true);

            model.setQuickSearch("SU");
            assertEquals(model.getFileCount(), 1);
            assertEquals(model.getFileAt(0).getName(), "Sun.jpg");
            model.setQuickSearch("sun*");
            assertEquals(model.getFileCount(), 0);
            model.setQuickSearch("s");
            assertEquals(model.getFileCount(), 2);
            model.setQuickSearch("pho");
            assertEquals(model.getFileAt(0).getName(), "Photos");
            assertTrue(model.getMarkedFiles().isEmpty());
            model.setQuickSearch("");
            assertEquals(model.getFileCount(), 2);
            assertEquals(model.getMarkedFiles().elementAt(0).getName(), "Sun.jpg");
            assertEquals(model.getMatchingFiles(), 1);
            assertEquals(model.getTotalFiles(), 2);

            model.setQuickSearch("sun");
            model.setCurrentFolder(local(photos), new AbstractFile[0]);
            model.setQuickSearch("");
            assertEquals(model.getFileCount(), 0);
        } finally {
            Files.deleteIfExists(report);
            Files.deleteIfExists(image);
            Files.deleteIfExists(photos);
            Files.deleteIfExists(root);
        }
    }

    private static AbstractFile local(Path path) throws IOException {
        return new LocalProtocolProvider().getFile(FileURL.getFileURL(path.toString()), Map.of());
    }
}
