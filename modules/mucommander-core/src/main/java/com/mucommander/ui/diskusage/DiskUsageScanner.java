/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.diskusage;

import com.mucommander.core.LocalFileTreeScanner;
import java.io.IOException;
import java.nio.file.Path;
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
        long bytes, files, folders;

        Node(Path path, Node parent, boolean directory) {
            name = parent == null ? path.toString() : path.getFileName().toString();
            this.parent = parent;
            children = directory ? new ArrayList<>() : null;
            if (parent != null) parent.children.add(this);
        }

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

        double fraction() {
            return parent == null || parent.bytes == 0 ? 0 : (double) bytes / parent.bytes;
        }
    }

    private Node current;
    Node root;
    volatile long files, folders, errors;

    DiskUsageScanner(BooleanSupplier cancelled) {
        super(cancelled);
    }

    @Override protected void directoryStarted(Path path) {
        current = new Node(path, current, true);
        if (current.parent == null) root = current;
        else folders++;
    }

    @Override protected void fileVisited(Path path, long bytes) {
        if (current == null) return;
        Node file = new Node(path, current, false);
        file.bytes = bytes;
        file.files = 1;
        current.bytes += bytes;
        current.files++;
        files++;
    }

    @Override protected void directoryFinished(Path path) {
        current.children.sort(Comparator.comparingLong((Node n) -> n.bytes).reversed()
                .thenComparing(n -> n.name, String.CASE_INSENSITIVE_ORDER));
        Node parent = current.parent;
        if (parent != null) {
            parent.bytes += current.bytes;
            parent.files += current.files;
            parent.folders += current.folders + 1;
        }
        current = parent;
    }

    @Override protected void readFailed(Path path, IOException error) {
        errors++;
    }
}
