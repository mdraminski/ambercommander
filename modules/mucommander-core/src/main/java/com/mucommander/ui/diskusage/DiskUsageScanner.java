/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.diskusage;

import com.mucommander.core.LocalFileTreeScanner;
import com.mucommander.commons.file.protocol.local.FileAllocation;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BooleanSupplier;

/** One walk. Keep names instead of a separate absolute path for every entry. */
final class DiskUsageScanner extends LocalFileTreeScanner {
    static final class Node {
        final String name;
        final Node parent;
        final List<Node> children;
        long bytes, allocated, files, folders;
        private List<Node> byAllocation;
        private Object key;

        // A modeless analyzer can outlive a rename, replacement or redirect of an ancestor.
        boolean canDelete() { return parent != null && key != null; }

        boolean matchesScan() {
            if (parent == null || key == null) return false;
            Path path = path();
            try {
                for (Node n = this; n != null; n = n.parent) {
                    BasicFileAttributes attrs = Files.readAttributes(path, BasicFileAttributes.class,
                            LinkOption.NOFOLLOW_LINKS);
                    if (attrs.isSymbolicLink() || !(attrs.isRegularFile() || attrs.isDirectory())
                            || n.folder() != attrs.isDirectory() || n.key == null || !n.key.equals(attrs.fileKey())) return false;
                    path = path.getParent();
                }
                return true;
            } catch (IOException | SecurityException ex) {
                return false;
            }
        }

        long size(boolean disk) { return disk ? allocated : bytes; }

        List<Node> entries(boolean disk) {
            return disk && byAllocation != null ? byAllocation : children;
        }

        Node findFolder(Path target) {
            Path base = path();
            if (!target.startsWith(base)) return null;
            Node folder = this;
            for (int i = base.getNameCount(); i < target.getNameCount(); i++) {
                Path part = target.getName(i);
                Node match = null;
                for (Node child : folder.children) {
                    if (child.folder() && part.equals(Path.of(child.name))) {
                        match = child;
                        break;
                    }
                }
                if (match == null) return null;
                folder = match;
            }
            return folder;
        }

        List<Node> largestFolders(boolean disk, int limit) {
            return entries(disk).stream().filter(Node::folder).limit(limit).collect(java.util.stream.Collectors.toList());
        }

        Node(Path path, Node parent, boolean directory) {
            name = parent == null ? path.toString() : path.getFileName().toString();
            this.parent = parent;
            children = directory ? new ArrayList<>() : null;
            if (parent != null) parent.children.add(this);
        }

        // Both views are prepared off the EDT. Share the list when the order is identical.
        void sortEntries(boolean available, BooleanSupplier cancelled) {
            if (children.size() < 2) return;
            children.sort(BY_LENGTH);
            if (!available || cancelled.getAsBoolean()) return;
            for (int i = 1; i < children.size(); i++) {
                if (BY_ALLOCATION.compare(children.get(i-1), children.get(i)) > 0) {
                    byAllocation = new ArrayList<>(children);
                    byAllocation.sort(BY_ALLOCATION);
                    break;
                }
            }
        }

        private static final Comparator<Node> BY_LENGTH = Comparator.comparingLong((Node n) -> n.bytes)
                .reversed().thenComparing(n -> n.name, String.CASE_INSENSITIVE_ORDER);
        private static final Comparator<Node> BY_ALLOCATION = Comparator.comparingLong((Node n) -> n.allocated)
                .reversed().thenComparing(n -> n.name, String.CASE_INSENSITIVE_ORDER);

        boolean folder() { return children != null; }

        Path path() {
            Path result = Path.of(name);
            for (Node n = parent; n != null; n = n.parent) result = Path.of(n.name).resolve(result);
            return result;
        }

        String label() {
            if (parent != null) return name;
            Path leaf = Path.of(name).getFileName();
            return leaf == null ? name : leaf.toString();
        }

        double fraction(boolean disk) {
            return parent == null || parent.size(disk) == 0 ? 0 : (double) size(disk) / parent.size(disk);
        }
    }

    private FileAllocation reader;
    private final BooleanSupplier cancelled;
    boolean available = true;
    volatile Path scanning;
    private Node current;
    private Object entryKey;
    Node root;
    volatile long files, folders, errors;

    DiskUsageScanner(BooleanSupplier cancelled) {
        super(cancelled);
        this.cancelled = cancelled;
    }

    @Override protected void entryAttributes(BasicFileAttributes attributes) {
        entryKey = attributes.isDirectory() || attributes.isRegularFile() ? attributes.fileKey() : null;
    }

    @Override protected void directoryStarted(Path path) {
        scanning = path;
        current = new Node(path, current, true);
        current.key = entryKey;
        if (current.parent == null) root = current;
        else folders++;
    }

    @Override protected void regularFileVisited(Path path, long bytes) {
        addFile(path, bytes, allocatedBytes(path));
    }

    private long allocatedBytes(Path path) {
        if (!available) return 0;
        try {
            if (reader == null) reader = new FileAllocation();
            long allocation = reader.bytes(path);
            if (allocation >= 0) return allocation;
        } catch (LinkageError | UnsupportedOperationException | SecurityException unsupported) {
            // The native API may not be present on older systems.
        }
        // Never mix logical lengths with allocated bytes in the same total.
        available = false;
        return 0;
    }

    @Override protected void fileVisited(Path path, long bytes) {
        addFile(path, bytes, 0);
    }

    private void addFile(Path path, long bytes, long allocated) {
        if (current == null) return;
        Node file = new Node(path, current, false);
        file.key = entryKey;
        file.bytes = bytes;
        file.allocated = allocated;
        file.files = 1;
        current.bytes += bytes;
        current.allocated += allocated;
        current.files++;
        files++;
    }

    @Override protected void directoryFinished(Path path) {
        current.sortEntries(available, cancelled);
        Node parent = current.parent;
        if (parent == null) reader = null;
        scanning = path.getParent();
        if (parent != null) {
            parent.bytes += current.bytes;
            parent.allocated += current.allocated;
            parent.files += current.files;
            parent.folders += current.folders + 1;
        }
        current = parent;
    }

    @Override protected void readFailed(Path path, IOException error) {
        errors++;
    }
}
