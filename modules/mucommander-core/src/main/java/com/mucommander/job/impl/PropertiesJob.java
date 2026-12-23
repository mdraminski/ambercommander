/*
 * Modified for AmberCommander in 2026. Original author: Maxence Bernard.
 *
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


package com.mucommander.job.impl;

import com.mucommander.commons.file.AbstractFile;
import com.mucommander.commons.file.protocol.local.LocalFile;
import com.mucommander.commons.file.protocol.local.UNCFile;
import com.mucommander.conf.MuConfigurations;
import com.mucommander.conf.MuPreference;
import com.mucommander.conf.MuPreferences;
import com.mucommander.core.LocalFileTreeScanner;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/** Collects summary and direct-child usage in a single traversal. */
public final class PropertiesJob {
    public static final class Entry {
        public final String name;
        public final long bytes;

        private Entry(String name, long bytes) {
            this.name = name;
            this.bytes = bytes;
        }
    }

    public static final class Summary {
        public final long files;
        public final long folders;
        public final long bytes;
        public final long unreadable;
        public final long entries;
        public final List<Entry> largest;

        private Summary(PropertiesJob job, List<Entry> largest) {
            files = job.files;
            folders = job.folders;
            bytes = job.bytes;
            unreadable = job.unreadable;
            entries = job.entries;
            this.largest = largest;
        }
    }

    private final int displayLimit;
    private static final Comparator<Entry> BY_SIZE = Comparator.comparingLong((Entry entry) -> entry.bytes)
            .thenComparing(entry -> entry.name, Comparator.reverseOrder());
    private static final long REFRESH_INTERVAL = TimeUnit.MILLISECONDS.toNanos(300);

    private final BooleanSupplier cancelled;
    private final Consumer<Summary> progress;
    private final PriorityQueue<Entry> largest = new PriorityQueue<>(BY_SIZE);
    private long files;
    private long folders;
    private long bytes;
    private long unreadable;
    private long entries;
    private long lastRefresh = System.nanoTime();

    private PropertiesJob(int displayLimit, BooleanSupplier cancelled, Consumer<Summary> progress) {
        if (displayLimit < MuPreferences.MIN_SIZE_BREAKDOWN_LIMIT || displayLimit > MuPreferences.MAX_SIZE_BREAKDOWN_LIMIT)
            throw new IllegalArgumentException("Invalid size breakdown limit: " + displayLimit);
        this.displayLimit = displayLimit;
        this.cancelled = cancelled;
        this.progress = progress;
    }

    public static int configuredLimit() {
        int value = MuConfigurations.getPreferences().getVariable(MuPreference.SIZE_BREAKDOWN_LIMIT,
                MuPreferences.DEFAULT_SIZE_BREAKDOWN_LIMIT);
        return value >= MuPreferences.MIN_SIZE_BREAKDOWN_LIMIT && value <= MuPreferences.MAX_SIZE_BREAKDOWN_LIMIT
                ? value : MuPreferences.DEFAULT_SIZE_BREAKDOWN_LIMIT;
    }

    public static Summary scan(List<AbstractFile> selection, boolean analyzeFolder,
                               BooleanSupplier cancelled, Consumer<Summary> progress) {
        return scan(selection, analyzeFolder, configuredLimit(), cancelled, progress);
    }

    public static Summary scan(List<AbstractFile> selection, boolean analyzeFolder, int displayLimit,
                               BooleanSupplier cancelled, Consumer<Summary> progress) {
        PropertiesJob job = new PropertiesJob(displayLimit, cancelled, progress);
        if (analyzeFolder && !cancelled.getAsBoolean()) {
            job.scanContents(selection.get(0));
        } else {
            for (AbstractFile file : selection) {
                if (cancelled.getAsBoolean()) {
                    break;
                }
                job.scanEntry(file);
            }
        }
        List<Entry> entries = job.largest.stream().sorted(BY_SIZE.reversed())
                .collect(Collectors.toUnmodifiableList());
        return new Summary(job, entries);
    }

    private void scanContents(AbstractFile directory) {
        Path path = localPath(directory);
        if (path != null) {
            scanLocal(path, true);
            return;
        }

        try {
            // Validate the selected directory again in case it changed after the dialog opened.
            if (directory.isSymlink() || !directory.isDirectory()) {
                unreadable++;
                return;
            }
            for (AbstractFile child : directory.ls()) {
                if (cancelled.getAsBoolean()) {
                    return;
                }
                if (child == null) {
                    unreadable++;
                    continue;
                }
                long before = bytes;
                scanEntry(child);
                addUsageEntry(child.getName(), bytes - before);
            }
        } catch (IOException | SecurityException e) {
            unreadable++;
        }
    }

    private void scanLocal(Path root, boolean analyzeFolder) {
        try {
            new LocalFileTreeScanner(cancelled) {
                private int depth;
                private long bytesBeforeChild;

                @Override
                protected void directoryStarted(Path directory) {
                    if (!analyzeFolder || depth > 0) {
                        folders++;
                    }
                    if (analyzeFolder && depth == 1) {
                        bytesBeforeChild = bytes;
                    }
                    depth++;
                    publishProgress();
                }

                @Override
                protected void directoryFinished(Path directory) {
                    depth--;
                    if (analyzeFolder && depth == 1) {
                        addUsageEntry(directory.getFileName().toString(), bytes - bytesBeforeChild);
                    }
                }

                @Override
                protected void fileVisited(Path file, long size) {
                    if (analyzeFolder && depth == 0) {
                        // The inspected path is no longer a real directory.
                        unreadable++;
                        return;
                    }
                    files++;
                    long before = bytes;
                    addBytes(size);
                    if (analyzeFolder && depth == 1) {
                        addUsageEntry(file.getFileName().toString(), bytes - before);
                    }
                    publishProgress();
                }

                @Override
                protected void readFailed(Path path, IOException error) {
                    unreadable++;
                    publishProgress();
                }

                @Override
                protected void failedEntry(Path path) {
                    if (!analyzeFolder || depth > 0) {
                        // Opening a directory can fail even when its metadata is readable.
                        try {
                            if (Files.readAttributes(path, BasicFileAttributes.class,
                                    LinkOption.NOFOLLOW_LINKS).isDirectory()) {
                                folders++;
                            }
                        } catch (IOException | SecurityException ignored) {
                            // The entry was already counted as unreadable.
                        }
                    }
                    if (analyzeFolder && depth == 1) {
                        addUsageEntry(path.getFileName().toString(), 0);
                    }
                }
            }.scan(root);
        } catch (IOException | SecurityException e) {
            unreadable++;
        }
    }

    private void addUsageEntry(String name, long size) {
        entries++;
        Entry entry = new Entry(name, size);
        if (largest.size() < displayLimit) {
            largest.add(entry);
        } else if (BY_SIZE.compare(entry, largest.element()) > 0) {
            largest.remove();
            largest.add(entry);
        }
    }

    private void addBytes(long size) {
        if (size < 0 || size > Long.MAX_VALUE - bytes) {
            unreadable++;
        } else {
            bytes += size;
        }
    }

    private void publishProgress() {
        long now = System.nanoTime();
        if (now - lastRefresh >= REFRESH_INTERVAL) {
            lastRefresh = now;
            progress.accept(new Summary(this, List.of()));
        }
    }

    private void scanEntry(AbstractFile root) {
        ArrayDeque<Iterator<AbstractFile>> pending = new ArrayDeque<>();
        pending.push(List.of(root).iterator());
        while (!pending.isEmpty() && !cancelled.getAsBoolean()) {
            if (!pending.peek().hasNext()) {
                pending.pop();
                continue;
            }

            AbstractFile file = pending.peek().next();
            if (file == null) {
                unreadable++;
                continue;
            }
            try {
                Path path = localPath(file);
                if (path != null) {
                    scanLocal(path, false);
                } else if (file.isSymlink()) {
                    files++;
                } else if (file.isDirectory()) {
                    folders++;
                    if (!cancelled.getAsBoolean()) {
                        pending.push(Arrays.asList(file.ls()).iterator());
                    }
                } else {
                    files++;
                    addBytes(file.getSize());
                }
            } catch (IOException | SecurityException e) {
                unreadable++;
            }
            publishProgress();
        }
    }

    /** Returns the native path when the platform exposes local or Windows UNC attributes. */
    public static Path localPath(AbstractFile file) {
        if ((file.hasAncestor(LocalFile.class) || file.hasAncestor(UNCFile.class))
                && file.getUnderlyingFileObject() instanceof File) {
            return ((File) file.getUnderlyingFileObject()).toPath();
        }
        return null;
    }
}
