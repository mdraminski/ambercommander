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

import javax.swing.JComponent;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/** A scrollable PDF page with scaling independent of the current page image. */
final class PdfPreviewPageView extends JComponent implements Scrollable {
    private static final double ZOOM_STEP = 1.25;
    private static final double MIN_SCALE = 0.02;
    private static final double MAX_SCALE = 4;
    private static final int SCROLL_UNIT = 24;

    private BufferedImage page;
    private boolean fitWidth;
    private double manualScale;

    void setPage(BufferedImage page) {
        this.page = page;
        refreshLayout();
    }

    void setFitWidth(boolean fitWidth) {
        this.fitWidth = fitWidth;
        manualScale = 0;
        refreshLayout();
    }

    void zoom(boolean in) {
        if (!canZoom(in)) {
            return;
        }
        double current = scale();
        manualScale = in ? Math.min(MAX_SCALE, current * ZOOM_STEP)
                : Math.max(MIN_SCALE, current / ZOOM_STEP);
        fitWidth = false;
        refreshLayout();
    }

    boolean canZoom(boolean in) {
        return page != null && (in ? scale() < MAX_SCALE : scale() > MIN_SCALE);
    }

    void refreshLayout() {
        revalidate();
        repaint();
    }

    private double scale() {
        if (manualScale > 0) {
            return manualScale;
        }
        Dimension extent = viewportSize();
        double widthScale = (double) Math.max(1, extent.width) / page.getWidth();
        return fitWidth ? widthScale : Math.min(1, Math.min(widthScale,
                (double) Math.max(1, extent.height) / page.getHeight()));
    }

    private Dimension viewportSize() {
        return getParent() instanceof JViewport ? ((JViewport) getParent()).getExtentSize()
                : getPreferredScrollableViewportSize();
    }

    @Override
    public Dimension getPreferredSize() {
        if (page == null) {
            return new Dimension();
        }
        double scale = scale();
        return new Dimension(Math.max(1, (int) Math.round(page.getWidth() * scale)),
                Math.max(1, (int) Math.round(page.getHeight() * scale)));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        if (page == null) {
            return;
        }
        var size = getPreferredSize();
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(page, Math.max(0, (getWidth() - size.width) / 2),
                    Math.max(0, (getHeight() - size.height) / 2), size.width, size.height, null);
        } finally {
            g.dispose();
        }
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return new Dimension(320, 240);
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
        return SCROLL_UNIT;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        int span = orientation == SwingConstants.HORIZONTAL ? visible.width : visible.height;
        return Math.max(SCROLL_UNIT, span - SCROLL_UNIT);
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return manualScale == 0 || getPreferredSize().width <= viewportSize().width;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return (manualScale == 0 && !fitWidth) || getPreferredSize().height <= viewportSize().height;
    }
}
