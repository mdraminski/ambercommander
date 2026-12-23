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
import static com.mucommander.ui.diskusage.DiskUsageDialog.*;
import static com.mucommander.ui.theme.UiScale.scale;

/** Read-only snapshot of a sector. No file system access on hover. */
final class UsageCard extends JPanel {
    private final Color accent;
    private final int width = scale(290);

    UsageCard(JComponent chart, Node node, Node root, boolean disk, Color accent) {
        this.accent = accent;
        setLayout(new BoxLayout(this,BoxLayout.Y_AXIS));
        boolean dark = chart.getBackground().getRed() < 128;
        setForeground(chart.getForeground());
        setBackground(new Color(dark ? 0x292e36 : 0xffffff));
        setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(
                new Color(dark ? 0x596371 : 0xbec6d0)),BorderFactory.createEmptyBorder(
                scale(10),scale(13),scale(10),scale(13))));
        JLabel title = label("",true);
        if (node.folder()) title.setIcon(IconManager.getSvgIcon(IconManager.FILE_ICON_SET,"folder.svg",16));
        title.setText(fit(title,node.label(),width-scale(23)));
        add(row(title,null));
        long total = node.size(disk);
        double share = root.size(disk)==0 ? 0 : 100d*total/root.size(disk);
        add(row(label(sizeText(total),true),label(String.format("%.1f%%",share),true)));
        if (!node.folder()) return;
        add(row(label(counts(node.files,node.folders),false),null));
        if (node.folders == 0) return;
        add(Box.createVerticalStrut(scale(5)));
        JSeparator line = new JSeparator();
        line.setMaximumSize(new Dimension(width,2));
        add(line);
        add(row(label(text("largest"),true),null));
        long remaining = total;
        for (Node folder : node.largestFolders(disk,5)) {
            long bytes = folder.size(disk);
            remaining -= bytes;
            add(entry(folder.name,bytes,total));
        }
        if (remaining > 0) add(entry(text("other"),remaining,total));
    }

    @Override public boolean contains(int x, int y) { return false; }

    private JLabel label(String value, boolean bold) {
        JLabel label = new JLabel();
        label.putClientProperty("html.disable",true);
        label.setText(value);
        label.setForeground(getForeground());
        label.setFont(label.getFont().deriveFont(bold ? Font.BOLD : Font.PLAIN));
        return label;
    }

    private JPanel row(JLabel left, JComponent right) {
        JPanel panel = new JPanel(new BorderLayout(scale(4),0));
        panel.setOpaque(false);
        panel.add(left);
        if (right != null) panel.add(right,BorderLayout.EAST);
        Dimension size = new Dimension(width,panel.getPreferredSize().height+scale(5));
        panel.setPreferredSize(size);
        panel.setMaximumSize(size);
        return panel;
    }

    private JPanel entry(String name, long bytes, long total) {
        JLabel value = label(sizeText(bytes),false);
        int column = Math.max(scale(70),value.getPreferredSize().width);
        JLabel bar = new JLabel();
        bar.setIcon(new Icon() {
            public int getIconWidth() { return scale(70); }
            public int getIconHeight() { return scale(6); }
            public void paintIcon(Component c, Graphics g, int x, int y) {
                int w = getIconWidth(), h = getIconHeight();
                g.setColor(new Color(128,138,150,60));
                g.fillRoundRect(x,y,w,h,h,h);
                g.setColor(accent);
                if (bytes > 0) g.fillRoundRect(x,y,Math.max(1,(int)Math.round(w*(double)bytes/total)),h,h,h);
            }
        });
        value.setPreferredSize(new Dimension(column,value.getPreferredSize().height));
        value.setHorizontalAlignment(SwingConstants.RIGHT);
        JPanel amounts = new JPanel(new BorderLayout(scale(4),0));
        amounts.setOpaque(false);
        amounts.add(bar,BorderLayout.WEST);
        amounts.add(value,BorderLayout.EAST);
        JLabel title = label("",false);
        title.setText(fit(title,name,width-amounts.getPreferredSize().width-scale(5)));
        return row(title,amounts);
    }

    private static String fit(JLabel label,String name,int width) {
        FontMetrics fm = label.getFontMetrics(label.getFont());
        if (fm.stringWidth(name)<=width) return name;
        for (int n=name.codePointCount(0,name.length())-1; n>0; n--) {
            String shortened = name.substring(0,name.offsetByCodePoints(0,(n+1)/2))+"…"
                    +name.substring(name.offsetByCodePoints(name.length(),-n/2));
            if (fm.stringWidth(shortened)<=width) return shortened;
        }
        return "…";
    }
}
