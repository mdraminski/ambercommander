/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.core;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.function.BooleanSupplier;

/** Walks native paths without following links and uses the metadata supplied by NIO. */
public abstract class LocalFileTreeScanner extends SimpleFileVisitor<Path> {
    private final BooleanSupplier cancelled;

    protected LocalFileTreeScanner(BooleanSupplier cancelled) {
        this.cancelled = cancelled;
    }

    public final void scan(Path root) throws IOException {
        if (!cancelled.getAsBoolean()) {
            Files.walkFileTree(root, this);
        }
    }

    @Override
    public final FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes) throws IOException {
        if (cancelled.getAsBoolean()) {
            return FileVisitResult.TERMINATE;
        }
        entryAttributes(attributes);
        directoryStarted(directory);
        return FileVisitResult.CONTINUE;
    }

    @Override
    public final FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
        if (cancelled.getAsBoolean()) {
            return FileVisitResult.TERMINATE;
        }
        entryAttributes(attributes);
        // Links, pipes, sockets, and device nodes contribute no regular file bytes.
        if (attributes.isRegularFile()) regularFileVisited(file, attributes.size());
        else fileVisited(file, 0);
        return FileVisitResult.CONTINUE;
    }

    /** Metadata already read by walkFileTree, before the corresponding directory or file callback. */
    protected void entryAttributes(BasicFileAttributes attributes) {
    }

    protected void regularFileVisited(Path file, long bytes) throws IOException {
        fileVisited(file, bytes);
    }

    @Override
    public final FileVisitResult visitFileFailed(Path file, IOException error) throws IOException {
        if (cancelled.getAsBoolean()) {
            return FileVisitResult.TERMINATE;
        }
        readFailed(file, error);
        failedEntry(file);
        return FileVisitResult.CONTINUE;
    }

    @Override
    public final FileVisitResult postVisitDirectory(Path directory, IOException error) throws IOException {
        if (cancelled.getAsBoolean()) {
            return FileVisitResult.TERMINATE;
        }
        if (error != null) {
            readFailed(directory, error);
        }
        directoryFinished(directory);
        return FileVisitResult.CONTINUE;
    }

    protected void directoryStarted(Path directory) throws IOException {
    }

    protected void directoryFinished(Path directory) throws IOException {
    }

    protected abstract void fileVisited(Path file, long bytes) throws IOException;

    protected void readFailed(Path path, IOException error) throws IOException {
        throw error;
    }

    protected void failedEntry(Path path) throws IOException {
    }
}
