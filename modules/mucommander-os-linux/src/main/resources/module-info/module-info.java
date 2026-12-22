/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */

import com.mucommander.module.OperatingSystemService;

/**
 * Linux operating system integration module.
 * <p>
 * Provides the GNOME, KDE and Xfce desktop adapters and their trash providers.
 */
module org.mucommander.os.linux {
    requires java.desktop;
    requires com.sun.jna;
    requires org.slf4j;
    requires org.mucommander.command;
    requires org.mucommander.commons.file;
    requires org.mucommander.commons.runtime;
    requires org.mucommander.core;
    requires org.mucommander.os.api;
    requires org.mucommander.process;
    requires org.mucommander.translator;

    exports com.mucommander.desktop.linux;
    exports com.mucommander.desktop.linux.gnome;
    exports com.mucommander.desktop.linux.kde;
    exports com.mucommander.desktop.linux.xfce;

    provides OperatingSystemService
        with com.mucommander.desktop.linux.LinuxOperatingSystemServiceProvider;
}
