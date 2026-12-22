/**
 * Modified for AmberCommander in 2026.
 *
 * This file is part of muCommander, http://www.mucommander.com
 *
 * muCommander is free software; you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * muCommander is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.mucommander.commons.file.archive.rar;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collection;

import com.github.junrar.Archive;
import com.github.junrar.exception.RarException;
import com.github.junrar.rarfile.FileHeader;
import com.mucommander.commons.file.AbstractFile;
import com.mucommander.commons.file.UnsupportedFileOperationException;
import com.mucommander.commons.file.archive.ArchiveEntryInputStream;

/**
 * RAR 4 and lower
 * @author Arik Hadas
 */
public class RarFile {
	
    /** Interface to junrar library */
    private final Archive archive;

    public RarFile(AbstractFile file, String password) throws IOException, UnsupportedFileOperationException, RarException {
        try (InputStream fileIn = file.getInputStream()) {
            archive = new Archive(fileIn, password);
        }

        if (password == null && archive.isPasswordProtected()) {
            archive.close();
            throw new IOException("RAR archive is password-protected and no password was specified");
        }
    }

    public String getPassword() {
        return archive.getPassword();
    }

    public Collection<FileHeader> getEntries() {
    	return archive.getFileHeaders();
    }
    
    public InputStream getEntryInputStream(String path) throws IOException, RarException {
        final FileHeader header = archive.getFileHeaders().stream()
                .filter(h -> h.getFileName().equals(path))
                .findFirst()
                .orElse(null);

        if (header == null)
            throw new IOException("Archive entry not found: " + path);
        // Extraction of entries split across multiple RAR parts is unavailable here.
        if (header.isSplitAfter())
    		throw new RarException(new Throwable("Splitting is not implemented yet"));
    	
        return new ArchiveEntryInputStream(output -> {
            synchronized (archive) {
                try {
                    archive.extractFile(header, output);
                } catch (RarException e) {
                    throw new IOException(e);
                }
            }
        });
    }
}
