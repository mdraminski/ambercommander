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
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import static com.mucommander.ui.diskusage.DiskUsageDialog.*;
import static com.mucommander.ui.theme.UiScale.scale;

final class UsagePathBar extends JPanel {
    private final Consumer<Path> navigate;
    private final JTextField editor = new JTextField();
    private Path path;
    private Node root;
    private boolean disk, busy;
    private int width;
    private JPopupMenu popup;
    private SwingWorker<List<Path>,Void> listing;

    UsagePathBar(Consumer<Path> navigate) {
        super(new FlowLayout(FlowLayout.LEFT,0,0));
        this.navigate = navigate;
        addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) {
                if (path != null && width != getWidth() && !editing()) rebuild();
            }
        });
        addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                if (!busy && SwingUtilities.isLeftMouseButton(e)) edit();
            }
        });
        editor.addActionListener(e -> {
            try {
                String value = editor.getText();
                if (value.isBlank()) return;
                Path target = path.resolve(value).normalize();
                rebuild();
                navigate.accept(target);
            } catch (InvalidPathException invalid) {
                Toolkit.getDefaultToolkit().beep();
            }
        });
        editor.registerKeyboardAction(e -> rebuild(), KeyStroke.getKeyStroke("ESCAPE"), WHEN_FOCUSED);
        editor.addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent e) { if (editing() && !e.isTemporary()) rebuild(); }
        });
    }

    private boolean editing() { return editor.getParent() == this; }

    private void edit() {
        removeAll();
        setLayout(new BorderLayout());
        editor.setText(path.toString());
        add(editor);
        revalidate();
        repaint();
        editor.requestFocusInWindow();
        editor.selectAll();
    }

    void display(Path target, Node node, boolean allocated) {
        path = target;
        root = node;
        while (root != null && root.parent != null) root = root.parent;
        disk = allocated;
        busy = false;
        rebuild();
    }

    void busy() {
        busy = true;
        rebuild();
    }

    private JButton button(String label) {
        JButton b = new JButton();
        b.putClientProperty("html.disable", true);
        b.setText(label);
        b.setForeground(getForeground());
        b.setBorder(BorderFactory.createEmptyBorder(scale(4),scale(5),scale(4),scale(5)));
        b.setContentAreaFilled(false);
        b.setEnabled(!busy);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    private void rebuild() {
        if (listing != null) listing.cancel(true);
        if (popup != null) popup.setVisible(false);
        width = getWidth();
        removeAll();
        setLayout(new FlowLayout(FlowLayout.LEFT,0,0));
        JButton start = button("");
        start.setIcon(IconManager.getSvgIcon(IconManager.STATUS_BAR_ICON_SET,"disk.svg",16));
        start.addActionListener(e -> edit());
        add(start);
        int room = width - start.getPreferredSize().width - scale(32);
        List<Path> hidden = new ArrayList<>();
        JButton more = button("…");
        for (Path p = path; p != null; p = p.getParent()) {
            Path target = p;
            JButton name = button(p.getFileName() == null ? p.toString() : p.getFileName().toString());
            name.addActionListener(e -> navigate.accept(target));
            name.setToolTipText(p.toString());
            JButton arrow = button(p.equals(path) ? "▾" : "›");
            arrow.addActionListener(e -> children(arrow,target));
            int reserve = p.getParent() == null ? 0 : more.getPreferredSize().width;
            int available = room - reserve - arrow.getPreferredSize().width;
            if (!p.equals(path) && (!hidden.isEmpty() || name.getPreferredSize().width > available)) {
                if (p.getParent() == null && name.getPreferredSize().width + arrow.getPreferredSize().width
                        + more.getPreferredSize().width <= room) {
                    add(name,1);
                    add(arrow,2);
                    break;
                }
                hidden.add(0,p);
                continue;
            }
            if (name.getPreferredSize().width > available)
                name.setPreferredSize(new Dimension(Math.max(1,available),name.getPreferredSize().height));
            room -= name.getPreferredSize().width + arrow.getPreferredSize().width;
            add(arrow,1);
            add(name,1);
        }
        if (!hidden.isEmpty()) {
            more.addActionListener(e -> choices(more,hidden,null));
            add(more,hidden.get(0).getParent() == null ? 1 : 3);
        }
        revalidate();
        repaint();
    }

    @Override public void removeNotify() {
        if (listing != null) listing.cancel(true);
        if (popup != null) popup.setVisible(false);
        super.removeNotify();
    }

    private void children(JButton anchor, Path parent) {
        Node known = root == null ? null : root.findFolder(parent);
        if (known != null) {
            List<Node> folders = known.largestFolders(disk,Integer.MAX_VALUE);
            List<Path> paths = new ArrayList<>(folders.size());
            for (Node folder : folders) paths.add(parent.resolve(folder.name));
            choices(anchor,paths,folders);
            return;
        }
        // Outside the scanned tree list only immediate directories, off the EDT.
        if (listing != null) listing.cancel(true);
        JPopupMenu loading = new JPopupMenu();
        popup = loading;
        loading.add(text("scanning")).setEnabled(false);
        loading.show(anchor,0,anchor.getHeight());
        listing = new SwingWorker<>() {
            @Override protected List<Path> doInBackground() throws Exception {
                List<Path> paths = new ArrayList<>();
                try (DirectoryStream<Path> entries = Files.newDirectoryStream(parent)) {
                    for (Path entry : entries) {
                        if (isCancelled()) break;
                        if (Files.isDirectory(entry, LinkOption.NOFOLLOW_LINKS)) paths.add(entry);
                    }
                }
                paths.sort(java.util.Comparator.comparing(Path::toString,String.CASE_INSENSITIVE_ORDER));
                return paths;
            }
            @Override protected void done() {
                if (isCancelled() || !loading.isShowing()) return;
                try {
                    List<Path> paths = get();
                    loading.setVisible(false);
                    choices(anchor,paths,null);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                } catch (java.util.concurrent.ExecutionException failure) {
                    ((JMenuItem)loading.getComponent(0)).setText(text("error"));
                    loading.pack();
                }
            }
        };
        listing.execute();
    }

    private void choices(JButton anchor, List<Path> paths, List<Node> folders) {
        JPopupMenu menu = new JPopupMenu();
        popup = menu;
        if (paths.isEmpty()) menu.add(text("no_folders")).setEnabled(false);
        else {
            JList<Path> rows = new JList<>(paths.toArray(Path[]::new));
            rows.setVisibleRowCount(Math.min(12,paths.size()));
            rows.setFixedCellWidth(Math.min(scale(320), Math.max(scale(200),getWidth()-scale(20))));
            rows.setFixedCellHeight(Math.max(scale(25),rows.getFontMetrics(rows.getFont()).getHeight()+6));
            rows.setBackground(getBackground());
            rows.setForeground(getForeground());
            rows.setSelectionBackground(SunburstPanel.color(0));
            rows.setSelectionForeground(Color.BLACK);
            rows.setCellRenderer((list,p,index,selected,focus) -> {
                JPanel row = new JPanel(new BorderLayout(scale(8),0));
                row.setBorder(BorderFactory.createEmptyBorder(0,6,0,8));
                row.setBackground(selected ? list.getSelectionBackground() : list.getBackground());
                Color ink = selected ? list.getSelectionForeground() : list.getForeground();
                JLabel label = new JLabel();
                label.putClientProperty("html.disable",true);
                label.setText(p.getFileName()==null ? p.toString() : p.getFileName().toString());
                label.setIcon(IconManager.getSvgIcon(IconManager.FILE_ICON_SET,"folder.svg",16));
                label.setForeground(ink);
                row.add(label);
                if (folders != null) {
                    JLabel size = new JLabel(sizeText(folders.get(index).size(disk)));
                    size.setForeground(ink);
                    row.add(size,BorderLayout.EAST);
                }
                return row;
            });
            Runnable choose = () -> {
                Path selected = rows.getSelectedValue();
                menu.setVisible(false);
                if (selected != null) navigate.accept(selected);
            };
            MouseAdapter mouse = new MouseAdapter() {
                @Override public void mouseMoved(MouseEvent e) { rows.setSelectedIndex(rows.locationToIndex(e.getPoint())); }
                @Override public void mouseClicked(MouseEvent e) { if (SwingUtilities.isLeftMouseButton(e)) choose.run(); }
            };
            rows.addMouseListener(mouse);
            rows.addMouseMotionListener(mouse);
            rows.registerKeyboardAction(e -> choose.run(), KeyStroke.getKeyStroke("ENTER"), WHEN_FOCUSED);
            rows.setSelectedIndex(0);
            menu.add(new JScrollPane(rows));
            SwingUtilities.invokeLater(rows::requestFocusInWindow);
        }
        menu.show(anchor,0,anchor.getHeight());
    }
}
