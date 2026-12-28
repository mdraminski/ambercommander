/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.main.table;

import java.awt.AlphaComposite;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

import javax.imageio.ImageIO;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

import com.mucommander.commons.file.AbstractFile;
import com.mucommander.commons.file.protocol.local.LocalFile;
import com.mucommander.module.FileViewersLoader;
import com.mucommander.ui.icon.CustomFileIconProvider;
import com.mucommander.ui.icon.FileIcons;
import com.mucommander.ui.icon.IconManager;
import com.mucommander.ui.main.PreviewImageDecoder;
import com.mucommander.ui.theme.ThemeCache;
import com.mucommander.ui.theme.UiScale;
import com.mucommander.viewer.PdfPreviewRenderer;

/** Paints a grid using the file table's existing rows and selection. */
final class ThumbnailGrid {
    static final int MIN_TILE_SIZE = 80;
    static final int MAX_TILE_SIZE = 224;
    static final int DEFAULT_TILE_SIZE = 128;
    private static final int PADDING = 8;
    private static final int CAPTION_HEIGHT = 24;
    private static final String ELLIPSIS = "…";
    private static final int MAX_PDF_BYTES = 32 * 1024 * 1024;
    private static final int CACHE_PIXEL_BUDGET = 12_000_000;
    private static final int MAX_CACHED_FILES = 256;
    private static final int MAX_PENDING = 12;

    private static final Set<String> IMAGE_SUFFIXES = Arrays.stream(ImageIO.getReaderFileSuffixes())
            .map(suffix -> suffix.toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet());
    private static final ExecutorService READERS = Executors.newFixedThreadPool(2, task -> {
        var thread = new Thread(task, "File thumbnail");
        thread.setDaemon(true);
        return thread;
    });

    private final FileTable table;
    private final JLabel iconOwner = new JLabel();
    private final Map<File, Optional<BufferedImage>> images = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<File, Optional<BufferedImage>> entry) {
            return size() > Math.min(MAX_CACHED_FILES, CACHE_PIXEL_BUDGET / (thumbnailEdge * thumbnailEdge));
        }
    };
    private final Set<File> pending = new HashSet<>();
    private volatile Set<File> visibleFiles = Set.of();
    private long listingVersion = -1;
    private volatile long generation;
    private int outstanding;
    private int tileSize;
    private int thumbnailEdge;

    ThumbnailGrid(FileTable table, int tileSize) {
        this.table = table;
        this.tileSize = tileSize;
        thumbnailEdge = this.tileSize * 2;
    }

    void setTileSize(int size, boolean adjusting) {
        tileSize = size;
        if (!adjusting && thumbnailEdge != tileSize * 2) {
            thumbnailEdge = tileSize * 2;
            clear();
        }
    }

    int getTileHeight() {
        return tileSize + UiScale.scale(CAPTION_HEIGHT);
    }

    int getColumnCount(int width) {
        return Math.max(1, width / tileSize);
    }

    int getHeight(int width, int entries) {
        return (int) Math.min(Integer.MAX_VALUE,
                ((long) entries + getColumnCount(width) - 1) / getColumnCount(width) * getTileHeight());
    }

    Rectangle getTileBounds(int row, int width) {
        int columns = getColumnCount(width);
        int column = row % columns;
        int left = column * width / columns;
        int right = (column + 1) * width / columns;
        return new Rectangle(left, row / columns * getTileHeight(), right - left, getTileHeight());
    }

    Rectangle getCaptionBounds(Rectangle tile) {
        return new Rectangle(tile.x + PADDING, tile.y + tile.height - UiScale.scale(CAPTION_HEIGHT),
                Math.max(0, tile.width - 2 * PADDING), UiScale.scale(CAPTION_HEIGHT));
    }

    int rowAt(Point point, int width, int entries) {
        if (point.x < 0 || point.x >= width || point.y < 0)
            return -1;

        int columns = getColumnCount(width);
        int column = (int) (((long) (point.x + 1) * columns - 1) / width);
        long row = (long) (point.y / getTileHeight()) * columns + column;
        return row < entries ? (int) row : -1;
    }

    void clear() {
        generation++;
        visibleFiles = Set.of();
        pending.clear();
        images.clear();
    }

    void paint(Graphics2D graphics) {
        FileTableModel model = table.getFileTableModel();
        long currentListing = model.getListingVersion();
        if (listingVersion != currentListing) {
            clear();
            listingVersion = currentListing;
        }
        var clip = graphics.getClipBounds();
        if (clip == null)
            clip = new Rectangle(0, 0, table.getWidth(), table.getHeight());
        var viewport = table.getVisibleRect();
        int columns = getColumnCount(table.getWidth());
        int start = Math.max(0, viewport.y / getTileHeight() * columns);
        int end = Math.min(model.getRowCount(), ((viewport.y + viewport.height) / getTileHeight() + 1) * columns);
        var candidates = new ArrayList<File>();
        graphics.setColor(table.getBackground());
        graphics.fill(clip);
        graphics.setFont(table.getFont());
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        for (int row = start; row < end; row++) {
            AbstractFile file = model.getCachedFileAtRow(row);
            if (file == null)
                continue;
            boolean parent = row == 0 && model.hasParentFolder();
            File source = parent ? null : thumbnailSource(file);
            if (source != null)
                candidates.add(source);
            Rectangle tile = getTileBounds(row, table.getWidth());
            if (tile.intersects(clip)) {
                var image = images.getOrDefault(source, Optional.empty()).orElse(null);
                var search = table.getQuickSearch();
                if (table.hasFocus() && search.isActive() && row != table.getSelectedRow()
                        && !search.matches(table.getFileNameAtRow(row))) {
                    var dimmed = (Graphics2D) graphics.create();
                    try {
                        dimmed.setComposite(AlphaComposite.SrcOver.derive(0.30f));
                        paintTile(dimmed, model, row, file, parent, tile, image);
                    } finally {
                        dimmed.dispose();
                    }
                } else {
                    paintTile(graphics, model, row, file, parent, tile, image);
                }
            }
        }
        visibleFiles = Set.copyOf(candidates);
        for (File source : candidates) {
            if (outstanding >= MAX_PENDING)
                break;
            if (!images.containsKey(source) && pending.add(source))
                readInBackground(source);
        }
    }

    private void paintTile(Graphics2D graphics, FileTableModel model, int row, AbstractFile file, boolean parent,
            Rectangle tile, BufferedImage image) {
        boolean selected = row == table.getSelectedRow() && table.isActiveTable();
        boolean marked = model.isRowMarked(row);
        int focus = table.hasFocus() ? ThemeCache.ACTIVE : ThemeCache.INACTIVE;
        int selection = selected ? ThemeCache.SELECTED : ThemeCache.NORMAL;
        int kind = marked ? ThemeCache.MARKED : file.isDirectory() ? ThemeCache.FOLDER : ThemeCache.PLAIN_FILE;
        var foreground = ThemeCache.foregroundColors[focus][selection][kind];
        if (selected) {
            graphics.setColor(ThemeCache.backgroundColors[focus][selection]);
            graphics.fillRoundRect(tile.x + 3, tile.y + 3, tile.width - 6, tile.height - 6, 8, 8);
        } else if (marked) {
            graphics.setColor(foreground);
            graphics.drawRoundRect(tile.x + 3, tile.y + 3, tile.width - 7, tile.height - 7, 8, 8);
        }

        var caption = getCaptionBounds(tile);
        var imageArea = new Rectangle(caption.x, tile.y + PADDING, caption.width, tileSize - 2 * PADDING);
        if (image != null) {
            double scale = Math.min((double) imageArea.width / image.getWidth(),
                    (double) imageArea.height / image.getHeight());
            int width = (int) Math.round(image.getWidth() * scale);
            int height = (int) Math.round(image.getHeight() * scale);
            graphics.drawImage(image, imageArea.x + (imageArea.width - width) / 2,
                    imageArea.y + (imageArea.height - height) / 2, width, height, null);
        } else {
            int size = Math.min(64, Math.min(imageArea.width, imageArea.height));
            if (size > 0) {
                Icon icon = parent
                        ? IconManager.getScaledIcon(IconManager.getInterfaceIcon(IconManager.FILE_ICON_SET,
                                CustomFileIconProvider.PARENT_FOLDER_ICON_NAME), size / 16f)
                        : FileIcons.getFileIcon(file, new Dimension(size, size));
                if (icon != null) {
                    iconOwner.setForeground(foreground);
                    icon.paintIcon(iconOwner, graphics, imageArea.x + (imageArea.width - icon.getIconWidth()) / 2,
                            imageArea.y + (imageArea.height - icon.getIconHeight()) / 2);
                }
            }
        }
        if (!table.isEditing() || table.getEditingRow() != row) {
            var metrics = graphics.getFontMetrics();
            String captionText = fitCaption(parent ? ".." : file.getName(), !parent && !file.isDirectory(),
                    metrics, caption.width);
            int x = caption.x + (caption.width - metrics.stringWidth(captionText)) / 2;
            int baseline = caption.y + (caption.height - metrics.getHeight()) / 2 + metrics.getAscent();
            graphics.setColor(foreground);
            graphics.drawString(captionText, x, baseline);
        }
    }

    private static String fitCaption(String name, boolean keepExtension, FontMetrics metrics, int width) {
        if (metrics.stringWidth(name) <= width)
            return name;

        String extension = keepExtension ? AbstractFile.getExtension(name) : null;
        if (extension == null)
            return ellipsize(name, ELLIPSIS, metrics, width);

        String suffix = "." + extension;
        String ending = ELLIPSIS + suffix;
        if (metrics.stringWidth(ending) <= width)
            return ellipsize(name.substring(0, name.length() - suffix.length()), ending, metrics, width);
        if (metrics.stringWidth(suffix) <= width)
            return suffix;
        return ellipsize(suffix, ELLIPSIS, metrics, width);
    }

    private static String ellipsize(String text, String ending, FontMetrics metrics, int width) {
        if (metrics.stringWidth(ending) > width)
            return "";
        var characters = BreakIterator.getCharacterInstance(Locale.ROOT);
        characters.setText(text);
        int end = characters.first();
        for (int next = characters.next(); next != BreakIterator.DONE; next = characters.next()) {
            if (metrics.stringWidth(text.substring(0, next) + ending) > width)
                break;
            end = next;
        }
        return text.substring(0, end) + ending;
    }

    private static File thumbnailSource(AbstractFile file) {
        if (file.isDirectory() || !LocalFile.SCHEMA.equals(file.getURL().getScheme()))
            return null;
        String extension = file.getExtension();
        if (extension != null && !extension.isEmpty()) {
            String suffix = extension.toLowerCase(Locale.ROOT);
            if (!suffix.equals("pdf") && !suffix.equals("svg") && !IMAGE_SUFFIXES.contains(suffix)
                    && !PreviewImageDecoder.supportsMacImage(suffix))
                return null;
        }
        Object source = file.getUnderlyingFileObject();
        return source instanceof File ? (File) source : null;
    }

    private void readInBackground(File source) {
        long requestGeneration = generation;
        int edge = thumbnailEdge;
        outstanding++;
        READERS.execute(() -> {
            boolean current = requestGeneration == generation && visibleFiles.contains(source);
            BufferedImage image = current ? readThumbnail(source, edge) : null;
            SwingUtilities.invokeLater(() -> {
                outstanding--;
                if (requestGeneration == generation) {
                    pending.remove(source);
                    if (current)
                        images.put(source, Optional.ofNullable(image));
                }
                if (table.isThumbnailsVisible() && table.isShowing())
                    table.repaint();
            });
        });
    }

    private static BufferedImage readThumbnail(File source, int edge) {
        try {
            if (!Files.isRegularFile(source.toPath()))
                return null;
            String name = source.getName();
            int dot = name.lastIndexOf('.');
            String suffix = dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
            if (suffix.equals("pdf"))
                return readPdf(source, edge);
            if (suffix.equals("svg")) {
                try (var input = Files.newInputStream(source.toPath())) {
                    return PreviewImageDecoder.readSvg(input, edge);
                }
            }
            if (PreviewImageDecoder.supportsMacImage(suffix) && !IMAGE_SUFFIXES.contains(suffix))
                return PreviewImageDecoder.readMacImage(source.toPath(), suffix, edge);
            return PreviewImageDecoder.readRaster(source, edge);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static BufferedImage readPdf(File source, int edge) throws IOException, InterruptedException {
        var path = source.toPath();
        if (Files.size(path) > MAX_PDF_BYTES)
            return null;
        for (var service : FileViewersLoader.getViewerServices()) {
            if (service instanceof PdfPreviewRenderer) {
                try (var input = Files.newInputStream(path)) {
                    var bytes = input.readNBytes(MAX_PDF_BYTES + 1);
                    return bytes.length <= MAX_PDF_BYTES
                            ? ((PdfPreviewRenderer) service).renderPage(bytes, 0, edge).getImage() : null;
                }
            }
        }
        return null;
    }

}
