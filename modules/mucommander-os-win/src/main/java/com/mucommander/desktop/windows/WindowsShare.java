/*
 * This file is part of muCommander, http://www.mucommander.com
 *
 * muCommander is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * muCommander is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.mucommander.desktop.windows;

import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;

final class WindowsShare {
    private WindowsShare() {}

    static CompletionStage<Boolean> show(List<File> files) {
        var selection = List.copyOf(files);
        return CompletableFuture.supplyAsync(() -> {
            try {
                return run(selection);
            } catch (IOException e) {
                throw new CompletionException(e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new CompletionException(e);
            }
        });
    }

    private static boolean run(List<File> files) throws IOException, InterruptedException {
        var dir = Files.createTempDirectory("AmberShare-");
        var helper = dir.resolve("AmberShare.exe");
        try {
            try (var in = WindowsShare.class.getResourceAsStream("AmberShare.exe")) {
                if (in == null)
                    throw new IOException("Missing Windows Share component");
                Files.copy(in, helper);
            }
            var process = new ProcessBuilder(helper.toString()).directory(dir.toFile()).start();
            try {
                try (var output = new DataOutputStream(process.getOutputStream())) {
                    writeSelection(output, files);
                }
                int status = process.waitFor();
                if (status != 0 && status != 1)
                    throw new IOException("Windows Share failed: 0x" + Integer.toHexString(status));
                return status == 1;
            } finally {
                if (process.isAlive())
                    process.destroyForcibly();
            }
        } finally {
            Files.deleteIfExists(helper);
            Files.deleteIfExists(dir);
        }
    }

    // Length-prefixed UTF-16 paths keep names out of the command line.
    static void writeSelection(DataOutputStream output, List<File> files) throws IOException {
        if (files.isEmpty())
            throw new IOException("Nothing to share");
        for (File file : files) {
            if (!file.isFile())
                throw new IOException("Expected a local file");
            String path = file.getAbsolutePath();
            output.writeInt(Integer.reverseBytes(path.length()));
            output.write(path.getBytes(StandardCharsets.UTF_16LE));
        }
        output.writeInt(0);
    }
}
