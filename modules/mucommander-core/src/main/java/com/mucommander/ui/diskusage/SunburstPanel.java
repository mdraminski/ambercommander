/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.diskusage;

import com.mucommander.ui.diskusage.DiskUsageScanner.Node;
import com.mucommander.ui.icon.IconManager;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import static com.mucommander.ui.diskusage.DiskUsageDialog.*;

final class SunburstPanel extends JPanel {
    private static final double[] RADII = {.30, .51, .68, .82, .93, 1};
    private static final int[] COLORS = {0xffb338, 0x499afa, 0x29bdaa, 0xa581ef, 0xf4725e,
            0xe276a8, 0x8bc954, 0x94a4b9};
    private final List<Sector> sectors = new ArrayList<>();
    private final Icon folder = IconManager.getSvgIcon(IconManager.FILE_ICON_SET, "folder.svg", 22);
    private Node root, selected, hovered;
    private UsageCard card;
    private Point pointer;
    private final Timer delay = new Timer(350, e -> showCard());

    private void clearHover() {
        delay.stop();
        if (card != null && card.getParent() != null) {
            Container layer = card.getParent();
            Rectangle bounds = card.getBounds();
            layer.remove(card);
            layer.repaint(bounds.x,bounds.y,bounds.width,bounds.height);
        }
        card = null;
        if (hovered != null) repaint();
        hovered = null;
    }

    private Color branchColor(Node node) {
        while (node.parent != root) node = node.parent;
        return color(root.entries(disk).indexOf(node));
    }

    private void showCard() {
        if (hovered == null || !isShowing()) return;
        UsageCard info = new UsageCard(this, hovered, root, disk, branchColor(hovered));
        Dimension size = info.getPreferredSize();
        // A native macOS popup can be translucent even with an opaque Swing panel.
        JLayeredPane layer = getRootPane().getLayeredPane();
        Point at = new Point(pointer);
        SwingUtilities.convertPointFromScreen(at,layer);
        int x = at.x + 16, y = at.y + 16;
        if (x + size.width > layer.getWidth()) x = at.x - size.width - 16;
        if (y + size.height > layer.getHeight()) y = at.y - size.height - 16;
        card = info;
        card.setBounds(Math.max(0,x),Math.max(0,y),size.width,size.height);
        layer.add(card,JLayeredPane.POPUP_LAYER);
        card.revalidate();
        card.repaint();
    }

    private static boolean ancestor(Node a, Node b) {
        for (; b != null; b = b.parent) if (a == b) return true;
        return false;
    }

    private boolean disk;
    private double radius;
    private long transitionStart;
    private boolean descending;
    private final Timer transition = new Timer(16, e -> repaint());

    static Color color(int index) {
        return new Color(COLORS[index % COLORS.length]);
    }

    private static final class Sector {
        final Node node;
        final Shape shape;
        Sector(Node node, Shape shape) {
            this.node = node;
            this.shape = shape;
        }
    }

    SunburstPanel(Consumer<Node> activate, BiConsumer<MouseEvent, Node> menu) {
        delay.setRepeats(false);
        MouseAdapter mouse = new MouseAdapter() {
            private void popup(MouseEvent e) {
                if (!e.isPopupTrigger()) return;
                Node n = hit(e);
                // The center is a navigation control, not a deletion target.
                if (n != null && n != root.parent) menu.accept(e, n);
            }

            @Override public void mousePressed(MouseEvent e) { clearHover(); popup(e); }
            @Override public void mouseExited(MouseEvent e) { clearHover(); }
            @Override public void mouseReleased(MouseEvent e) { popup(e); }

            @Override public void mouseMoved(MouseEvent e) {
                Node n = hit(e);
                setCursor(Cursor.getPredefinedCursor(n == null ? Cursor.DEFAULT_CURSOR : Cursor.HAND_CURSOR));
                if (root != null && n == root.parent) n = null;
                pointer = e.getLocationOnScreen();
                if (hovered == n) {
                    if (card != null && card.getBounds().contains(SwingUtilities.convertPoint(
                            SunburstPanel.this,e.getPoint(),card.getParent()))) {
                        clearHover();
                    } else return;
                }
                clearHover();
                hovered = n;
                if (n != null) {
                    delay.restart();
                    repaint();
                }
            }

            @Override public void mouseClicked(MouseEvent e) {
                Node n = hit(e);
                if (SwingUtilities.isLeftMouseButton(e) && !e.isControlDown() && n != null) activate.accept(n);
            }
        };
        addMouseMotionListener(mouse);
        addMouseListener(mouse);
    }

    private Node hit(MouseEvent e) {
        if (transition.isRunning()) return null;
        double x = e.getX() - getWidth()/2, y = e.getY() - getHeight()/2;
        if (root != null && Math.hypot(x, y) < radius * RADII[0]) return root.parent;
        for (Sector s : sectors) if (s.shape.contains(x, y)) return s.node;
        return null;
    }

    void display(Node root, Node selected, boolean disk) {
        clearHover();
        if (root == null) transition.stop();
        if (this.root != null && root != null && this.root != root && isShowing()) {
            descending = false;
            for (Node n = root.parent; n != null; n = n.parent) {
                if (n == this.root) descending = true;
            }
            transitionStart = System.nanoTime();
            transition.restart();
        }
        this.disk = disk;
        this.root = root;
        this.selected = selected;
        sectors.clear();
        repaint();
    }

    @Override public void removeNotify() {
        clearHover();
        transition.stop();
        super.removeNotify();
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        sectors.clear();
        if (root == null) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.translate(getWidth()/2, getHeight()/2);
            radius = Math.max(0, Math.min(getWidth(), getHeight())/2.0 - 10);
            if (transition.isRunning()) {
                double t = Math.min(1, (System.nanoTime() - transitionStart) / 180_000_000.0);
                if (t >= 1) transition.stop();
                double zoom = 1 + (descending ? -.12 : .08) * (1-t) * (1-t);
                g.scale(zoom, zoom);
                g.setComposite(AlphaComposite.SrcOver.derive((float)(.45 + .55*t)));
            }
            draw(g, root, 0, 360, 0, null);
            int half = (int)(radius * RADII[0]);
            int line = g.getFontMetrics().getHeight();
            if (half > 3 * line) folder.paintIcon(this, g, -folder.getIconWidth()/2, -2*line-folder.getIconHeight()/2);
            g.setColor(getForeground());
            if (half > line * 1.6) center(g, root.label(), -line/3, half);
            g.setFont(getFont().deriveFont(Font.BOLD, Math.min(getFont().getSize2D()*1.8f, (float)half/3)));
            center(g, sizeText(root.size(disk)), half > line * 1.6 ? line : line/4, half);
            g.setFont(getFont());
            if (half > 2.7*line) center(g, text(disk ? "disk" : "size"), 2*line, half);
        } finally {
            g.dispose();
        }
    }

    private void center(Graphics2D g, String s, int baseline, int half) {
        FontMetrics fm = g.getFontMetrics();
        if (fm.stringWidth(s) > half*1.72) {
            int end = Math.min(60, s.length());
            while (end > 0 && fm.stringWidth(s.substring(0,end)+"…") > half*1.72) end--;
            s = s.substring(0,end)+"…";
        }
        g.drawString(s, -fm.stringWidth(s)/2, baseline);
    }

    private void draw(Graphics2D g, Node parent, double start, double span, int level, Color base) {
        if (level >= RADII.length-1 || !parent.folder()) return;
        double inner = radius * RADII[level], outer = radius * RADII[level+1];
        int i = 0;
        long remaining = parent.size(disk);
        for (Node node : parent.entries(disk)) {
            double sweep = span * node.fraction(disk);
            if (remaining <= 0) break;
            // Keep the entire tail of small entries visible, even for thousands of equal files.
            boolean group = Math.toRadians(sweep)*outer < 4;
            if (group) sweep = span * ((double) remaining / parent.size(disk));
            Path2D shape = new Path2D.Double(Path2D.WIND_EVEN_ODD);
            shape.append(new Arc2D.Double(-outer,-outer,2*outer,2*outer,90-start,-sweep,Arc2D.OPEN),false);
            shape.append(new Arc2D.Double(-inner,-inner,2*inner,2*inner,90-start-sweep,sweep,Arc2D.OPEN),true);
            shape.closePath();
            if (!group) sectors.add(new Sector(node, shape));
            Color fill = level == 0 ? color(group ? 7 : i) : base;
            g.setColor(fill);
            g.fill(shape);
            if (level > 0) {
                int shade = getBackground().getRed() < 128 ? 0 : 255;
                g.setColor(new Color(shade, shade, shade, level * 9 + i % 3 * 13));
                g.fill(shape);
            }
            boolean dim = false;
            if (hovered != null) {
                if (ancestor(hovered, group ? parent : node)) {
                    g.setColor(new Color(255,255,255,36));
                    g.fill(shape);
                } else if (group || !ancestor(node,hovered)) {
                    dim = true;
                    Color bg = getBackground();
                    g.setColor(new Color(bg.getRed(),bg.getGreen(),bg.getBlue(),104));
                    g.fill(shape);
                }
            }
            boolean active = !group && node == (hovered == null ? selected : hovered);
            g.setStroke(new BasicStroke(active ? 2.6f : 1.35f));
            g.setColor(active ? getForeground() : getBackground());
            g.draw(shape);
            label(g, group ? text("other") : node.label(), group ? remaining : node.size(disk),
                    start, sweep, inner, outer, level, dim && getBackground().getRed() < 128 ? fill.darker() : fill);
            if (group) break;
            remaining -= node.size(disk);
            draw(g, node, start, sweep, level+1, fill);
            start += sweep;
            i++;
        }
    }

    // Fit a tangent rectangle between the two circles and both radial edges.
    static int labelWidth(double inner, double outer, double span, int height) {
        if (outer - inner < height + 4) return 0;
        double near = (inner + outer - height) / 2;
        double far = near + height;
        double radial = Math.sqrt(Math.max(0, (outer - 2) * (outer - 2) - far * far));
        double angular = near * Math.tan(Math.toRadians(Math.min(179, span) / 2));
        return Math.max(0, (int)(2 * Math.min(radial, angular)) - 8);
    }

    private void label(Graphics2D g, String name, long size, double start, double span,
                       double inner, double outer, int level, Color fill) {
        if (Math.toRadians(span) * outer < 26 || outer - inner < 12) return;
        Font font = getFont().deriveFont(level == 0 ? Font.BOLD : Font.PLAIN,
                getFont().getSize2D() * (level == 0 ? 1f : .89f));
        FontMetrics fm = g.getFontMetrics(font);
        int line = fm.getHeight();
        int width = labelWidth(inner, outer, span, line);
        if (width < fm.stringWidth("…") * 2) return;
        String sizeLabel = sizeText(size);
        int twoLines = labelWidth(inner, outer, span, 2 * line);
        boolean detail = twoLines >= Math.max(fm.stringWidth(sizeLabel), Math.min(width, fm.stringWidth(name)));
        if (detail) width = twoLines;
        String title = SwingUtilities.layoutCompoundLabel(fm, name, null,
                SwingConstants.CENTER, SwingConstants.CENTER, SwingConstants.CENTER, SwingConstants.CENTER,
                new Rectangle(width, line), new Rectangle(), new Rectangle(), 0);
        if (title.endsWith("...") && title.length() < 6) {
            if (fm.stringWidth(sizeLabel) > width) return;
            title = sizeLabel;
            detail = false;
        }
        double middle = Math.toRadians(start + span/2);
        Graphics2D text = (Graphics2D)g.create();
        try {
            text.rotate(middle);
            text.translate(0, -(inner + outer) / 2);
            if (Math.cos(middle) < 0) text.rotate(Math.PI);
            text.setFont(font);
            int shade = getBackground().getRed() < 128 ? level : 0;
            int brightness = (fill.getRed()*3 + fill.getGreen()*6 + fill.getBlue()) / 10;
            text.setColor(brightness - 6*shade < 126 ? Color.WHITE : new Color(0x101A28));
            int baseline = (fm.getAscent() - fm.getDescent() - (detail ? line : 0)) / 2;
            text.drawString(title, -fm.stringWidth(title)/2, baseline);
            if (detail) text.drawString(sizeLabel, -fm.stringWidth(sizeLabel)/2, baseline + line);
        } finally {
            text.dispose();
        }
    }
}
