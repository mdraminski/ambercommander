/*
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

package com.mucommander.desktop.windows;

import java.io.File;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.platform.win32.COM.Unknown;
import com.sun.jna.platform.win32.Guid.GUID;
import com.sun.jna.platform.win32.Ole32;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.StdCallLibrary;

/** Invoke Explorer's ModernShare command once for the complete selection. */
final class WindowsShare {
    private WindowsShare() {}

    interface Shell extends StdCallLibrary {
        Shell API = Native.load("shell32", Shell.class);
        int SHParseDisplayName(WString name, Pointer context, PointerByReference pidl, int flags, Pointer attributes);
        int SHCreateShellItemArrayFromIDLists(int count, Pointer[] pidls, PointerByReference items);
    }

    private static final class ComObject extends Unknown implements AutoCloseable {
        ComObject(Pointer pointer) { super(pointer); }
        @Override public void close() { Release(); }

        int count() {
            var count = new IntByReference();
            check("IShellItemArray.GetCount", _invokeNativeInt(7, new Object[]{getPointer(), count}));
            return count.getValue();
        }

        void invoke(ComObject items) {
            check("IExplorerCommand.Invoke", _invokeNativeInt(8, new Object[]{getPointer(), items.getPointer(), null}));
        }
    }

    static CompletionStage<Boolean> show(List<File> files) {
        var selection = List.copyOf(files);
        return CompletableFuture.supplyAsync(() -> {
            check("CoInitializeEx", Ole32.INSTANCE.CoInitializeEx(null, Ole32.COINIT_APARTMENTTHREADED).intValue());
            try {
                share(selection);
                return true;
            } finally {
                Ole32.INSTANCE.CoUninitialize();
            }
        });
    }

    private static void share(List<File> files) {
        if (files.isEmpty())
            throw new IllegalArgumentException("Empty selection");
        Pointer[] pidls = new Pointer[files.size()];
        try {
            for (int i = 0; i < pidls.length; i++) {
                File file = files.get(i);
                if (!file.isFile())
                    throw new IllegalArgumentException("Expected a local file");
                var id = new PointerByReference();
                check("SHParseDisplayName", Shell.API.SHParseDisplayName(new WString(file.getAbsolutePath()), null, id, 0, null));
                pidls[i] = id.getValue();
            }
            var array = new PointerByReference();
            check("SHCreateShellItemArrayFromIDLists", Shell.API.SHCreateShellItemArrayFromIDLists(pidls.length, pidls, array));
            try (var items = new ComObject(array.getValue())) {
                if (items.count() != files.size())
                    throw new IllegalStateException("Incomplete selection");
                var command = new PointerByReference();
                check("ModernShare", Ole32.INSTANCE.CoCreateInstance(
                        new GUID("{E2BF9676-5F8F-435C-97EB-11607A5BEDF7}"), null, 1,
                        new GUID("{A08CE4D0-FA25-44AB-B57C-C7B1C323E0B9}"), command).intValue());
                try (var share = new ComObject(command.getValue())) {
                    share.invoke(items);
                }
            }
        } finally {
            for (Pointer pidl : pidls)
                if (pidl != null)
                    Ole32.INSTANCE.CoTaskMemFree(pidl);
        }
    }

    private static void check(String operation, int hr) {
        if (hr < 0)
            throw new IllegalStateException(operation + " failed: 0x" + Integer.toHexString(hr));
    }
}
