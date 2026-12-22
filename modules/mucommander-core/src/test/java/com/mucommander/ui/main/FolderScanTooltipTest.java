/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.main;

import java.awt.Font;
import javax.swing.JLabel;

import org.testng.annotations.Test;
import static org.testng.Assert.*;

public class FolderScanTooltipTest {
    @Test
    public void compactTooltipPreservesBothEndsAndFitsSummaryWidth() {
        var metrics = new JLabel().getFontMetrics(new Font(Font.DIALOG, Font.PLAIN, 14));
        assertEquals(BackgroundTasksPanel.compactFolder("Docs", metrics, 240), "Docs");
        assertEquals(BackgroundTasksPanel.compactFolder("A\nB", metrics, 240), "A B");
        String name = "Photos_" + "📁".repeat(80) + "_2026";
        String compact = BackgroundTasksPanel.compactFolder(name, metrics, 240);
        assertTrue(compact.startsWith("Photos_"));
        assertTrue(compact.endsWith("_2026"));
        assertTrue(compact.contains("..."));
        assertTrue(metrics.stringWidth(compact) <= 240);
        assertTrue(compact.codePoints().noneMatch(c -> c >= 0xd800 && c <= 0xdfff));
    }

    @Test
    public void limitsFolderToTwoLinesAndPreservesSuffix() {
        var metrics = new JLabel().getFontMetrics(new Font(Font.DIALOG, Font.PLAIN, 14));
        assertEquals(BackgroundTasksPanel.wrapFolder("Docs", metrics, 180), "Docs");
        String name = "Folder: Photos_" + "📁".repeat(75) + "\n_2026";
        String wrapped = BackgroundTasksPanel.wrapFolder(name, metrics, 180);
        assertEquals(wrapped.split("\n").length, 2);
        assertTrue(wrapped.startsWith("Folder: Photos_"));
        assertTrue(wrapped.contains("\n..."));
        assertTrue(wrapped.endsWith("_2026"));
        for (String line : wrapped.split("\n"))
            assertTrue(metrics.stringWidth(line) <= 180);
        assertTrue(wrapped.codePoints().noneMatch(c -> c >= 0xd800 && c <= 0xdfff));
    }

    @Test
    public void wrapsLongNamesWithoutLosingCharactersOrInterpretingMarkup() {
        var metrics = new JLabel().getFontMetrics(new Font(Font.DIALOG, Font.PLAIN, 14));
        String folder = "Folder: " + "Documents_".repeat(2) + "<b>&📁";
        int width = Math.max(metrics.stringWidth("Folder: Documents_"), metrics.stringWidth("Documents_<b>&📁"));
        String wrapped = BackgroundTasksPanel.wrapFolder(folder, metrics, width);
        assertEquals(wrapped.replace("\n", ""), folder);
        String html = BackgroundTasksPanel.escapeLines(wrapped);
        assertTrue(html.contains("<br>"));
        assertTrue(html.contains("&lt;"));
        for (String line : html.split("<br>")) {
            String plain = line.replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&");
            assertTrue(metrics.stringWidth(plain) <= width);
            assertFalse(Character.isLowSurrogate(plain.charAt(0)));
        }
        assertEquals(html.replace("<br>", ""), folder.replace("<b>&", "&lt;b&gt;&amp;"));
    }
}
