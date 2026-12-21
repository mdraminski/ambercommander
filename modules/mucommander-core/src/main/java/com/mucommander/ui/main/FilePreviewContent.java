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

package com.mucommander.ui.main;

import com.mucommander.commons.file.AbstractFile;
import com.mucommander.commons.io.EncodingDetector;
import com.mucommander.commons.io.bom.BOMInputStream;
import com.mucommander.module.FileViewersLoader;
import com.mucommander.ui.dialog.about.ProjectDocument;
import com.mucommander.viewer.PdfPreviewRenderer;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Locale;

/** A bounded snapshot of a read-only text, image or PDF preview. No Swing components are created here. */
final class FilePreviewContent {
    enum Kind { TEXT, MARKDOWN, IMAGE, PDF, DIRECTORY, UNSUPPORTED, IMAGE_TOO_LARGE, PDF_TOO_LARGE }

    private static final int TEXT_BYTES = 64 * 1024;
    private static final int IMAGE_BYTES = 16 * 1024 * 1024;
    private static final int PDF_BYTES = 32 * 1024 * 1024;
    private static final int IMAGE_EDGE = 1600;
    private static final long IMAGE_PIXELS = 64_000_000L;

    final Kind kind;
    final String text;
    final String renderedMarkdown;
    final BufferedImage image;
    final boolean truncated;
    final PdfPage pdfPage;

    private FilePreviewContent(Kind kind, String text, BufferedImage image, boolean truncated) {
        this(kind, text, image, truncated, null);
    }

    private FilePreviewContent(Kind kind, String text, BufferedImage image, boolean truncated, PdfPage pdfPage) {
        this.kind = kind;
        this.text = text;
        this.renderedMarkdown = kind == Kind.MARKDOWN ? ProjectDocument.toPreviewHtml(text) : null;
        this.image = image;
        this.truncated = truncated;
        this.pdfPage = pdfPage;
    }

    static final class PdfPage {
        private final PdfPreviewRenderer renderer;
        private final byte[] bytes;
        final int index;
        final int count;

        private PdfPage(PdfPreviewRenderer renderer, byte[] bytes, int index, int count) {
            this.renderer = renderer;
            this.bytes = bytes;
            this.index = index;
            this.count = count;
        }

        FilePreviewContent render(int pageIndex) throws IOException, InterruptedException {
            return renderPdfPage(renderer, bytes, pageIndex);
        }
    }

    static FilePreviewContent read(AbstractFile file) throws IOException, InterruptedException {
        if (file.isDirectory()) {
            return message(Kind.DIRECTORY);
        }
        Object underlyingFile = file.getUnderlyingFileObject();
        if (underlyingFile instanceof File && !Files.isRegularFile(((File) underlyingFile).toPath())) {
            return message(Kind.UNSUPPORTED);
        }
        try (InputStream input = file.getInputStream()) {
            byte[] sample = input.readNBytes(TEXT_BYTES + 1);
            String extension = file.getExtension();
            String suffix = extension == null ? "" : extension.toLowerCase(Locale.ROOT);
            if ("pdf".equals(suffix)
                    || (sample.length >= 5 && new String(sample, 0, 5, StandardCharsets.US_ASCII).equals("%PDF-"))) {
                return readPdf(sample, input);
            }
            if ("svg".equals(suffix)) {
                var svg = new SequenceInputStream(new ByteArrayInputStream(sample), input);
                return imagePreview(PreviewImageDecoder.readSvg(svg, IMAGE_EDGE));
            }
            ImageReader reader = findImageReader(sample);
            if (reader != null) {
                try {
                    return readImage(reader, sample, input);
                } finally {
                    reader.dispose();
                }
            }
            if (PreviewImageDecoder.supportsMacImage(suffix)) {
                if (underlyingFile instanceof File) {
                    return imagePreview(PreviewImageDecoder.readMacImage(
                            ((File) underlyingFile).toPath(), suffix, IMAGE_EDGE));
                }
                byte[] bytes = readRemaining(sample, input, IMAGE_BYTES);
                if (bytes == null) {
                    return message(Kind.IMAGE_TOO_LARGE);
                }
                return imagePreview(PreviewImageDecoder.readMacImage(bytes, suffix, IMAGE_EDGE));
            }
            return readText(sample, "md".equals(suffix) || "markdown".equals(suffix));
        }
    }

    private static FilePreviewContent imagePreview(BufferedImage image) {
        return image == null ? message(Kind.UNSUPPORTED) : new FilePreviewContent(Kind.IMAGE, null, image, false);
    }

    private static ImageReader findImageReader(byte[] sample) throws IOException {
        try (var probe = new MemoryCacheImageInputStream(new ByteArrayInputStream(sample))) {
            var readers = ImageIO.getImageReaders(probe);
            return readers.hasNext() ? readers.next() : null;
        }
    }

    private static FilePreviewContent readImage(ImageReader reader, byte[] sample, InputStream input) throws IOException {
        byte[] imageBytes = readRemaining(sample, input, IMAGE_BYTES);
        if (imageBytes == null) {
            return message(Kind.IMAGE_TOO_LARGE);
        }
        try (var imageStream = new MemoryCacheImageInputStream(new ByteArrayInputStream(imageBytes))) {
            reader.setInput(imageStream, true, true);
            int width = reader.getWidth(0);
            int height = reader.getHeight(0);
            if ((long) width * height > IMAGE_PIXELS) {
                return message(Kind.IMAGE_TOO_LARGE);
            }
            int step = Math.max(1, (Math.max(width, height) - 1) / IMAGE_EDGE + 1);
            var parameters = reader.getDefaultReadParam();
            parameters.setSourceSubsampling(step, step, 0, 0);
            return new FilePreviewContent(Kind.IMAGE, null, reader.read(0, parameters), false);
        }
    }

    private static FilePreviewContent readPdf(byte[] sample, InputStream input) throws IOException, InterruptedException {
        for (var service : FileViewersLoader.getViewerServices()) {
            if (service instanceof PdfPreviewRenderer) {
                byte[] pdf = readRemaining(sample, input, PDF_BYTES);
                if (pdf == null) {
                    return message(Kind.PDF_TOO_LARGE);
                }
                return renderPdfPage((PdfPreviewRenderer) service, pdf, 0);
            }
        }
        return message(Kind.UNSUPPORTED);
    }

    private static FilePreviewContent renderPdfPage(PdfPreviewRenderer renderer, byte[] bytes, int index)
            throws IOException, InterruptedException {
        var rendered = renderer.renderPage(bytes, index, IMAGE_EDGE);
        var page = new PdfPage(renderer, bytes, index, rendered.getPageCount());
        return new FilePreviewContent(Kind.PDF, null, rendered.getImage(), false, page);
    }

    private static byte[] readRemaining(byte[] sample, InputStream input, int limit) throws IOException {
        if (sample.length <= TEXT_BYTES) {
            return sample;
        }
        byte[] remaining = input.readNBytes(limit + 1 - sample.length);
        if (sample.length + remaining.length > limit) {
            return null;
        }
        byte[] combined = Arrays.copyOf(sample, sample.length + remaining.length);
        System.arraycopy(remaining, 0, combined, sample.length, remaining.length);
        return combined;
    }

    private static FilePreviewContent readText(byte[] sample, boolean markdown) throws IOException {
        boolean truncated = sample.length > TEXT_BYTES;
        String text;
        try (var bytes = new BOMInputStream(new ByteArrayInputStream(sample, 0, Math.min(sample.length, TEXT_BYTES)))) {
            byte[] content = bytes.readAllBytes();
            var bom = bytes.getBOM();
            if (bom != null) {
                text = decode(content, Charset.forName(bom.getEncoding()), truncated);
            } else {
                try {
                    text = decode(content, StandardCharsets.UTF_8, truncated);
                } catch (CharacterCodingException e) {
                    String encoding = EncodingDetector.detectEncoding(content);
                    if (encoding == null || !Charset.isSupported(encoding)) {
                        return message(Kind.UNSUPPORTED);
                    }
                    text = decode(content, Charset.forName(encoding), truncated);
                }
            }
        } catch (CharacterCodingException e) {
            return message(Kind.UNSUPPORTED);
        }
        if (text.chars().anyMatch(ch -> Character.isISOControl(ch) && ch != '\n' && ch != '\r' && ch != '\t' && ch != '\f')) {
            return message(Kind.UNSUPPORTED);
        }
        return new FilePreviewContent(markdown ? Kind.MARKDOWN : Kind.TEXT, text, null, truncated);
    }

    private static String decode(byte[] bytes, Charset charset, boolean truncated) throws CharacterCodingException {
        var decoder = charset.newDecoder();
        var input = ByteBuffer.wrap(bytes);
        if (!truncated) {
            return decoder.decode(input).toString();
        }
        // A character may straddle the byte limit. Keep the complete characters before it.
        CharBuffer output = CharBuffer.allocate((int) Math.ceil(bytes.length * decoder.maxCharsPerByte()));
        var result = decoder.decode(input, output, false);
        if (result.isError()) {
            result.throwException();
        }
        return output.flip().toString();
    }

    private static FilePreviewContent message(Kind kind) {
        return new FilePreviewContent(kind, null, null, false);
    }
}
