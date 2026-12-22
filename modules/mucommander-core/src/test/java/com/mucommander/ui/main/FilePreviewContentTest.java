/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Based on the trolCommander opposite-panel preview feature by Oleg Trifonov and contributors.
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.main;

import com.mucommander.commons.file.FileFactory;
import org.testng.annotations.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

public class FilePreviewContentTest {
    @Test
    public void rendersSvgAsAnImageAndRejectsUnreadableSvg() throws Exception {
        Path file = Files.createTempFile("amber-preview", ".SVG");
        try {
            Files.writeString(file, "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"80\" height=\"40\">"
                    + "<rect width=\"80\" height=\"40\" fill=\"#ff8800\"/></svg>");
            var preview = FilePreviewContent.read(FileFactory.getFile(file.toString()));
            assertEquals(preview.kind, FilePreviewContent.Kind.IMAGE);
            assertEquals(preview.image.getWidth(), 1600);
            assertEquals(preview.image.getHeight(), 800);
            assertEquals(preview.image.getRGB(100, 100), 0xffff8800);

            Files.write(file, new byte[] {0x1f, (byte) 0x8b});
            assertEquals(FilePreviewContent.read(FileFactory.getFile(file.toString())).kind,
                    FilePreviewContent.Kind.UNSUPPORTED);
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test
    public void formatsMarkdownAndKeepsUntrustedMarkupInert() throws Exception {
        Path file = Files.createTempFile("amber-preview", ".MD");
        try {
            String source = String.join("\n",
                    "# Heading",
                    "- **Bold**",
                    "1. [Example](https://example.com/)",
                    "```sh",
                    "echo <file>",
                    "```",
                    "<img src=\"https://example.com/tracker\">",
                    "[local](file:///tmp/other.md)");
            Files.writeString(file, source);
            var preview = FilePreviewContent.read(FileFactory.getFile(file.toString()));
            assertEquals(preview.kind, FilePreviewContent.Kind.MARKDOWN);
            assertEquals(preview.text, source);
            assertTrue(preview.renderedMarkdown.contains("<h1>Heading</h1>"));
            assertTrue(preview.renderedMarkdown.contains("<ul><li><b>Bold</b></li></ul>"));
            assertTrue(preview.renderedMarkdown.contains("<ol><li><a href=\"https://example.com/\">Example</a></li></ol>"));
            assertTrue(preview.renderedMarkdown.contains("<pre>echo &lt;file&gt;\n</pre>"));
            assertFalse(preview.renderedMarkdown.contains("<img"));
            assertFalse(preview.renderedMarkdown.contains("href=\"file:"));
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test
    public void previewsTextAndKeepsCompleteCharactersAtTheLimit() throws Exception {
        Path file = Files.createTempFile("amber-preview", ".txt");
        try {
            String text = "Zażółć gęślą jaźń";
            Files.write(file, text.getBytes(StandardCharsets.UTF_16));
            var preview = FilePreviewContent.read(FileFactory.getFile(file.toString()));
            assertEquals(preview.kind, FilePreviewContent.Kind.TEXT);
            assertEquals(preview.text, text);
            assertFalse(preview.truncated);

            String prefix = "a".repeat(65_535);
            Files.writeString(file, prefix + "€€");
            preview = FilePreviewContent.read(FileFactory.getFile(file.toString()));
            assertEquals(preview.kind, FilePreviewContent.Kind.TEXT);
            assertEquals(preview.text, prefix);
            assertTrue(preview.truncated);
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test
    public void previewsRasterImagesByContentAndRejectsBinaryFiles() throws Exception {
        Path file = Files.createTempFile("amber-preview", ".data");
        try {
            var image = new BufferedImage(2000, 100, BufferedImage.TYPE_INT_ARGB);
            assertTrue(ImageIO.write(image, "png", file.toFile()));
            var preview = FilePreviewContent.read(FileFactory.getFile(file.toString()));
            assertEquals(preview.kind, FilePreviewContent.Kind.IMAGE);
            assertEquals(preview.image.getWidth(), 1000);
            assertEquals(preview.image.getHeight(), 50);

            Files.write(file, new byte[] {1, 0, 2, 0, 3, 0, 4});
            assertEquals(FilePreviewContent.read(FileFactory.getFile(file.toString())).kind,
                    FilePreviewContent.Kind.UNSUPPORTED);
        } finally {
            Files.deleteIfExists(file);
        }
    }
}
