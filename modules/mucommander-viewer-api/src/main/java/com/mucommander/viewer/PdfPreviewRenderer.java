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
