/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */

package com.mucommander.desktop.linux;

import java.awt.Frame;
import java.io.File;
import java.util.List;

import com.mucommander.commons.file.AbstractFile;
import com.mucommander.commons.file.protocol.local.LocalFile;
import com.mucommander.commons.runtime.OsFamily;
import com.mucommander.desktop.DefaultDesktopAdapter;

/** Shared by the desktop-specific adapters and by other Linux desktops. */
public class LinuxDesktopAdapter extends DefaultDesktopAdapter {
    @Override
    public boolean isAvailable() {
        return OsFamily.LINUX.isCurrent();
    }

    @Override
    public boolean supportsOpenWith(AbstractFile file) {
        return file.hasAncestor(LocalFile.class) && !file.isDirectory();
    }

    @Override
    public List<OpenWithApplication> getOpenWithApplications(AbstractFile file) {
        return LinuxOpenWith.applications((File) file.getTopAncestor().getUnderlyingFileObject());
    }

    @Override
    public void chooseApplication(Frame parent, AbstractFile file) {
        LinuxOpenWith.choose(parent, (File) file.getTopAncestor().getUnderlyingFileObject());
    }
}
