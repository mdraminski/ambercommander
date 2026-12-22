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

package com.mucommander.desktop.macos;

import java.awt.FileDialog;
import java.awt.Frame;
import java.awt.Image;
import java.awt.image.BaseMultiResolutionImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.imageio.ImageIO;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.SwingUtilities;

import com.mucommander.commons.file.AbstractFile;
import com.mucommander.desktop.DesktopAdapter.OpenWithApplication;
import com.mucommander.desktop.OpenWithIconCache;
import com.mucommander.process.ProcessRunner;
import com.mucommander.translator.Translator;
import com.mucommander.ui.dialog.InformationDialog;
import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;

/** Native file associations for local documents. Never changes the user's default application. */
final class MacOpenWith {

    private MacOpenWith() {}

    static final class Application {
        final File bundle;
        final String name;
        final String identifier;
        final boolean isDefault;

        Application(File bundle, String name, String identifier, boolean isDefault) {
            this.bundle = bundle;
            this.name = name;
            this.identifier = identifier;
            this.isDefault = isDefault;
        }
    }

    static List<OpenWithApplication> applications(AbstractFile file) {
        File document = (File) file.getTopAncestor().getUnderlyingFileObject();
        var result = new ArrayList<OpenWithApplication>();
        for (var app : ordered(Workspace.lookup(document))) {
            Icon icon = OpenWithIconCache.SHARED.get(app.bundle.getAbsolutePath(), () -> Workspace.icon(app.bundle));
            result.add(new OpenWithApplication(app.name, icon, app.isDefault,
                    parent -> open(parent, file, app.bundle)));
        }
        return result;
    }

    static List<Application> ordered(List<Application> apps) {
        // Launch Services can report several installations of the same bundle.
        Map<String, Application> unique = new LinkedHashMap<>();
        for (var app : apps) {
            String key = app.identifier == null ? app.bundle.getAbsolutePath() : app.identifier;
            unique.merge(key, app, (first, next) -> next.isDefault ? next : first);
        }
        var result = new ArrayList<>(unique.values());
        result.sort(Comparator.comparing((Application app) -> !app.isDefault)
                .thenComparing(app -> app.name, Collator.getInstance()));
        return result;
    }

    static void choose(Frame parent, AbstractFile file) {
        var dialog = new FileDialog(parent, Translator.get("file_menu.open_with"), FileDialog.LOAD);
        dialog.setDirectory("/Applications");
        dialog.setFilenameFilter((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".app"));
        // The macOS AWT peer otherwise navigates inside .app packages.
        String property = "apple.awt.use-file-dialog-packages";
        String previous = System.setProperty(property, "true");
        try {
            dialog.setVisible(true);
            File[] selection = dialog.getFiles();
            if (selection.length == 0)
                return;
            File app = selection[0];
            if (!app.isDirectory() || !app.getName().toLowerCase(Locale.ROOT).endsWith(".app")) {
                InformationDialog.showErrorDialog(parent, Translator.get("file_menu.open_with_invalid"));
                return;
            }
            open(parent, file, app);
        } finally {
            if (previous == null)
                System.clearProperty(property);
            else
                System.setProperty(property, previous);
            dialog.dispose();
        }
    }

    private static void open(Frame parent, AbstractFile file, File app) {
        File document = (File) file.getTopAncestor().getUnderlyingFileObject();
        try {
            ProcessRunner.executeAsync(new String[]{"/usr/bin/open", "-a", app.getAbsolutePath(),
                    document.getAbsolutePath()}, file).thenAccept(error -> error.ifPresent(message ->
                    SwingUtilities.invokeLater(() -> InformationDialog.showErrorDialog(parent, message))));
        } catch (IOException e) {
            InformationDialog.showErrorDialog(parent, e.getMessage());
        }
    }

    /** Keep Objective-C objects inside the lookup thread's autorelease pool. */
    private static final class Workspace {
        private static final NativeLibrary APP_KIT = NativeLibrary.getInstance("AppKit");
        private static final NativeLibrary OBJC = NativeLibrary.getInstance("/usr/lib/libobjc.A.dylib");
        private static final Function SEND = OBJC.getFunction("objc_msgSend");

        static List<Application> lookup(File file) {
            Pointer pool = OBJC.getFunction("objc_autoreleasePoolPush").invokePointer(new Object[0]);
            try {
                Pointer workspaceClass = type("NSWorkspace");
                Pointer workspace = send(workspaceClass, "sharedWorkspace");
                Pointer path = send(type("NSString"), "stringWithUTF8String:", file.getAbsolutePath());
                Pointer url = send(type("NSURL"), "fileURLWithPath:", path);
                var apps = new ArrayList<Application>();
                add(apps, send(workspace, "URLForApplicationToOpenURL:", url), true);
                // macOS before Monterey exposes only the default app via NSWorkspace.
                Pointer all = selector("URLsForApplicationsToOpenURL:");
                if (OBJC.getFunction("class_getInstanceMethod").invokePointer(new Object[]{workspaceClass, all}) != null) {
                    Pointer urls = SEND.invokePointer(new Object[]{workspace, all, url});
                    long count = SEND.invokeLong(new Object[]{urls, selector("count")});
                    for (long i = 0; i < count; i++)
                        add(apps, send(urls, "objectAtIndex:", i), false);
                }
                return apps;
            } finally {
                OBJC.getFunction("objc_autoreleasePoolPop").invokeVoid(new Object[]{pool});
            }
        }

        // Swing treats application bundles as ordinary folders on macOS.
        private static Icon icon(File bundle) throws IOException {
            Pointer pool = OBJC.getFunction("objc_autoreleasePoolPush").invokePointer(new Object[0]);
            try {
                Pointer path = send(type("NSString"), "stringWithUTF8String:", bundle.getAbsolutePath());
                Pointer image = send(send(type("NSWorkspace"), "sharedWorkspace"), "iconForFile:", path);
                // Request a Retina menu icon rather than serializing every size in the bundle.
                Pointer cgImage;
                try (Memory rect = new Memory(4 * Double.BYTES)) {
                    rect.clear();
                    rect.setDouble(16, 32);
                    rect.setDouble(24, 32);
                    cgImage = send(image, "CGImageForProposedRect:context:hints:", rect, null, null);
                }
                if (cgImage == null)
                    return null;
                Pointer bitmap = send(send(send(type("NSBitmapImageRep"), "alloc"), "initWithCGImage:", cgImage), "autorelease");
                if (bitmap == null)
                    return null;
                // NSBitmapImageFileTypePNG = 4
                Pointer data = send(bitmap, "representationUsingType:properties:", 4L, send(type("NSDictionary"), "dictionary"));
                long length = SEND.invokeLong(new Object[]{data, selector("length")});
                if (length <= 0 || length > 32 * 1024 * 1024)
                    return null;
                byte[] bytes = send(data, "bytes").getByteArray(0, (int) length);
                var source = ImageIO.read(new ByteArrayInputStream(bytes));
                if (source == null)
                    return null;
                return new ImageIcon(new BaseMultiResolutionImage(
                        source.getScaledInstance(16, 16, Image.SCALE_AREA_AVERAGING),
                        source.getScaledInstance(32, 32, Image.SCALE_AREA_AVERAGING)));
            } finally {
                OBJC.getFunction("objc_autoreleasePoolPop").invokeVoid(new Object[]{pool});
            }
        }

        private static void add(List<Application> apps, Pointer url, boolean isDefault) {
            if (url == null)
                return;
            Pointer path = send(url, "path");
            String location = string(path);
            if (location == null)
                return;
            File bundle = new File(location);
            String name = string(send(send(type("NSFileManager"), "defaultManager"), "displayNameAtPath:", path));
            if (name == null || name.isBlank())
                name = bundle.getName();
            Pointer info = send(type("NSBundle"), "bundleWithURL:", url);
            String identifier = string(send(info, "bundleIdentifier"));
            apps.add(new Application(bundle, name.replaceFirst("(?i)\\.app$", ""), identifier, isDefault));
        }

        private static String string(Pointer value) {
            Pointer utf8 = send(value, "UTF8String");
            return utf8 == null ? null : utf8.getString(0, "UTF-8");
        }

        private static Pointer type(String name) {
            return OBJC.getFunction("objc_getClass").invokePointer(new Object[]{name});
        }

        private static Pointer selector(String name) {
            return OBJC.getFunction("sel_registerName").invokePointer(new Object[]{name});
        }

        private static Pointer send(Pointer receiver, String method, Object... args) {
            Object[] call = new Object[args.length + 2];
            call[0] = receiver;
            call[1] = selector(method);
            System.arraycopy(args, 0, call, 2, args.length);
            return SEND.invokePointer(call);
        }
    }
}
