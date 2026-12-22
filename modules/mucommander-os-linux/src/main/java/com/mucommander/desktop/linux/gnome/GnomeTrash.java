/*
 * Modified for AmberCommander in 2026.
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

package com.mucommander.desktop.linux.gnome;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mucommander.commons.file.AbstractFile;
import com.mucommander.commons.file.FileFactory;
import com.mucommander.commons.file.protocol.local.LocalFile;
import com.mucommander.commons.file.util.FileSet;
import com.mucommander.desktop.QueuedTrash;
import com.mucommander.job.impl.DeleteJob;
import com.mucommander.process.ProcessRunner;
import com.mucommander.translator.Translator;
import com.mucommander.ui.dialog.file.ProgressDialog;
import com.mucommander.ui.main.MainFrame;
import com.mucommander.ui.main.WindowManager;

/**
 * This class handles with GNOME Trash (deleting to trash, empty the trash, go to trash etc.)
 * 
 * <p>
 * <b>Implementation notes:</b><br>
 * <br>
 * This Trash class has the same possibilities as <code>KDETrash</code>, but is adapted to a GNOME environment, where the
 * trash is simple directory ~/.Trash. So working with trash means working with this directory.
 * </p>
 *
 * @see GnomeTrashProvider
 * @author David Kovar (kowy), Maxence Bernard
 */
public class GnomeTrash extends QueuedTrash {
	private static final Logger LOGGER = LoggerFactory.getLogger(GnomeTrash.class);
	
    /** Open trash folder in Nautilus */ 
    private final static String REVEAL_TRASH_COMMAND = "nautilus trash:///";
    
    /**
     * User trash folder, as defined by the freedesktop specification (see http://freedesktop.org/wiki/Specifications/trash-spec)
     * <code>null</code> if there is no usable trash folder.
     */
    private final static AbstractFile TRASH_FOLDER;

    /** "info" subfolder of the user trash folder */
    private final static AbstractFile TRASH_INFO_SUBFOLDER;

    /** "files" subfolder of the user trash folder */
    private final static AbstractFile TRASH_FILES_SUBFOLDER;

    /** Formats dates in trash info files */
    private final static SimpleDateFormat INFO_DATE_FORMAT = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss");

    /**
     * Resolves the user Trash folder and its "info" and "files" subfolders once and for all.
     * The trash folder is created if it doesn't already exist.
     */
    static {
        TRASH_FOLDER = getTrashFolder();
        if(TRASH_FOLDER!=null) {
            TRASH_INFO_SUBFOLDER = TRASH_FOLDER.getChildSilently("info");
            TRASH_FILES_SUBFOLDER = TRASH_FOLDER.getChildSilently("files");
        }
        else {
            TRASH_INFO_SUBFOLDER = null;
            TRASH_FILES_SUBFOLDER = null;
        }
    }


    private static AbstractFile getTrashFolder() {
        try {
            Path trash = initializeTrashFolder(System.getProperty("user.home"), System.getenv("XDG_DATA_HOME"));
            return trash == null ? null : FileFactory.getFile(trash.toString(), true);
        } catch (IOException | InvalidPathException e) {
            LOGGER.debug("Could not initialize the GNOME Trash", e);
            return null;
        }
    }

    static Path initializeTrashFolder(String userHome, String xdgDataHome) throws IOException {
        Path dataHome = xdgDataHome == null ? null : Path.of(xdgDataHome);
        Path trash;
        if (dataHome != null && dataHome.isAbsolute()) {
            trash = dataHome.resolve("Trash");
        } else {
            if (userHome == null || userHome.isEmpty()) {
                return null;
            }
            Path home = Path.of(userHome);
            trash = home.resolve(".local/share/Trash");
            Path legacyTrash = home.resolve("Trash");
            if (!Files.exists(trash) && Files.isDirectory(legacyTrash.resolve("info"))
                    && Files.isDirectory(legacyTrash.resolve("files"))) {
                trash = legacyTrash;
            }
        }

        var privatePermissions = PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------"));
        Files.createDirectories(trash.resolve("info"), privatePermissions);
        Files.createDirectories(trash.resolve("files"), privatePermissions);
        return trash;
    }

    /**
     * <b>Implementation notes:</b> always returns <code>true</code>.
     * 
     * @return True if trash can be emptied, otherwise false
     */
    @Override
    public boolean canEmpty() {
        return TRASH_FOLDER!=null;
    }
            
    /**
     * Return trash files count
     * <p>
     * We assume the count of items in trash equals the count of files in 
     * <code>TRASH_PATH + "/info"</code> folder.
     * 
     * @return Count of files in trash
     */
    @Override
    public int getItemCount() {
        // Abort if there is no usable trash folder
        if(TRASH_FOLDER==null)
            return -1;

        try {
            return TRASH_INFO_SUBFOLDER.ls().length;
        } catch (java.io.IOException ex) {
            // can't access trash folder
            return -1;
        }
    }
    
    /**
     * Empty the trash
     * <p>
     * <b>Implementation notes:</b><br>
     * Simply free the <code>TRASH_PATH</code> directory
     * </p>
     * 
     * @return True if everything went well
     */
    @Override
    public boolean empty() {
        // Abort if there is no usable trash folder
        if(TRASH_FOLDER==null)
            return false;

        FileSet filesToDelete = new FileSet(TRASH_FOLDER);

        try {
            // delete real files
            filesToDelete.addAll(TRASH_FILES_SUBFOLDER.ls());
            // delete spec files
            filesToDelete.addAll(TRASH_INFO_SUBFOLDER.ls());
        } catch (java.io.IOException ex) {
        	LOGGER.debug("Failed to list files", ex);
            return false;
        }

        if (filesToDelete.size() > 0) {
            // Starts deleting files
            MainFrame mainFrame = WindowManager.getCurrentMainFrame();
            ProgressDialog progressDialog = new ProgressDialog(mainFrame, Translator.get("delete_dialog.deleting"));
            DeleteJob deleteJob = new DeleteJob(progressDialog, mainFrame, filesToDelete, false);
            progressDialog.start(deleteJob);
        }
            
        return true;
    }

    @Override
    public boolean canOpen() {
        return TRASH_FOLDER!=null;
    }

    /**
     * Opens the trash in Nautilus.
     */
    @Override
    public void open() {
        try {
            ProcessRunner.execute(REVEAL_TRASH_COMMAND).waitFor();
        }
        catch(Exception e) {    // IOException, InterruptedException
        	LOGGER.debug("Caught an exception running command \"" + REVEAL_TRASH_COMMAND + "\"", e);
        }
    }

    @Override
    public boolean isTrashFile(AbstractFile file) {
        return TRASH_FOLDER!=null
            && (file.getTopAncestor() instanceof LocalFile)
            && TRASH_FOLDER.isParentOf(file);
    }

    /**
     * Implementation notes: returns <code>true</code> only for local files that are not archive entries and that
     * reside on the same volume as the trash folder.
     */
    @Override
    public boolean canMoveToTrash(AbstractFile file) {
        return TRASH_FILES_SUBFOLDER != null && file.getTopAncestor() instanceof LocalFile
                && file.getUnderlyingFileObject() instanceof File
                && isOnTrashFileStore(((File) file.getUnderlyingFileObject()).toPath(),
                        Path.of(TRASH_FILES_SUBFOLDER.getAbsolutePath()));
    }

    static boolean isOnTrashFileStore(Path source, Path trashFiles) {
        try {
            // Moving a symbolic link moves the link itself, even when its target is on another volume.
            Path entry = Files.isSymbolicLink(source) ? source.getParent() : source;
            return Files.getFileStore(entry).equals(Files.getFileStore(trashFiles));
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * Implementation of {@link com.mucommander.desktop.QueuedTrash} moveToTrash method.
     * <p>
     * Try to copy a collection of files to the GNOME's Trash.
     * </p>
     * @param queuedFiles Collection of files to the trash
     * @return <code>true</code> if movement has been successful or <code>false</code> otherwise
     */
    @Override
    protected boolean moveToTrash(List<AbstractFile> queuedFiles) {
        Path files = Path.of(TRASH_FILES_SUBFOLDER.getAbsolutePath());
        Path info = Path.of(TRASH_INFO_SUBFOLDER.getAbsolutePath());
        boolean allMoved = true;

        for (AbstractFile fileToDelete : queuedFiles) {
            String trashFileName = getUniqueFilename(fileToDelete, files, info);
            Path infoFile = info.resolve(trashFileName + ".trashinfo");
            try {
                Files.writeString(infoFile, getFileInfoContent(fileToDelete), StandardOpenOption.CREATE_NEW);
            } catch (IOException ex) {
                allMoved = false;
                LOGGER.debug("Failed to create trash info file: " + trashFileName, ex);
                continue;
            }
            try {
                Path source = Path.of(fileToDelete.getAbsolutePath(false));
                Files.move(source, files.resolve(trashFileName));
            } catch (IOException ex) {
                try {
                    Files.deleteIfExists(infoFile);
                } catch (IOException ex1) {
                    ex.addSuppressed(ex1);
                }
                
                allMoved = false;
                LOGGER.debug("Failed to move file to trash: " + trashFileName, ex);
            }
        }

        return allMoved;
    }
    
    /**
     * Make a content of .trashinfo file
     * @param file File for which the content is built
     * @return Final content
     */
    private String getFileInfoContent(AbstractFile file) throws IOException {
        String encodedPath;
        try {
            encodedPath = new URI(null, null, file.getAbsolutePath(false), null).toASCIIString();
        } catch (URISyntaxException e) {
            throw new IOException("Could not encode the original path for the Trash", e);
        }
        synchronized(INFO_DATE_FORMAT) {        // SimpleDateFormat is not thread safe
            return "[Trash Info]\n" +
                    "Path=" + encodedPath + "\n" +
                    "DeletionDate=" + INFO_DATE_FORMAT.format(new Date()) + "\n";
        }
    }
    
    /**
     * It is possible to add several files with same name to the Trash. These files are distinguished
     * by _N appended to the name, where _N is rising int number. <br/>
     * This method tries to find first empty <code>filename_N.ext</code>.
     *
     * @param file File to be deleted
     * @return Suitable filename in trash (without .trashinfo extension)
     */
    private String getUniqueFilename(AbstractFile file, Path files, Path info) {
        // try if no previous file in trash exists
        if (isUnusedTrashName(file.getName(), files, info))
            return file.getName();

        String rawName = file.getNameWithoutExtension();
        String extension = file.getExtension();

        // find first empty filename in format filename_N.ext
        String filename;
        int count = 1;
        while(true) {
            filename = rawName + "_" + count++;
            if(extension!=null)
                filename += "." + extension;

            if (isUnusedTrashName(filename, files, info))
                return filename;
        }
    }

    private boolean isUnusedTrashName(String name, Path files, Path info) {
        return !Files.exists(files.resolve(name), LinkOption.NOFOLLOW_LINKS)
                && !Files.exists(info.resolve(name + ".trashinfo"), LinkOption.NOFOLLOW_LINKS);
    }
}
