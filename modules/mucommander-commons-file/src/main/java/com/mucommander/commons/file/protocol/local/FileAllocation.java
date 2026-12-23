/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.commons.file.protocol.local;

import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Platform;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

/** Single-walk, thread-confined allocation reader. Only regular files are passed here. */
public final class FileAllocation {
    private final Set<String> links = new HashSet<>();
    private final Memory data = new Memory(256);
    private final Function stat;
    private final Function info, identity, close;

    public FileAllocation() {
        if (Platform.isWindows()) {
            NativeLibrary kernel = NativeLibrary.getInstance("kernel32");
            stat = kernel.getFunction("CreateFileW", Function.ALT_CONVENTION);
            info = kernel.getFunction("GetFileInformationByHandleEx", Function.ALT_CONVENTION);
            identity = kernel.getFunction("GetFileInformationByHandle", Function.ALT_CONVENTION);
            close = kernel.getFunction("CloseHandle", Function.ALT_CONVENTION);
        } else {
            info = identity = close = null;
            if (Platform.isMac() && Platform.is64Bit()) {
                stat = NativeLibrary.getInstance("c").getFunction(Platform.isIntel() ? "lstat$INODE64" : "lstat");
            } else if (Platform.isLinux()) {
                stat = NativeLibrary.getInstance("c").getFunction("statx");
            } else {
                throw new UnsupportedOperationException("No allocation reader");
            }
        }
    }

    /** Returns -1 if unavailable. Charge a hard-linked file to the first path visited. */
    public long bytes(Path path) {
        if (Platform.isWindows()) return windows(path);
        if (Platform.isMac()) {
            // Darwin 64-bit struct stat: dev, mode, nlink, inode, ... st_blocks in 512-byte units.
            if (stat.invokeInt(new Object[]{path.toString(), data}) != 0
                    || (data.getShort(4) & 0170000) != 0100000) return -1;
            return unique(data.getShort(6) & 0xffff, data.getInt(0), data.getLong(8), data.getLong(104)*512);
        }
        // Linux statx has the same layout on all architectures. AT_FDCWD, AT_SYMLINK_NOFOLLOW, STATX_BASIC_STATS.
        if (stat.invokeInt(new Object[]{-100, path.toString(), 0x100, 0x7ff, data}) != 0
                || (data.getInt(0) & 0x505) != 0x505 || (data.getShort(28) & 0170000) != 0100000) return -1;
        long device = ((long)data.getInt(136) << 32) | Integer.toUnsignedLong(data.getInt(140));
        return unique(data.getInt(16), device, data.getLong(32), data.getLong(48)*512);
    }

    private long unique(int count, long device, long inode, long bytes) {
        if (count > 1 && !links.add(device + ":" + inode)) return 0;
        return bytes;
    }

    private long windows(Path path) {
        // Read attributes only, share read/write/delete, OPEN_EXISTING, OPEN_REPARSE_POINT.
        Pointer handle = stat.invokePointer(new Object[]{new WString(path.toString()), 0x80, 7, null, 3, 0x200000, null});
        if (handle == null || Pointer.nativeValue(handle) == (Platform.is64Bit() ? -1L : 0xffffffffL)) return -1;
        try {
            // FileStandardInfo: AllocationSize, EndOfFile, NumberOfLinks.
            if (info.invokeInt(new Object[]{handle, 1, data, 24}) == 0) return -1;
            long bytes = data.getLong(0);
            int count = data.getInt(16);
            if (count <= 1) return bytes;
            if (identity.invokeInt(new Object[]{handle, data}) == 0) return -1;
            long index = ((long)data.getInt(44) << 32) | Integer.toUnsignedLong(data.getInt(48));
            return unique(count, data.getInt(28), index, bytes);
        } finally {
            close.invokeInt(new Object[]{handle});
        }
    }
}
