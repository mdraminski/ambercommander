/*
 * Modified for AmberCommander in 2026.
 *
 * This file is part of muCommander, http://www.mucommander.com
 *
 * muCommander is free software; you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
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
package com.mucommander.viewer.pdf;

import com.mucommander.viewer.FileViewerService;
import com.mucommander.viewer.PdfPreviewRenderer;

import org.icepdf.core.exceptions.PDFSecurityException;
import org.icepdf.core.pobjects.Document;
import org.icepdf.core.pobjects.Page;
import org.icepdf.core.util.GraphicsRenderingHints;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;

/**
 * Service provider for PDF file viewer.
 *
 * @author Arik Hadas
 */
public class PdfFileViewerServiceProvider implements FileViewerService, PdfPreviewRenderer {

    private final PdfFileViewer service;

    public PdfFileViewerServiceProvider() {
        this.service = new PdfFileViewer();
    }

    @Override
    public String getName() {
        return service.getName();
    }

    @Override
    public int getOrderPriority() {
        return service.getOrderPriority();
    }

    @Override
    public com.mucommander.viewer.CanOpen canOpenFile(com.mucommander.commons.file.AbstractFile file) {
        return service.canOpenFile(file);
    }

    @Override
    public com.mucommander.viewer.FileViewer createFileViewer(boolean fromSearchWithContent) {
        return service.createFileViewer(fromSearchWithContent);
    }

    @Override
    public RenderedPage renderPage(byte[] pdf, int pageIndex, int maximumEdge) throws IOException, InterruptedException {
        var document = new Document();
        try {
            document.setByteArray(pdf, 0, pdf.length, "PDF preview");
            int pageCount = document.getNumberOfPages();
            if (pageIndex < 0 || pageIndex >= pageCount) {
                throw new IOException("PDF page is out of range");
            }
            var size = document.getPageTree().getPage(pageIndex).getSize(Page.BOUNDARY_CROPBOX, 0, 1);
            double pageWidth = size.getWidth();
            double pageHeight = size.getHeight();
            if (!Double.isFinite(pageWidth) || !Double.isFinite(pageHeight) || pageWidth <= 0 || pageHeight <= 0) {
                throw new IOException("Invalid PDF page dimensions");
            }
            double scale = maximumEdge / Math.max(pageWidth, pageHeight);
            int width = Math.max(1, (int) Math.round(pageWidth * scale));
            int height = Math.max(1, (int) Math.round(pageHeight * scale));
            var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            var graphics = image.createGraphics();
            try {
                graphics.setColor(Color.WHITE);
                graphics.fillRect(0, 0, width, height);
                document.paintPage(pageIndex, graphics, GraphicsRenderingHints.SCREEN, Page.BOUNDARY_CROPBOX, 0, (float) scale);
            } finally {
                graphics.dispose();
            }
            return new RenderedPage(image, pageCount);
        } catch (PDFSecurityException e) {
            throw new IOException("Unable to decrypt PDF preview", e);
        } finally {
            document.dispose();
        }
    }
}
