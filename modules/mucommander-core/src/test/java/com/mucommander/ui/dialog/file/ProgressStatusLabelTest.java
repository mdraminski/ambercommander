/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.dialog.file;

import javax.swing.SwingUtilities;
import org.testng.annotations.Test;

import static org.testng.Assert.*;

public class ProgressStatusLabelTest {
    @Test
    public void preservesSuffixAndRestoresFullStatusOnResize() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var label = new ProgressStatusLabel();
            // Some Linux fonts give 📄 zero advance. Keep the middle wide even then.
            String status = "Copying 'report-" + "part-📄".repeat(24) + "-final.pdf'";
            label.setStatus(status);
            int fullWidth = label.getPreferredSize().width;
            label.setSize(fullWidth / 2, 30);
            assertTrue(label.getText().startsWith("Copying 'report-"));
            assertTrue(label.getText().endsWith("-final.pdf'"));
            assertTrue(label.getText().contains("…"));
            assertTrue(label.getText().contains("📄"));
            assertFalse(label.getText().codePoints().anyMatch(c -> c >= 0xd800 && c <= 0xdfff));
            assertTrue(label.getPreferredSize().width <= label.getWidth());
            assertEquals(label.getToolTipText(), status);
            label.setSize(fullWidth, 30);
            assertEquals(label.getText(), status);
            assertNull(label.getToolTipText());
            label.setSize(fullWidth / 2, 30);
            label.setStatus("Finished");
            assertEquals(label.getText(), "Finished");
            assertNull(label.getToolTipText());
        });
    }

    @Test
    public void fitsEmojiOnlyMiddleEvenWhenBothEndsCannotFit() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var label = new ProgressStatusLabel();
            String status = "Copying 'report-" + "📄".repeat(90) + "-final.pdf'";
            label.setStatus(status);
            int fullWidth = label.getPreferredSize().width;
            label.setSize(fullWidth / 2, 30);
            assertTrue(label.getText().contains("…"));
            assertTrue(label.getPreferredSize().width <= label.getWidth());
            assertFalse(label.getText().codePoints().anyMatch(c -> c >= 0xd800 && c <= 0xdfff));
            assertEquals(label.getToolTipText(), status);
            label.setSize(fullWidth, 30);
            assertEquals(label.getText(), status);
            assertNull(label.getToolTipText());
        });
    }
}
