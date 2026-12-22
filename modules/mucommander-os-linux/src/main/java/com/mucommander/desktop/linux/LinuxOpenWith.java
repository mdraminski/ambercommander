/**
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

package com.mucommander.desktop.linux;

import java.awt.Frame;
import java.awt.Image;
import java.io.File;
import java.io.IOException;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import com.mucommander.desktop.DesktopAdapter.OpenWithApplication;
import com.mucommander.desktop.OpenWithIconCache;
import com.mucommander.translator.Translator;
import com.mucommander.ui.dialog.InformationDialog;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;

/** Use desktop IDs, never parse or execute the Exec line of a .desktop file. */
final class LinuxOpenWith {
    private LinuxOpenWith() {}

    interface Gio extends Library {
        Gio API = Native.load("gio-2.0", Gio.class, Map.of(Library.OPTION_STRING_ENCODING, "UTF-8"));

        Pointer g_file_new_for_path(String path);
        Pointer g_file_query_info(Pointer file, String attributes, int flags, Pointer cancel, Pointer error);
        String g_file_info_get_content_type(Pointer info);
        Pointer g_app_info_get_default_for_type(String type, int mustSupportUris);
        Pointer g_app_info_get_all_for_type(String type);
        Pointer g_app_info_get_all();
        String g_app_info_get_id(Pointer app);
        String g_app_info_get_display_name(Pointer app);
        int g_app_info_should_show(Pointer app);
        Pointer g_app_info_get_icon(Pointer app);
        Pointer g_icon_to_string(Pointer icon);
        Pointer g_desktop_app_info_new(String id);
        int g_app_info_launch(Pointer app, Pointer files, Pointer context, Pointer error);
        Pointer g_list_append(Pointer list, Pointer data);
        void g_list_free(Pointer list);
        void g_object_unref(Pointer object);
        void g_free(Pointer memory);
    }

    private static final class App {
        final String id;
        final String name;
        final String icon;
        final boolean primary;

        App(String id, String name, String icon, boolean primary) {
            this.id = id;
            this.name = name;
            this.icon = icon;
            this.primary = primary;
        }

        @Override public String toString() { return name; }
    }

    static List<OpenWithApplication> applications(File file) {
        var result = new ArrayList<OpenWithApplication>();
        for (App app : lookup(file)) {
            Icon icon = OpenWithIconCache.SHARED.get(app.icon, () -> icon(app.icon));
            result.add(new OpenWithApplication(app.name, icon, app.primary,
                    parent -> launch(parent, app.id, file)));
        }
        return result;
    }

    private static String contentType(File file) {
        Gio gio = Gio.API;
        Pointer document = gio.g_file_new_for_path(file.getAbsolutePath());
        try {
            Pointer info = gio.g_file_query_info(document, "standard::content-type", 0, null, null);
            if (info == null)
                return null;
            try {
                return gio.g_file_info_get_content_type(info);
            } finally {
                gio.g_object_unref(info);
            }
        } finally {
            gio.g_object_unref(document);
        }
    }

    // A null document requests the list of visible applications for Other.
    private static List<App> lookup(File file) {
        Gio gio = Gio.API;
        var entries = new LinkedHashMap<String, App>();
        Pointer list;
        if (file == null) {
            list = gio.g_app_info_get_all();
        } else {
            String type = contentType(file);
            if (type == null)
                return List.of();
            Pointer primary = gio.g_app_info_get_default_for_type(type, 0);
            if (primary != null) {
                try {
                    add(entries, primary, true);
                } finally {
                    gio.g_object_unref(primary);
                }
            }
            list = gio.g_app_info_get_all_for_type(type);
        }
        try {
            for (Pointer node = list; node != null; node = node.getPointer(Native.POINTER_SIZE)) {
                Pointer app = node.getPointer(0);
                if (file != null || gio.g_app_info_should_show(app) != 0)
                    add(entries, app, false);
            }
        } finally {
            for (Pointer node = list; node != null; node = node.getPointer(Native.POINTER_SIZE))
                gio.g_object_unref(node.getPointer(0));
            gio.g_list_free(list);
        }
        var result = new ArrayList<>(entries.values());
        result.sort(Comparator.comparing((App app) -> !app.primary)
                .thenComparing(app -> app.name, Collator.getInstance()));
        return result;
    }

    private static void add(Map<String, App> entries, Pointer app, boolean primary) {
        Gio gio = Gio.API;
        String id = gio.g_app_info_get_id(app);
        String name = gio.g_app_info_get_display_name(app);
        if (id == null || name == null || entries.containsKey(id))
            return;
        Pointer icon = gio.g_app_info_get_icon(app);
        Pointer text = icon == null ? null : gio.g_icon_to_string(icon);
        try {
            entries.put(id, new App(id, name, text == null ? null : text.getString(0, "UTF-8"), primary));
        } finally {
            gio.g_free(text);
        }
    }

    private static Icon icon(String key) {
        if (key == null)
            return null;
        if (new File(key).isAbsolute())
            return scaled(new File(key));
        String home = System.getProperty("user.home");
        String dirs = System.getenv().getOrDefault("XDG_DATA_HOME", home + "/.local/share") + ":"
                + System.getenv().getOrDefault("XDG_DATA_DIRS", "/usr/local/share:/usr/share");
        for (String root : dirs.split(":")) {
            for (String size : List.of("16x16", "32x32", "48x48", "64x64", "128x128", "256x256")) {
                File png = new File(root, "icons/hicolor/" + size + "/apps/" + key + ".png");
                if (png.isFile())
                    return scaled(png);
            }
            File png = new File(root, "pixmaps/" + key + ".png");
            if (png.isFile())
                return scaled(png);
        }
        return null;
    }

    private static Icon scaled(File file) {
        ImageIcon icon = new ImageIcon(file.getAbsolutePath());
        return icon.getIconWidth() <= 0 ? null
                : new ImageIcon(icon.getImage().getScaledInstance(16, 16, Image.SCALE_AREA_AVERAGING));
    }

    static void choose(Frame owner, File file) {
        CompletableFuture.supplyAsync(() -> lookup(null)).whenComplete((apps, error) ->
                SwingUtilities.invokeLater(() -> {
                    if (error != null || apps.isEmpty()) {
                        var chooser = new JFileChooser("/usr/bin");
                        if (chooser.showOpenDialog(owner) == JFileChooser.APPROVE_OPTION) {
                            try {
                                new ProcessBuilder(chooser.getSelectedFile().getAbsolutePath(), file.getAbsolutePath()).start();
                            } catch (IOException e) {
                                InformationDialog.showErrorDialog(owner, e.getMessage());
                            }
                        }
                        return;
                    }
                    var selected = (App) JOptionPane.showInputDialog(owner, file.getName(),
                            Translator.get("file_menu.open_with"), JOptionPane.PLAIN_MESSAGE, null,
                            apps.toArray(), apps.get(0));
                    if (selected != null)
                        launch(owner, selected.id, file);
                }));
    }

    private static void launch(Frame owner, String id, File file) {
        CompletableFuture.supplyAsync(() -> launch(id, file)).whenComplete((ok, error) -> {
            if (error != null || !ok)
                SwingUtilities.invokeLater(() -> InformationDialog.showErrorDialog(owner,
                        Translator.get("file_menu.open_with_error", file.getName())));
        });
    }

    static boolean launch(String id, File file) {
        Gio gio = Gio.API;
        Pointer app = gio.g_desktop_app_info_new(id);
        if (app == null)
            return false;
        Pointer document = gio.g_file_new_for_path(file.getAbsolutePath());
        Pointer files = gio.g_list_append(null, document);
        try {
            return gio.g_app_info_launch(app, files, null, null) != 0;
        } finally {
            gio.g_list_free(files);
            gio.g_object_unref(document);
            gio.g_object_unref(app);
        }
    }
}
