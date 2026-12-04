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

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Formats basic Markdown for the About dialog and Quick View. */
public final class ProjectDocument {
    static final String README = "README.md";
    static final String USER_GUIDE = "docs/USER_GUIDE.md";
    private static final String SCREENSHOT = "docs/images/ambercommander-thumbnails-macos.png";
    private static final Pattern REFERENCE = Pattern.compile("^\\[([^\\]]+)]\\s*:\\s*(https://\\S+)$");
    private static final Pattern HEADING = Pattern.compile("^(#{1,6}) (.+)$");
    private static final Pattern INLINE = Pattern.compile("`([^`]+)`|\\*\\*([^*]+)\\*\\*|\\[([^\\[\\]]+)](?:\\(([^()\\s]+)\\))?");
    private static final Pattern LIST_ITEM = Pattern.compile("^([-+*]|[0-9]+[.)]) +(.+)$");

    private ProjectDocument() {
    }

    static String toHtml(String markdown, String linkColor) {
        return toHtml(markdown, "a { color: " + linkColor + "; }", true, false);
    }

    static String toGuideHtml(String markdown, String linkColor) {
        return toHtml(markdown, "a { color: " + linkColor + "; }", true, true);
    }

    public static String toPreviewHtml(String markdown) {
        return toHtml(markdown, "", false, false);
    }

    private static String toHtml(String markdown, String stylesheet, boolean bundled, boolean guideAnchors) {
        String[] lines = markdown.split("\\R");
        Map<String, String> references = new HashMap<>();
        for (String line : lines) {
            var reference = REFERENCE.matcher(line);
            if (reference.matches()) {
                references.put(reference.group(1), reference.group(2));
            }
        }

        StringBuilder html = new StringBuilder("<html><head><style>")
                .append(stylesheet).append("</style></head><body>");
        boolean code = false;
        String list = "";
        for (String line : lines) {
            var item = LIST_ITEM.matcher(line);
            String nextList = !code && item.matches() ? (item.group(1).length() == 1 ? "ul" : "ol") : "";
            if (!list.equals(nextList)) {
                if (!list.isEmpty()) {
                    html.append("</").append(list).append('>');
                }
                if (!nextList.isEmpty()) {
                    html.append('<').append(nextList).append('>');
                }
                list = nextList;
            }
            if (line.startsWith("```")) {
                html.append(code ? "</pre>" : "<pre>");
                code = !code;
                continue;
            }
            if (code) {
                html.append(escape(line)).append('\n');
                continue;
            }
            // The dialog header already displays the README's artwork and project name.
            if (line.isBlank() || (bundled && (line.startsWith("<img ") || "# AmberCommander".equals(line)))
                    || REFERENCE.matcher(line).matches()) {
                continue;
            }
            if (bundled && line.startsWith("![") && line.endsWith("](" + SCREENSHOT + ")")) {
                var image = ProjectDocument.class.getResource("/about/" + SCREENSHOT);
                String alt = line.substring(2, line.lastIndexOf("]("));
                html.append("<p>");
                if (image != null) {
                    html.append("<img src=\"").append(escape(image.toExternalForm())).append("\" alt=\"")
                            .append(escape(alt)).append("\" width=\"540\" height=\"297\">");
                } else {
                    html.append(escape(alt));
                }
                html.append("</p>");
                continue;
            }
            var heading = HEADING.matcher(line);
            if (heading.matches()) {
                String tag = "h" + heading.group(1).length();
                html.append('<').append(tag).append('>');
                String name = heading.group(2);
                if (guideAnchors) {
                    String anchor = name.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N} _-]", "")
                            .replace(' ', '-');
                    html.append("<a name=\"").append(escape(anchor)).append("\">&#8203;</a>");
                }
                html.append(inline(name, references, bundled)).append("</").append(tag).append('>');
            } else if (!list.isEmpty()) {
                html.append("<li>").append(inline(item.group(2), references, bundled)).append("</li>");
            } else {
                html.append("<p>").append(inline(line, references, bundled)).append("</p>");
            }
        }
        if (!list.isEmpty()) {
            html.append("</").append(list).append('>');
        }
        if (code) {
            html.append("</pre>");
        }
        return html.append("</body></html>").toString();
    }

    private static String inline(String text, Map<String, String> references, boolean bundled) {
        StringBuilder html = new StringBuilder();
        int offset = 0;
        var token = INLINE.matcher(text);
        while (token.find()) {
            html.append(escape(text.substring(offset, token.start())));
            if (token.group(1) != null) {
                html.append("<code>").append(escape(token.group(1))).append("</code>");
            } else if (token.group(2) != null) {
                html.append("<b>").append(escape(token.group(2))).append("</b>");
            } else {
                String label = token.group(3);
                String url = token.group(4) == null ? references.get(label) : token.group(4);
                if (url != null && (url.startsWith("https://")
                        || (bundled && ("LICENSE".equals(url) || "CHANGELOG.md".equals(url)
                        || README.equals(url) || USER_GUIDE.equals(url))))) {
                    html.append("<a href=\"").append(escape(url)).append("\">").append(escape(label)).append("</a>");
                } else {
                    html.append(escape(token.group()));
                }
            }
            offset = token.end();
        }
        return html.append(escape(text.substring(offset))).toString();
    }

    static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
