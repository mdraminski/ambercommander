/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.dialog.about;

import org.testng.annotations.Test;

import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

public class ProjectDocumentTest {
    @Test
    public void formatsBundledMarkdownWithoutRenderingRawHtml() {
        String markdown = String.join("\n",
                "# AmberCommander",
                "<img src=\"branding/ambercommander.png\">",
                "## [Unreleased]",
                "- **About** links to the [changelog](CHANGELOG.md).",
                "- Settings use `--preferences <folder>`.",
                "```sh",
                "./gradlew test <file>",
                "```",
                "<script>alert(1)</script>",
                "[unsafe](file:///tmp/other.md)",
                "[Unreleased]: https://example.com/changes");

        String html = ProjectDocument.toHtml(markdown, "#8a4400");
        assertTrue(html.contains("<h2><a href=\"https://example.com/changes\">Unreleased</a></h2>"));
        assertTrue(html.contains("<li><b>About</b> links to the <a href=\"CHANGELOG.md\">changelog</a>.</li>"));
        assertTrue(html.contains("<code>--preferences &lt;folder&gt;</code>"));
        assertTrue(html.contains("<pre>./gradlew test &lt;file&gt;\n</pre>"));
        assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"));
        assertFalse(html.contains("<img"));
        assertFalse(html.contains("href=\"file:"));
    }

    @Test
    public void displaysBundledScreenshotAndGuideLinkOnlyInAbout() {
        String markdown = "[User Guide](docs/USER_GUIDE.md)\n\n"
                + "![AmberCommander screenshots](docs/images/ambercommander-showcase.png)\n\n"
                + "[Disk Usage Analyzer](docs/assets/screenshots/disk-usage-analyzer.png)\n\n"
                + "![Untrusted image](https://example.com/image.png)";

        String html = ProjectDocument.toHtml(markdown, "#8a4400");
        assertTrue(html.contains("href=\"docs/USER_GUIDE.md\">User Guide</a>"));
        assertTrue(html.contains("ambercommander-showcase.png\" alt=\"AmberCommander screenshots\""));
        assertTrue(html.contains("/blob/HEAD/docs/assets/screenshots/disk-usage-analyzer.png\">Disk Usage Analyzer</a>"));
        assertFalse(html.contains("<img src=\"https://example.com/"));
        assertTrue(ProjectDocument.toHtml("# AmberCommander User Guide", "#8a4400")
                .contains("<h1>AmberCommander User Guide</h1>"));

        String preview = ProjectDocument.toPreviewHtml(markdown);
        assertFalse(preview.contains("<img"));
        assertFalse(preview.contains("href=\"docs/USER_GUIDE.md\""));
        assertFalse(preview.contains("/blob/HEAD/"));
    }
}
