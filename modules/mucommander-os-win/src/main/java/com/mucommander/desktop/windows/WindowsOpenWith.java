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

import java.awt.Frame;
import java.io.File;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

import javax.swing.Icon;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileSystemView;

import com.mucommander.desktop.DesktopAdapter.OpenWithApplication;
import com.mucommander.desktop.OpenWithIconCache;
import com.mucommander.translator.Translator;
import com.mucommander.ui.dialog.InformationDialog;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import com.sun.jna.WString;
import com.sun.jna.platform.win32.COM.Unknown;
import com.sun.jna.platform.win32.Guid.GUID;
import com.sun.jna.platform.win32.Ole32;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.StdCallLibrary;

/** Native Shell handlers, including applications without a directly executable command line. */
final class WindowsOpenWith {
    private WindowsOpenWith() {}

    interface Shell extends StdCallLibrary {
        Shell API = Native.load("shell32", Shell.class);
        int SHAssocEnumHandlers(WString extension, int filter, PointerByReference result);
        int SHCreateItemFromParsingName(WString path, Pointer context, GUID iid, PointerByReference item);
        int SHOpenWithDialog(Pointer owner, OpenAsInfo info);
    }

    interface Associations extends StdCallLibrary {
        Associations API = Native.load("shlwapi", Associations.class);
        int AssocQueryStringW(int flags, int kind, WString extension, WString verb,
                              char[] result, IntByReference size);
    }

    @Structure.FieldOrder({"file", "className", "flags"})
    public static class OpenAsInfo extends Structure {
        public WString file;
        public WString className;
        public int flags = 0x04 | 0x20; // OAIF_EXEC | OAIF_HIDE_REGISTRATION
    }

    /** All COM interfaces are consumed and released in the apartment that obtained them. */
    private static final class ComObject extends Unknown implements AutoCloseable {
        ComObject(Pointer pointer) { super(pointer); }

        @Override public void close() { Release(); }

        ComObject next() {
            var out = new PointerByReference();
            int hr = _invokeNativeInt(3, new Object[]{getPointer(), 1, out, new IntByReference()});
            return hr == 0 && out.getValue() != null ? new ComObject(out.getValue()) : null;
        }

        String string(int method) {
            var out = new PointerByReference();
            int hr = _invokeNativeInt(method, new Object[]{getPointer(), out});
            Pointer value = out.getValue();
            if (value == null)
                return null;
            try {
                return hr < 0 ? null : value.getWideString(0);
            } finally {
                Ole32.INSTANCE.CoTaskMemFree(value);
            }
        }

        boolean invoke(File file) {
            var item = new PointerByReference();
            GUID shellItem = new GUID("{43826D1E-E718-42EE-BC55-A1E261C37BFE}");
            if (Shell.API.SHCreateItemFromParsingName(new WString(file.getAbsolutePath()), null, shellItem, item) < 0)
                return false;
            try (var source = new ComObject(item.getValue())) {
                // IShellItem::BindToHandler(BHID_DataObject, IID_IDataObject)
                var out = new PointerByReference();
                int hr = source._invokeNativeInt(3, new Object[]{source.getPointer(), null,
                        new GUID("{B8C0BD9F-ED24-455C-83E6-D5390C4FE8C4}"),
                        new GUID("{0000010E-0000-0000-C000-000000000046}"), out});
                if (hr < 0)
                    return false;
                try (var data = new ComObject(out.getValue())) {
                    // IAssocHandler::Invoke
                    return _invokeNativeInt(8, new Object[]{getPointer(), data.getPointer()}) >= 0;
                }
            }
        }
    }

    private static <T> T inApartment(Supplier<T> operation) {
        int hr = Ole32.INSTANCE.CoInitializeEx(null, Ole32.COINIT_APARTMENTTHREADED).intValue();
        if (hr < 0)
            throw new IllegalStateException("CoInitializeEx failed: " + Integer.toHexString(hr));
        try {
            return operation.get();
        } finally {
            Ole32.INSTANCE.CoUninitialize();
        }
    }

    static String extension(File file) {
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        return dot < 0 || dot == name.length() - 1 ? "" : name.substring(dot);
    }

    private static String association(String extension, int kind) {
        char[] chars = new char[32768];
        int hr = Associations.API.AssocQueryStringW(0, kind, new WString(extension), null,
                chars, new IntByReference(chars.length));
        return hr == 0 ? Native.toString(chars) : "";
    }

    private static ComObject handlers(String extension) {
        var out = new PointerByReference();
        int hr = Shell.API.SHAssocEnumHandlers(new WString(extension), 0, out);
        return hr >= 0 && out.getValue() != null ? new ComObject(out.getValue()) : null;
    }

    static List<OpenWithApplication> applications(File file) {
        String ext = extension(file);
        if (ext.isEmpty())
            return List.of();
        return inApartment(() -> {
            Map<String, String> names = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            try (var entries = handlers(ext)) {
                if (entries != null) {
                    for (ComObject next; (next = entries.next()) != null;) {
                        try (var handler = next) {
                            String id = handler.string(3); // IAssocHandler::GetName
                            String label = handler.string(4); // GetUIName
                            if (id != null && !id.isBlank() && label != null && !label.isBlank())
                                names.putIfAbsent(id, label);
                        }
                    }
                }
            }
            return ordered(file, names, association(ext, 2), association(ext, 4));
        });
    }

    static List<OpenWithApplication> ordered(File file, Map<String, String> names, String executable, String friendly) {
        String primary = names.keySet().stream().filter(executable::equalsIgnoreCase).findFirst()
                .orElseGet(() -> names.entrySet().stream().filter(e -> friendly.equalsIgnoreCase(e.getValue()))
                        .map(Map.Entry::getKey).findFirst().orElse(null));
        var apps = new ArrayList<OpenWithApplication>();
        names.forEach((id, name) -> {
            Icon icon = OpenWithIconCache.SHARED.get(id, () -> {
                File executableFile = new File(id);
                return executableFile.isFile() ? FileSystemView.getFileSystemView().getSystemIcon(executableFile) : null;
            });
            apps.add(new OpenWithApplication(name, icon, id.equals(primary),
                    owner -> run(owner, file, () -> invoke(file, id))));
        });
        apps.sort(Comparator.comparing((OpenWithApplication app) -> !app.isDefault)
                .thenComparing(app -> app.name, Collator.getInstance()));
        return apps;
    }

    private static boolean invoke(File file, String id) {
        // Reacquire the selected handler instead of passing COM pointers between threads.
        try (var entries = handlers(extension(file))) {
            if (entries != null) {
                for (ComObject next; (next = entries.next()) != null;) {
                    try (var handler = next) {
                        if (id.equalsIgnoreCase(handler.string(3)))
                            return handler.invoke(file);
                    }
                }
            }
        }
        return false;
    }

    static void choose(Frame owner, File file) {
        Pointer hwnd = Native.getComponentPointer(owner);
        run(owner, file, () -> {
            OpenAsInfo info = new OpenAsInfo();
            info.file = new WString(file.getAbsolutePath());
            int hr = Shell.API.SHOpenWithDialog(hwnd, info);
            return hr >= 0 || hr == 0x800704C7; // ERROR_CANCELLED
        });
    }

    private static void run(Frame owner, File file, Supplier<Boolean> action) {
        CompletableFuture.supplyAsync(() -> inApartment(action)).whenComplete((ok, error) -> {
            if (error != null || !ok)
                SwingUtilities.invokeLater(() -> InformationDialog.showErrorDialog(owner,
                        Translator.get("file_menu.open_with_error", file.getName())));
        });
    }
}
