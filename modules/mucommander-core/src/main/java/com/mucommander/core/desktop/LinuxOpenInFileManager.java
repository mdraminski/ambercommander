/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.core.desktop;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;
import java.util.concurrent.CompletionStage;

import com.mucommander.commons.file.AbstractFile;
import com.mucommander.desktop.LocalFileOperation;
import com.mucommander.process.ProcessRunner;
import com.mucommander.translator.Translator;

class LinuxOpenInFileManager extends LocalFileOperation {
    private static final String DBUS_SEND = "dbus-send";
    private static final String FILE_MANAGER = "org.freedesktop.FileManager1";

    private final boolean available = Optional.ofNullable(System.getenv("PATH"))
            .stream()
            .flatMap(path -> Arrays.stream(path.split(File.pathSeparator, -1)))
            .map(directory -> Path.of(directory, DBUS_SEND))
            .anyMatch(path -> Files.isRegularFile(path) && Files.isExecutable(path));

    @Override
    public boolean isAvailable() {
        return available;
    }

    @Override
    public String getName() {
        return Translator.get("file_manager");
    }

    @Override
    public CompletionStage<Optional<String>> execute(AbstractFile file) throws IOException {
        Path path = Path.of(file.getAbsolutePath()).toAbsolutePath();
        boolean root = path.getParent() == null;
        // dbus-send uses commas to separate array elements.
        String uri = path.toUri().toASCIIString().replace(",", "%2C");
        if (!root && uri.endsWith("/")) {
            uri = uri.substring(0, uri.length() - 1);
        }

        return ProcessRunner.executeAsync(new String[] {
                DBUS_SEND, "--session", "--print-reply", "--dest=" + FILE_MANAGER,
                "/org/freedesktop/FileManager1",
                FILE_MANAGER + (root ? ".ShowFolders" : ".ShowItems"),
                "array:string:" + uri, "string:"
        }, null);
    }
}
