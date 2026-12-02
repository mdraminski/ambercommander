/*
 * This file is part of trolCommander, http://www.trolsoft.ru/en/soft/trolcommander
 * Copyright (C) 2013-2016 Oleg Trifonov
 *
 * trolCommander is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * trolCommander is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.mucommander.ui.main.table;

import com.mucommander.commons.file.AbstractFile;
import com.mucommander.commons.file.protocol.local.LocalFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.SwingWorker;
import java.awt.Cursor;
import java.io.File;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

/** Calculates directory sizes outside the event dispatch thread. */
final class CalculateDirectorySizeWorker extends SwingWorker<Long, Long> {
    private static final Logger LOGGER = LoggerFactory.getLogger(CalculateDirectorySizeWorker.class);
    private static final long REFRESH_INTERVAL = TimeUnit.MILLISECONDS.toNanos(300);

    private final FileTableModel model;
    private final FileTable table;
    private final AbstractFile root;
    private long size;
    private long lastRefreshTime;

    CalculateDirectorySizeWorker(FileTableModel model, FileTable table, AbstractFile root) {
        this.model = model;
        this.table = table;
        this.root = root;
    }

    @Override
    protected Long doInBackground() throws IOException {
        lastRefreshTime = System.nanoTime();
        if (root.getAncestor() instanceof LocalFile && root.getUnderlyingFileObject() instanceof File) {
            Path path = ((File) root.getUnderlyingFileObject()).toPath();
            scanLocalDirectory(Files.isSymbolicLink(path) ? path.toRealPath() : path);
        } else {
            scanDirectory(root);
        }
        return size;
    }

    private void scanLocalDirectory(Path path) throws IOException {
        // NIO supplies metadata during the walk and reports unreadable entries as errors.
        Files.walkFileTree(path, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes) {
                return isCancelled() ? FileVisitResult.TERMINATE : FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                if (isCancelled()) {
                    return FileVisitResult.TERMINATE;
                }
                if (!attributes.isSymbolicLink()) {
                    if (path.equals(file)) {
                        throw new IOException("Folder is no longer a directory");
                    }
                    addSize(attributes.size());
                }
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private void scanDirectory(AbstractFile directory) throws IOException {
        if (isCancelled()) {
            return;
        }
        for (AbstractFile child : directory.ls()) {
            if (isCancelled()) {
                return;
            }
            if (!child.isSymlink()) {
                if (child.isDirectory()) {
                    scanDirectory(child);
                } else {
                    addSize(child.getSize());
                }
            }
        }
    }

    private void addSize(long bytes) throws IOException {
        if (bytes < 0) {
            throw new IOException("File size is unavailable");
        }
        size = Math.addExact(size, bytes);
        long now = System.nanoTime();
        if (now - lastRefreshTime >= REFRESH_INTERVAL) {
            lastRefreshTime = now;
            publish(size);
        }
    }

    @Override
    protected void process(List<Long> snapshots) {
        model.updateDirectorySizeProgress(this, table, snapshots.get(snapshots.size() - 1));
    }

    @Override
    protected void done() {
        Long completedSize = null;
        if (!isCancelled()) {
            try {
                completedSize = get();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (ExecutionException e) {
                LOGGER.debug("Could not calculate directory size", e.getCause());
            }
        }
        model.directorySizeFinished(this, table, completedSize);
    }

    void cancelScan() {
        cancel(true);
        if (table.getParent() != null) {
            table.getParent().setCursor(Cursor.getDefaultCursor());
        }
    }

    AbstractFile getFile() {
        return root;
    }
}
