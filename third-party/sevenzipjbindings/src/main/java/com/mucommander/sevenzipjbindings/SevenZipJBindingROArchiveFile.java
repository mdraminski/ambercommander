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

package com.mucommander.sevenzipjbindings;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mucommander.commons.file.AbstractFile;
import com.mucommander.commons.file.archive.AbstractROArchiveFile;
import com.mucommander.commons.file.archive.ArchiveEntry;
import com.mucommander.commons.file.archive.ArchiveEntryInputStream;
import com.mucommander.commons.file.archive.ArchiveEntryIterator;
import com.mucommander.commons.file.archive.WrapperArchiveEntryIterator;
import com.mucommander.commons.util.StringUtils;
import com.mucommander.sevenzipjbindings.multivolume.InArchiveWrapper;
import com.mucommander.sevenzipjbindings.multivolume.SevenZipMultiVolumeCallbackHandler;
import com.mucommander.sevenzipjbindings.multivolume.SevenZipRarMultiVolumeCallbackHandler;

import net.sf.sevenzipjbinding.ArchiveFormat;
import net.sf.sevenzipjbinding.ExtractOperationResult;
import net.sf.sevenzipjbinding.IInArchive;
import net.sf.sevenzipjbinding.ISequentialOutStream;
import net.sf.sevenzipjbinding.PropID;
import net.sf.sevenzipjbinding.SevenZip;
import net.sf.sevenzipjbinding.SevenZipException;
import net.sf.sevenzipjbinding.impl.VolumedArchiveInStream;

/**
 * @author Oleg Trifonov, Arik Hadas
 */
public class SevenZipJBindingROArchiveFile extends AbstractROArchiveFile {
    private static final Logger LOGGER = LoggerFactory.getLogger(SevenZipJBindingROArchiveFile.class);

    private static final Pattern MULTI_PART_RAR_PATTERN = Pattern.compile("[.]part\\d+[.]rar");

    private static final String MULTI_PART_7Z_EXT = ".7z.001";

    private final ArchiveFormat sevenZipJBindingFormat;

    private final byte[] formatSignature;

    /**
     * Creates an AbstractROArchiveFile on top of the given file.
     *
     * @param file the file on top of which to create the archive
     *
     * @see <a href="http://sevenzipjbind.sourceforge.net/javadoc/net/sf/sevenzipjbinding/ArchiveFormat.html">
     *      ArchiveFormat</a>
     */
    public SevenZipJBindingROArchiveFile(AbstractFile file, ArchiveFormat sevenZipJBindingFormat, byte[] formatSignature) {
        super(file);
        this.sevenZipJBindingFormat = sevenZipJBindingFormat;
        this.formatSignature = formatSignature;
    }

    /**
     * Open the file and check its signature compared to the one provided in {@link #SevenZipJBindingROArchiveFile(AbstractFile, ArchiveFormat, byte[])}
     * @return this {@code SevenZipJBindingROArchiveFile} instance when file signature matches the specified signature
     * @throws IOException in case the file cannot be opened or its signature differs from the specified signature
     */
    public SevenZipJBindingROArchiveFile check() throws IOException {
        try (IInArchive ignored = openInArchive()) {
            return this;
        }
    }

    private IInArchive openInArchive() throws IOException {
        Closeable owner = null;
        try {
            IInArchive archive;
            if (MULTI_PART_RAR_PATTERN.matcher(file.getName()).find()) {
                var handler = new SevenZipRarMultiVolumeCallbackHandler(formatSignature, password);
                owner = handler;
                archive = SevenZip.openInArchive(sevenZipJBindingFormat, handler.getStream(file.getAbsolutePath()), handler);
            } else if (file.getName().toLowerCase(Locale.ROOT).endsWith(MULTI_PART_7Z_EXT)) {
                var handler = new SevenZipMultiVolumeCallbackHandler(formatSignature, file, password);
                owner = handler;
                archive = SevenZip.openInArchive(sevenZipJBindingFormat, new VolumedArchiveInStream(handler), password);
            } else {
                var input = new SignatureCheckedRandomAccessFile(file, formatSignature);
                owner = input;
                archive = SevenZip.openInArchive(sevenZipJBindingFormat, input, password);
            }
            return new InArchiveWrapper(archive, owner);
        } catch (IOException | RuntimeException | LinkageError e) {
            if (owner != null) {
                try {
                    owner.close();
                } catch (IOException closeFailure) {
                    e.addSuppressed(closeFailure);
                }
            }
            throw e;
        }
    }

    @Override
    public ArchiveEntryIterator getEntryIterator() throws IOException {
        try (IInArchive archive = openInArchive()) {
            if (password == null && Boolean.TRUE.equals(archive.getArchiveProperty(PropID.ENCRYPTED)))
                throw new IOException("Password required for " + file.getName());

            int count = archive.getNumberOfItems();
            List<ArchiveEntry> entries = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                if (password == null && Boolean.TRUE.equals(archive.getProperty(i, PropID.ENCRYPTED)))
                    throw new IOException("Password required for " + file.getName());
                entries.add(createArchiveEntry(i, archive));
            }
            return new WrapperArchiveEntryIterator(entries.iterator());
        } catch (SevenZipException e) {
            LOGGER.debug("Failed to list archive", e);
            throw new IOException(e);
        }
    }

    @Override
    public InputStream getEntryInputStream(ArchiveEntry entry, ArchiveEntryIterator entryIterator) throws IOException {
        return new ArchiveEntryInputStream(output -> {
            try (IInArchive archive = openInArchive()) {
                ISequentialOutStream writer = data -> {
                    try {
                        output.write(data);
                    } catch (IOException e) {
                        throw new SevenZipException(e);
                    }
                    return data.length;
                };
                var result = archive.extractSlow((Integer) entry.getEntryObject(), writer, password);
                if (result != ExtractOperationResult.OK)
                    throw new IOException("Could not extract " + entry.getPath() + ": " + result);
            }
        });
    }

    /**
     * Creates and return an {@link ArchiveEntry()} whose attributes are fetched from the given {@link com.mucommander.commons.file.impl.sevenzip.provider.SevenZip.Archive.SevenZipEntry}
     *
     * @param i the index of entry
     * @param sevenZipFile the archive file
     * @return an ArchiveEntry whose attributes are fetched from the given SevenZipEntry
     */
    private ArchiveEntry createArchiveEntry(int i, IInArchive sevenZipFile) throws IOException {
        String path = sevenZipFile.getStringProperty(i, PropID.PATH);
        boolean isDirectory = (Boolean)sevenZipFile.getProperty(i, PropID.IS_FOLDER);
        Date time = (Date) sevenZipFile.getProperty(i, PropID.LAST_MODIFICATION_TIME);
        Long size = (Long) sevenZipFile.getProperty(i, PropID.SIZE);
        if (StringUtils.isNullOrEmpty(path)) {
            path = file.getNameWithoutExtension();
        }
        path = path.replace(File.separatorChar, ArchiveEntry.SEPARATOR_CHAR);
        ArchiveEntry result = new ArchiveEntry(path, isDirectory,
                time == null ? -1 : time.getTime(),
                size == null ? -1 : size, true);
        result.setEntryObject(i);
        return result;
    }

}
