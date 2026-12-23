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
import java.util.function.Consumer;
import static com.mucommander.ui.diskusage.DiskUsageDialog.*;

final class SunburstPanel extends JPanel {
    private static final double[] RADII = {.30, .51, .68, .82, .93, 1};
    private static final int[] COLORS = {0xffb338, 0x499afa, 0x29bdaa, 0xa581ef, 0xf4725e,
            0xe276a8, 0x8bc954, 0x94a4b9};
    private final List<Sector> sectors = new ArrayList<>();
    private final Icon folder = IconManager.getSvgIcon(IconManager.FILE_ICON_SET, "folder.svg", 22);
    private Node root, selected;
    private double radius;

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

    SunburstPanel(Consumer<Node> activate) {
        MouseAdapter mouse = new MouseAdapter() {
            @Override public void mouseMoved(MouseEvent e) {
                Node n = hit(e);
                setCursor(Cursor.getPredefinedCursor(n == null ? Cursor.DEFAULT_CURSOR : Cursor.HAND_CURSOR));
                setToolTipText(n == null ? null : n.label() + "  ·  " + sizeText(n.bytes));
            }

            @Override public void mouseClicked(MouseEvent e) {
                Node n = hit(e);
                if (SwingUtilities.isLeftMouseButton(e) && n != null) activate.accept(n);
            }
        };
        addMouseMotionListener(mouse);
        addMouseListener(mouse);
    }

    private Node hit(MouseEvent e) {
        double x = e.getX() - getWidth()/2, y = e.getY() - getHeight()/2;
        if (root != null && Math.hypot(x, y) < radius * RADII[0]) return root.parent;
        for (Sector s : sectors) if (s.shape.contains(x, y)) return s.node;
        return null;
    }

    void display(Node root, Node selected) {
        this.root = root;
        this.selected = selected;
        sectors.clear();
        repaint();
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
            draw(g, root, 0, 360, 0, null);
            int half = (int)(radius * RADII[0]);
            int line = g.getFontMetrics().getHeight();
            if (half > 3 * line) folder.paintIcon(this, g, -folder.getIconWidth()/2, -2*line-folder.getIconHeight()/2);
            g.setColor(getForeground());
            if (half > line * 1.6) center(g, root.label(), -line/3, half);
            g.setFont(getFont().deriveFont(Font.BOLD, Math.min(getFont().getSize2D()*1.8f, (float)half/3)));
            center(g, sizeText(root.bytes), half > line * 1.6 ? line : line/4, half);
            g.setFont(getFont());
            if (half > 2.7*line) center(g, text("size"), 2*line, half);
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
        long remaining = parent.bytes;
        for (Node node : parent.children) {
            double sweep = span * node.fraction();
            if (remaining <= 0) break;
            // Keep the entire tail of small entries visible, even for thousands of equal files.
            boolean group = Math.toRadians(sweep)*outer < 4;
            if (group) sweep = span * ((double) remaining / parent.bytes);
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
            g.setStroke(new BasicStroke(!group && node == selected ? 2.6f : 1.35f));
            g.setColor(!group && node == selected ? getForeground() : getBackground());
            g.draw(shape);
            if (level == 0) label(g, group ? text("other") : node.label(), start, sweep, (outer+inner)*.5);
            if (group) break;
            remaining -= node.bytes;
            draw(g, node, start, sweep, level+1, fill);
            start += sweep;
            i++;
        }
    }

    private void label(Graphics2D g, String name, double start, double span, double r) {
        FontMetrics fm = g.getFontMetrics();
        int width = fm.stringWidth(name);
        if (width > r * .98 || width+14 > r*Math.toRadians(span) || r < fm.getHeight()*2.8) return;
        double middle = Math.toRadians(start + span/2);
        AffineTransform saved = g.getTransform();
        g.rotate(middle);
        g.translate(0,-r);
        if (Math.cos(middle)<0) g.rotate(Math.PI);
        g.setColor(new Color(0x172233));
        g.drawString(name, -width/2, fm.getAscent()/3);
        g.setTransform(saved);
    }
}
