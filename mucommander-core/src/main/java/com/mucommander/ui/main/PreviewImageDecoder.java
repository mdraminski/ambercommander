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

import com.github.weisj.jsvg.parser.LoaderContext;
import com.github.weisj.jsvg.parser.SVGLoader;
import com.github.weisj.jsvg.parser.resources.ResourcePolicy;
import com.github.weisj.jsvg.view.ViewBox;
import com.mucommander.commons.runtime.OsFamily;

import javax.imageio.ImageIO;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/** Shared image decoders for the thumbnail grid and Quick View. */
public final class PreviewImageDecoder {
    private static final long MAX_IMAGE_PIXELS = 100_000_000;
    private static final int MAX_SVG_BYTES = 4 * 1024 * 1024;
    private static final Set<String> MAC_IMAGE_SUFFIXES = Set.of("webp", "heic", "heif");
    private static final LoaderContext SVG_CONTEXT = LoaderContext.builder()
            .externalResourcePolicy(ResourcePolicy.DENY_ALL)
            .build();

    private PreviewImageDecoder() {
    }

    public static boolean supportsMacImage(String suffix) {
        return OsFamily.MAC_OS.isCurrent() && MAC_IMAGE_SUFFIXES.contains(suffix);
    }

    public static BufferedImage readMacImage(byte[] bytes, String suffix, int edge)
            throws IOException, InterruptedException {
        var source = Files.createTempFile("amber-preview-", "." + suffix);
        try {
            Files.write(source, bytes);
            return readMacImage(source, suffix, edge);
        } finally {
            Files.deleteIfExists(source);
        }
    }

    public static BufferedImage readSvg(InputStream input, int edge) throws IOException {
        byte[] bytes = input.readNBytes(MAX_SVG_BYTES + 1);
        // JSVG also accepts gzip streams. Only accept plain SVG so the byte limit bounds the XML.
        if (bytes.length > MAX_SVG_BYTES
                || (bytes.length >= 2 && bytes[0] == 0x1f && bytes[1] == (byte) 0x8b))
            return null;
        var document = new SVGLoader().load(new ByteArrayInputStream(bytes), null, SVG_CONTEXT);
        if (document == null)
            return null;
        var size = document.size();
        if (!Float.isFinite(size.width) || size.width <= 0 || !Float.isFinite(size.height) || size.height <= 0)
            return null;
        double scale = (double) edge / Math.max(size.width, size.height);
        int width = Math.max(1, (int) Math.round(size.width * scale));
        int height = Math.max(1, (int) Math.round(size.height * scale));
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            document.render(null, graphics, new ViewBox(0, 0, width, height));
        } finally {
            graphics.dispose();
        }
        return image;
    }

    public static BufferedImage readMacImage(Path path, String suffix, int edge)
            throws IOException, InterruptedException {
        String header;
        try (var input = Files.newInputStream(path)) {
            header = new String(input.readNBytes(12), StandardCharsets.ISO_8859_1);
        }
        boolean matches = suffix.equals("webp") ? header.startsWith("RIFF") && header.startsWith("WEBP", 8)
                : header.startsWith("ftyp", 4);
        if (!matches)
            return null;

        var output = Files.createTempFile("amber-preview-", ".png");
        try {
            var process = new ProcessBuilder("/usr/bin/sips", "-s", "format", "png", "-Z", Integer.toString(edge),
                    path.toAbsolutePath().toString(), "--out", output.toString())
                    .redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .start();
            try {
                return process.waitFor(5, TimeUnit.SECONDS) && process.exitValue() == 0
                        ? readRaster(output.toFile(), edge) : null;
            } finally {
                if (process.isAlive())
                    process.destroyForcibly();
            }
        } finally {
            Files.deleteIfExists(output);
        }
    }

    public static BufferedImage readRaster(File source, int edge) throws IOException {
        try (var stream = ImageIO.createImageInputStream(source)) {
            if (stream == null)
                return null;
            var readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext())
                return null;
            var reader = readers.next();
            try {
                reader.setInput(stream, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || (long) width * height > MAX_IMAGE_PIXELS)
                    return null;
                var parameters = reader.getDefaultReadParam();
                int step = Math.max(1, (Math.max(width, height) - 1) / edge + 1);
                parameters.setSourceSubsampling(step, step, 0, 0);
                return reader.read(0, parameters);
            } finally {
                reader.dispose();
            }
        }
    }
}
