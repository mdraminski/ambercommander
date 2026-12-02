package com.mucommander.ui.main.table;

import com.mucommander.commons.file.AbstractFile;
import com.mucommander.commons.file.FileURL;
import com.mucommander.commons.file.protocol.local.LocalProtocolProvider;
import org.testng.annotations.Test;

import java.awt.Color;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Map;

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
}
