/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.desktop.windows;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class WindowsShareTest {
    @Test
    void preservesUnicodeAndSelectionOrder(@TempDir Path temp) throws IOException {
        var files = List.of(Files.createFile(temp.resolve("Amber One.txt")).toFile(),
                Files.createFile(temp.resolve("Zażółć & 🟠.png")).toFile());
        var bytes = new ByteArrayOutputStream();
        WindowsShare.writeSelection(new DataOutputStream(bytes), files);
        var input = ByteBuffer.wrap(bytes.toByteArray()).order(ByteOrder.LITTLE_ENDIAN);
        for (File file : files) {
            var name = new byte[input.getInt() * 2];
            input.get(name);
            assertEquals(file.getAbsolutePath(), new String(name, StandardCharsets.UTF_16LE));
        }
        assertEquals(0, input.getInt());
        assertFalse(input.hasRemaining());
    }

    @Test
    void rejectsEmptyOrMixedSelection(@TempDir Path temp) throws IOException {
        var out = new DataOutputStream(new ByteArrayOutputStream());
        var file = Files.createFile(temp.resolve("One.txt")).toFile();
        assertThrows(IOException.class, () -> WindowsShare.writeSelection(out, List.of()));
        assertThrows(IOException.class, () -> WindowsShare.writeSelection(out, List.of(file, temp.toFile())));
        assertThrows(IOException.class, () -> WindowsShare.writeSelection(out, List.of(file, temp.resolve("missing").toFile())));
    }
}
