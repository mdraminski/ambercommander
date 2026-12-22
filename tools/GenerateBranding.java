/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/** Exports the approved master artwork without changing its shape or colours. Run from the repository root. */
public class GenerateBranding {
    private static final Path RESOURCES = Path.of("modules/mucommander-core/src/main/resources/images/mucommander");

    public static void main(String[] args) throws Exception {
        BufferedImage master = ImageIO.read(Path.of("branding/ambercommander.png").toFile());
        if (master == null || !master.getColorModel().hasAlpha())
            throw new IllegalArgumentException("The approved master must be a PNG with transparency");
        for (int size : new int[]{16, 24, 32, 48, 64, 128, 256, 512, 1024}) {
            BufferedImage image = resize(master, size);
            writePng(image, RESOURCES.resolve("icon" + size + "_24.png"));
            writePng(image, Path.of("package/linux/hicolor/" + size + "x" + size + "/apps/ambercommander.png"));
        }
        writePng(resize(master, 16), RESOURCES.resolve("icon16_8.png"));
        writePng(resize(master, 512), Path.of("package/linux/ambercommander.png"));
        writeIco(master, Path.of("package/windows/ambercommander.ico"));
        writeIcns(master, Path.of("package/osx/ambercommander.icns"));
    }

    private static BufferedImage resize(BufferedImage source, int size) {
        // Successive reductions preserve the narrow cutouts better than one large downscale.
        BufferedImage current = source;
        while (current.getWidth() > size * 2) current = scale(current, Math.max(size, current.getWidth() / 2));
        return scale(current, size);
    }

    private static BufferedImage scale(BufferedImage source, int size) {
        BufferedImage result = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = result.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(source, 0, 0, size, size, null);
        g.dispose();
        return result;
    }

    private static byte[] png(BufferedImage image) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        return bytes.toByteArray();
    }

    private static void writePng(BufferedImage image, Path destination) throws Exception {
        Files.createDirectories(destination.getParent());
        Files.write(destination, png(image));
    }

    private static void writeIco(BufferedImage master, Path destination) throws Exception {
        int[] sizes = {16, 24, 32, 48, 64, 128, 256};
        List<byte[]> images = new ArrayList<>();
        for (int size : sizes) images.add(png(resize(master, size)));
        int offset = 6 + 16 * sizes.length;
        ByteBuffer ico = ByteBuffer.allocate(offset + images.stream().mapToInt(a -> a.length).sum())
                .order(ByteOrder.LITTLE_ENDIAN);
        ico.putShort((short) 0).putShort((short) 1).putShort((short) sizes.length);
        for (int i = 0; i < sizes.length; i++) {
            int size = sizes[i];
            ico.put((byte) (size == 256 ? 0 : size)).put((byte) (size == 256 ? 0 : size));
            ico.put((byte) 0).put((byte) 0).putShort((short) 1).putShort((short) 32);
            ico.putInt(images.get(i).length).putInt(offset);
            offset += images.get(i).length;
        }
        for (byte[] image : images) ico.put(image);
        Files.write(destination, ico.array());
    }

    private static void writeIcns(BufferedImage master, Path destination) throws Exception {
        // PNG-backed ICNS representations, including Retina variants, for modern macOS.
        String[] types = {"icp4", "icp5", "icp6", "ic07", "ic08", "ic09", "ic10", "ic11", "ic12", "ic13", "ic14"};
        int[] sizes = {16, 32, 64, 128, 256, 512, 1024, 32, 64, 256, 512};
        ByteArrayOutputStream chunks = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(chunks)) {
            for (int i = 0; i < types.length; i++) {
                byte[] image = png(resize(master, sizes[i]));
                out.writeBytes(types[i]);
                out.writeInt(image.length + 8);
                out.write(image);
            }
        }
        try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(destination))) {
            out.writeBytes("icns");
            out.writeInt(chunks.size() + 8);
            chunks.writeTo(out);
        }
    }
}
