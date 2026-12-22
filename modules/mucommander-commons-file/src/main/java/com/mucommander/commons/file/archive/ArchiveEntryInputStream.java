/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */

package com.mucommander.commons.file.archive;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;

/** Streams an archive entry from a decoder that writes to an output stream. */
public final class ArchiveEntryInputStream extends InputStream {
    private final PipedInputStream input = new PipedInputStream(64 * 1024);
    private volatile IOException failure;

    @FunctionalInterface
    public interface Extractor {
        void extract(OutputStream output) throws IOException;
    }

    public ArchiveEntryInputStream(Extractor extractor) throws IOException {
        var output = new PipedOutputStream(input);
        var worker = new Thread(() -> {
            try (output) {
                try {
                    extractor.extract(output);
                } catch (IOException e) {
                    failure = e;
                } catch (RuntimeException | LinkageError e) {
                    failure = new IOException("Archive decoder failed", e);
                }
            } catch (IOException e) {
                if (failure == null)
                    failure = e;
            }
        }, "Archive entry extraction");
        worker.setDaemon(true);
        worker.start();
    }

    private int checkEnd(int value) throws IOException {
        if (value == -1 && failure != null)
            throw failure;
        return value;
    }

    @Override
    public int read() throws IOException {
        return checkEnd(input.read());
    }

    @Override
    public int read(byte[] bytes, int offset, int length) throws IOException {
        return checkEnd(input.read(bytes, offset, length));
    }

    @Override
    public void close() throws IOException {
        input.close();
    }
}
