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

package com.mucommander.ui.dialog.about;

import com.mucommander.RuntimeConstants;
import com.mucommander.conf.MuConfigurations;
import com.mucommander.conf.MuPreference;
import com.mucommander.translator.Translator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

import java.nio.charset.Charset;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Properties;

/** The runtime and build information displayed by the About dialog. */
final class AboutSystemInfo {
    private static final Logger LOGGER = LoggerFactory.getLogger(AboutSystemInfo.class);
    private static final Properties LIBRARY_VERSIONS = loadLibraryVersions();

    private AboutSystemInfo() {
    }

    static String toHtml(String accent) {
        Locale locale = Locale.getDefault();
        StringBuilder html = new StringBuilder("<html><head><style>h3, a { color: ")
                .append(accent).append("; }</style></head><body>");
        html.append("<table width=\"100%\" cellspacing=\"0\" cellpadding=\"4\"><tr>");
        column(html, "build",
                row("build_number", RuntimeConstants.BUILD_NUMBER),
                row("build_date", buildDate()),
                row("revision", RuntimeConstants.GIT_HASH));
        column(html, "java",
                row("java_runtime", System.getProperty("java.runtime.version")),
                row("java_vm", System.getProperty("java.vm.name")),
                row("java_vm_version", System.getProperty("java.vm.version")),
                row("java_vendor", System.getProperty("java.vm.vendor")));
        html.append("</tr><tr>");
        column(html, "os",
                row("os_name", System.getProperty("os.name")),
                row("os_version", System.getProperty("os.version")),
                row("architecture", System.getProperty("os.arch")));
        column(html, "locale",
                row("system_locale", locale.toLanguageTag()),
                row("app_language", MuConfigurations.getPreferences().getVariable(MuPreference.LANGUAGE)),
                row("encoding", Charset.defaultCharset().name()));
        html.append("</tr></table>");

        heading(html, "libraries");
        html.append("<table width=\"100%\" cellspacing=\"0\" cellpadding=\"4\"><tr><td valign=\"top\" width=\"50%\">");
        library(html, "FlatLaf", "flatlaf", "library_appearance",
                "https://www.formdev.com/flatlaf/");
        library(html, "JSVG", "jsvg", "library_svg",
                "https://github.com/weisJ/jsvg");
        library(html, "JediTerm", "jediterm-core", "library_terminal",
                "https://github.com/JetBrains/jediterm");
        library(html, "Zip4j", "zip4j", "library_zip",
                "https://github.com/srikanth-lingala/zip4j");
        library(html, "7-Zip-JBinding", "sevenzipjbinding", "library_archives",
                "https://github.com/borisbrodski/sevenzipjbinding");
        html.append("</td><td valign=\"top\" width=\"50%\">");
        library(html, "JSch", "jsch", "library_sftp",
                "https://github.com/mwiede/jsch");
        library(html, "SMBJ", "smbj", "library_smb",
                "https://github.com/hierynomus/smbj");
        library(html, "RSyntaxTextArea", "rsyntaxtextarea", "library_editor",
                "https://bobbylight.github.io/RSyntaxTextArea/");
        library(html, "ICEpdf", "icepdf-viewer", "library_pdf",
                "https://github.com/pcorless/icepdf");
        return html.append("</td></tr></table></body></html>").toString();
    }

    private static Properties loadLibraryVersions() {
        Properties versions = new Properties();
        try (var stream = AboutSystemInfo.class.getResourceAsStream("/about/libraries.properties")) {
            if (stream == null) {
                LOGGER.warn("About library versions are missing");
            } else {
                versions.load(stream);
            }
        } catch (IOException e) {
            LOGGER.warn("Could not read About library versions", e);
        }
        return versions;
    }

    private static void library(StringBuilder html, String name, String artifact, String role, String url) {
        html.append("<b><a href=\"").append(ProjectDocument.escape(url)).append("\">")
                .append(ProjectDocument.escape(name)).append("</a></b>&nbsp;")
                .append(ProjectDocument.escape(LIBRARY_VERSIONS.getProperty(artifact, text("unavailable"))))
                .append(" &middot; ").append(ProjectDocument.escape(text(role))).append("<br>");
    }

    private static String buildDate() {
        if ("?".equals(RuntimeConstants.VERSION)) {
            return null;
        }
        try {
            return LocalDate.parse(RuntimeConstants.BUILD_DATE, DateTimeFormatter.BASIC_ISO_DATE).toString();
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }

    private static String text(String key) {
        return Translator.get("about." + key);
    }

    private static void heading(StringBuilder html, String key) {
        html.append("<h3>").append(ProjectDocument.escape(text(key))).append("</h3>");
    }

    private static void column(StringBuilder html, String section, Row... rows) {
        html.append("<td valign=\"top\" width=\"50%\">");
        heading(html, section);
        for (Row row : rows) {
            field(html, row.label, row.value);
        }
        html.append("</td>");
    }

    private static void field(StringBuilder html, String label, String value) {
        String display = value == null || value.isBlank() || "?".equals(value) ? text("unavailable") : value;
        html.append("<b>").append(ProjectDocument.escape(label)).append("</b> &nbsp;")
                .append(ProjectDocument.escape(display)).append("<br>");
    }

    private static Row row(String key, String value) {
        return new Row(text(key), value);
    }

    private static final class Row {
        private final String label;
        private final String value;

        private Row(String label, String value) {
            this.label = label;
            this.value = value;
        }
    }
}
