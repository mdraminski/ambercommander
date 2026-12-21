/*
 * This file is part of muCommander, http://www.mucommander.com
 *
 * muCommander is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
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
