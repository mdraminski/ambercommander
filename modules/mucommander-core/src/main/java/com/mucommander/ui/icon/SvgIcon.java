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


package com.mucommander.ui.icon;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BaseMultiResolutionImage;
import java.awt.image.BufferedImage;
import java.net.URL;

import javax.swing.AbstractButton;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.JToolBar;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import com.github.weisj.jsvg.SVGDocument;
import com.github.weisj.jsvg.parser.LoaderContext;
import com.github.weisj.jsvg.parser.SVGLoader;
import com.github.weisj.jsvg.parser.resources.ResourcePolicy;
import com.github.weisj.jsvg.view.ViewBox;

/** Paints a themed SVG at the scale of the destination graphics. */
final class SvgIcon extends ImageIcon {
    private static final LoaderContext LOCAL_ASSETS = LoaderContext.builder()
            .externalResourcePolicy(ResourcePolicy.DENY_ALL)
            .build();

    private final SVGDocument document;
    private final int size;
    private final Insets insets;
    private final SVGDocument colorDocument;
    private final SvgIcon badge;

    private SvgIcon(SVGDocument document, int size, Insets insets, SVGDocument colorDocument, SvgIcon badge) {
        this.document = document;
        this.size = size;
        this.insets = insets;
        this.colorDocument = colorDocument;
        this.badge = badge;
    }

    static SvgIcon load(URL flatResource, URL colorResource) {
        var loader = new SVGLoader();
        SVGDocument flat = loader.load(flatResource, LOCAL_ASSETS);
        if (flat == null) {
            return null;
        }
        SVGDocument color = colorResource == null ? null : loader.load(colorResource, LOCAL_ASSETS);
        return new SvgIcon(flat, 16, new Insets(0, 0, 0, 0), color, null);
    }

    SvgIcon scaled(float scale) {
        return new SvgIcon(document, Math.max(1, Math.round(size * scale)), insets, colorDocument, badge);
    }

    SvgIcon monochrome() {
        return colorDocument == null ? this : new SvgIcon(document, size, insets, null, badge);
    }

    SvgIcon padded(Insets padding) {
        return new SvgIcon(document, size, new Insets(insets.top + padding.top, insets.left + padding.left,
                insets.bottom + padding.bottom, insets.right + padding.right), colorDocument, badge);
    }

    SvgIcon withBadge(SvgIcon overlay) {
        return new SvgIcon(document, size, insets, colorDocument, overlay);
    }

    @Override
    public int getIconWidth() {
        return insets.left + size + insets.right;
    }

    @Override
    public int getIconHeight() {
        return insets.top + size + insets.bottom;
    }

    @Override
    public void paintIcon(Component component, Graphics graphics, int x, int y) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            float left = x + insets.left;
            float top = y + insets.top;
            if (badge == null) {
                paintGlyph(component, g, left, top, size);
            } else {
                float badgeSize = size * 0.6f;
                float badgeTop = top + size - badgeSize;
                var clip = g.getClip();
                var area = new Area(new Rectangle2D.Float(left, top, size, size));
                area.subtract(new Area(new Ellipse2D.Float(left - 0.5f, badgeTop - 0.5f, badgeSize + 1, badgeSize + 1)));
                g.clip(area);
                paintGlyph(component, g, left, top, size);
                g.setClip(clip);
                badge.paintGlyph(component, g, left, badgeTop, badgeSize);
            }
        } finally {
            g.dispose();
        }
    }

    private void paintGlyph(Component component, Graphics2D g, float x, float y, float side) {
        var view = new ViewBox(x, y, side, side);
        Color navigationColor = navigationForeground(component);
        g.setColor(navigationColor == null ? foreground(component) : navigationColor);
        if (colorDocument == null || !IconManager.isColorfulIcons()) {
            document.render(component, g, view);
            return;
        }

        if (component == null || component.isEnabled() || !(g.getComposite() instanceof AlphaComposite)) {
            colorDocument.render(component, g, view);
            return;
        }
        // Flatten the SVG at the device resolution before fading it. Otherwise each
        // translucent layer changes the opacity where it overlaps the layer beneath it.
        var transform = g.getTransform();
        int width = Math.max(1, (int) Math.ceil(side * Math.hypot(transform.getScaleX(), transform.getShearY())));
        int height = Math.max(1, (int) Math.ceil(side * Math.hypot(transform.getShearX(), transform.getScaleY())));
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB_PRE);
        var layer = image.createGraphics();
        try {
            layer.setRenderingHints(g.getRenderingHints());
            layer.setColor(g.getColor());
            layer.scale(width / (double) side, height / (double) side);
            colorDocument.render(component, layer, new ViewBox(0, 0, side, side));
        } finally {
            layer.dispose();
        }

        var composite = (AlphaComposite) g.getComposite();
        try {
            g.setComposite(composite.derive(composite.getAlpha() * (navigationColor == null ? 0.45f : 0.68f)));
            var placement = AffineTransform.getTranslateInstance(x, y);
            placement.scale(side / (double) width, side / (double) height);
            g.drawImage(image, placement, null);
        } finally {
            g.setComposite(composite);
        }
    }

    // ImageIcon callers such as window decorations can request an image instead of painting the icon.
    @Override
    public Image getImage() {
        return new BaseMultiResolutionImage(renderImage(1), renderImage(2));
    }

    private BufferedImage renderImage(int scale) {
        var image = new BufferedImage(getIconWidth() * scale, getIconHeight() * scale, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.scale(scale, scale);
            paintIcon(null, graphics, 0, 0);
        } finally {
            graphics.dispose();
        }
        return image;
    }

    private static Color navigationForeground(Component component) {
        if (component == null) {
            return null;
        }
        String key = component.isEnabled()
                ? "AmberCommander.aquaNavigationIconForeground" : "AmberCommander.aquaNavigationDisabledIconForeground";
        Color color = UIManager.getColor(key);
        if (color == null) {
            return null;
        }
        boolean navigationButton = component instanceof JComponent && Boolean.TRUE.equals(
                ((JComponent) component).getClientProperty(IconManager.NAVIGATION_ICON_PROPERTY));
        if (!navigationButton && SwingUtilities.getAncestorOfClass(JToolBar.class, component) == null) {
            return null;
        }
        if (component.isEnabled() && component instanceof AbstractButton
                && ((AbstractButton) component).getModel().isRollover()) {
            Color rollover = UIManager.getColor("AmberCommander.iconRolloverForeground");
            if (rollover != null) {
                return rollover;
            }
        }
        return color;
    }

    private static Color foreground(Component component) {
        Color color = null;
        if (component != null) {
            if (!component.isEnabled()) {
                color = UIManager.getColor("Label.disabledForeground");
            } else if (component instanceof JMenuItem && ((JMenuItem) component).isArmed()) {
                color = UIManager.getColor("MenuItem.selectionForeground");
            } else if (component instanceof JButton && ((JButton) component).isDefaultButton()) {
                color = UIManager.getColor("Button.default.foreground");
            } else if (component instanceof AbstractButton && ((AbstractButton) component).getModel().isRollover()) {
                color = UIManager.getColor("AmberCommander.iconRolloverForeground");
            }
            if (color == null) {
                color = component.getForeground();
            }
        }
        if (color == null) {
            color = UIManager.getColor("Label.foreground");
        }
        return color == null ? Color.BLACK : color;
    }
}
