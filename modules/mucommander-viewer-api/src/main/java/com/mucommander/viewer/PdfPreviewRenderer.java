/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Based on the trolCommander opposite-panel preview feature by Oleg Trifonov and contributors.
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */

package com.mucommander.viewer;

import java.awt.image.BufferedImage;
import java.io.IOException;

/** Optional capability of the PDF viewer service for rendering a read-only inline preview. */
public interface PdfPreviewRenderer {
    /** Renders the specified zero-based page within the pixel limit and returns the document page count. */
    RenderedPage renderPage(byte[] pdf, int pageIndex, int maximumEdge) throws IOException, InterruptedException;

    final class RenderedPage {
        private final BufferedImage image;
        private final int pageCount;

        public RenderedPage(BufferedImage image, int pageCount) {
            this.image = image;
            this.pageCount = pageCount;
        }

        public BufferedImage getImage() {
            return image;
        }

        public int getPageCount() {
            return pageCount;
        }
    }
}
