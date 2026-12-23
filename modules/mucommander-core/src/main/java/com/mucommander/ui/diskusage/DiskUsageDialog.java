/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.diskusage;

import com.mucommander.commons.file.AbstractFile;
import com.mucommander.job.impl.PropertiesJob;
import com.mucommander.text.SizeFormat;
import com.mucommander.translator.Translator;
import com.mucommander.ui.dialog.AquaDialogControls;
import com.mucommander.ui.diskusage.DiskUsageScanner.Node;
import com.mucommander.ui.icon.IconManager;
import com.mucommander.ui.main.MainFrame;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ExecutionException;
import static com.mucommander.ui.theme.UiScale.scale;

public final class DiskUsageDialog extends JDialog {
    private final MainFrame frame;
    private final Path path;
    private final Deque<Node> previous = new ArrayDeque<>(), next = new ArrayDeque<>();
    private final SunburstPanel chart = new SunburstPanel(this::activate);
    private final JList<Node> list = new JList<>();
    private final JLabel total = heading(), name = heading(), amount = heading();
    private final JLabel counts = new JLabel(), percent = new JLabel(), elapsed = new JLabel();
    private final JLabel status = new JLabel(), summary = new JLabel();
    private final JPanel crumbs = new JPanel(new FlowLayout(FlowLayout.LEADING, 2, 0));
    private final JProgressBar share = new JProgressBar(0,1000) {
        @Override protected void paintComponent(Graphics g) {
            g.setColor(divider);
            g.fillRoundRect(0,0,getWidth(),getHeight(),8,8);
            int i = list.getSelectedIndex();
            if (i >= 0) {
                g.setColor(SunburstPanel.color(i));
                g.fillRoundRect(0,0,(int)Math.round(getWidth()*getPercentComplete()),getHeight(),8,8);
            }
        }
    };
    private final JButton back = nav("GoBack", () -> history(previous,next));
    private final JButton forward = nav("GoForward", () -> history(next,previous));
    private final JButton up = nav("GoToParent", this::up);
    private final JButton refresh = nav("Refresh", this::scan);
    private final JButton open = new JButton(text("open")), analyze = new JButton(text("analyze"));
    private final JButton stop = new JButton(text("stop"));
    private final Timer timer = new Timer(200, e -> progress());
    private ScanWorker worker;
    private long started;
    private Node current;
    private final boolean dark = getContentPane().getBackground().getRed() < 128;
    private final Color background = new Color(dark ? 0x22262c : 0xf2f4f7);
    private final Color divider = new Color(dark ? 0x424850 : 0xd4dae1);

    static String text(String key) { return Translator.get("disk_usage." + key); }

    static String sizeText(long bytes) {
        return SizeFormat.format(bytes, SizeFormat.DIGITS_MEDIUM | SizeFormat.UNIT_SHORT | SizeFormat.INCLUDE_SPACE);
    }

    public static void open(MainFrame frame, AbstractFile directory) {
        Path path = PropertiesJob.localPath(directory);
        if (path == null || directory.isSymlink()) {
            JOptionPane.showMessageDialog(frame.getJFrame(), text("local"));
            return;
        }
        new DiskUsageDialog(frame, path).setVisible(true);
    }

    private DiskUsageDialog(MainFrame frame, Path path) {
        super(frame.getJFrame(), Translator.get("DiskUsageAnalyzer.label"), false);
        this.frame = frame;
        this.path = path;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getContentPane().setBackground(background);
        chart.setBackground(new Color(dark ? 0x1b1e23 : 0xffffff));
        chart.setForeground(total.getForeground());
        add(toolbar(), BorderLayout.NORTH);
        add(chart, BorderLayout.CENTER);
        add(sidebar(), BorderLayout.EAST);
        add(footer(), BorderLayout.SOUTH);

        getRootPane().registerKeyboardAction(e -> dispose(),KeyStroke.getKeyStroke("ESCAPE"),JComponent.WHEN_IN_FOCUSED_WINDOW);
        getRootPane().registerKeyboardAction(e -> up(),KeyStroke.getKeyStroke("BACK_SPACE"),JComponent.WHEN_IN_FOCUSED_WINDOW);
        GraphicsConfiguration gc = frame.getJFrame().getGraphicsConfiguration();
        Rectangle bounds = gc.getBounds();
        Insets margins = Toolkit.getDefaultToolkit().getScreenInsets(gc);
        int width = bounds.width - margins.left - margins.right;
        int height = bounds.height - margins.top - margins.bottom;
        setMinimumSize(new Dimension(Math.min(width,scale(740)),Math.min(height,scale(480))));
        setSize(Math.min(width,scale(1024)),Math.min(height,scale(710)));
        setLocationRelativeTo(frame.getJFrame());
        scan();
    }

    private static JLabel heading() {
        JLabel label = new JLabel();
        label.setFont(label.getFont().deriveFont(Font.BOLD,label.getFont().getSize2D()*1.2f));
        return label;
    }

    private static JPanel panel(LayoutManager layout) {
        JPanel p = new JPanel(layout);
        p.setOpaque(false);
        return p;
    }

    private static JPanel row(Component left, Component right) {
        JPanel p = panel(new BorderLayout(scale(8),0));
        p.add(left);
        p.add(right,BorderLayout.EAST);
        return p;
    }

    private static JButton nav(String action,Runnable run) {
        JButton b = new JButton(IconManager.getSvgIcon(IconManager.ACTION_ICON_SET,action+".svg",scale(19)));
        b.setToolTipText(Translator.get(action+".label"));
        b.addActionListener(e -> run.run());
        b.setBorder(new EmptyBorder(4,6,4,6));
        b.setContentAreaFilled(false);
        return b;
    }

    private JPanel toolbar() {
        JPanel actions = panel(new FlowLayout(FlowLayout.LEADING,2,0));
        for (JButton b : new JButton[]{back,forward,up,refresh}) actions.add(b);
        JPanel bar = panel(new BorderLayout(scale(12),0));
        bar.setBorder(new EmptyBorder(9,10,9,16));
        bar.add(actions, BorderLayout.WEST);
        JScrollPane trail = new JScrollPane(crumbs, JScrollPane.VERTICAL_SCROLLBAR_NEVER,JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        trail.setBorder(BorderFactory.createLineBorder(divider));
        trail.getViewport().setBackground(chart.getBackground());
        bar.add(trail);
        bar.add(new JLabel(text("size")),BorderLayout.EAST);
        return bar;
    }

    private JPanel sidebar() {
        JPanel side = panel(new BorderLayout(0,scale(10)));
        side.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0,1,0,0,divider),
                new EmptyBorder(scale(18),scale(15),scale(16),scale(15))));
        JLabel title = heading();
        title.setText(text("breakdown"));
        JPanel header = panel(new GridLayout(2,1,0,scale(10)));
        header.add(row(title,total));
        header.add(new EntryRow(null,-1,false));
        side.add(header,BorderLayout.NORTH);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setFixedCellHeight(scale(40));
        list.setFixedCellWidth(scale(310));
        list.setBackground(background);
        list.setCellRenderer((l,n,i,s,f) -> new EntryRow(n,i,s));
        list.addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) details(); });
        list.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int i = list.locationToIndex(e.getPoint());
                if (SwingUtilities.isLeftMouseButton(e) && i >= 0 && list.getCellBounds(i,i).contains(e.getPoint())
                        && (e.getClickCount()==2 || e.getX() >= list.getWidth()-scale(24))) enterSelected();
            }
        });
        list.registerKeyboardAction(e -> enterSelected(),KeyStroke.getKeyStroke("ENTER"),JComponent.WHEN_FOCUSED);
        JScrollPane scroll = new JScrollPane(list,JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        side.add(scroll);
        JPanel detail = panel(new GridLayout(2,1,0,scale(8)));
        name.putClientProperty("html.disable",Boolean.TRUE);
        detail.add(row(name,amount));
        detail.add(row(counts,percent));
        JPanel buttons = panel(new GridLayout(1,2,scale(8),0));
        buttons.add(open);
        buttons.add(analyze);
        analyze.addActionListener(e -> enterSelected());
        open.addActionListener(e -> {
            Node n = list.getSelectedValue();
            if (n != null && n.folder()) {
                frame.getActivePanel().tryChangeCurrentFolder(n.path().toString());
                dispose();
            }
        });
        JPanel bottom = panel(new BorderLayout(0,scale(12)));
        bottom.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1,0,0,0,divider),
                new EmptyBorder(scale(14),0,0,0)));
        bottom.add(detail,BorderLayout.NORTH);
        share.setBorder(null);
        share.setPreferredSize(new Dimension(0,scale(8)));
        bottom.add(share);
        bottom.add(buttons,BorderLayout.SOUTH);
        side.add(bottom,BorderLayout.SOUTH);
        side.setPreferredSize(new Dimension(Math.max(scale(378),buttons.getPreferredSize().width+scale(32)),0));
        AquaDialogControls.installOn(buttons);
        return side;
    }

    private final class EntryRow extends JPanel {
        EntryRow(Node n, int index, boolean selected) {
            super(new BorderLayout(scale(5),0));
            setBackground(selected ? new Color(dark ? 0x54412b : 0xffe6b9) : background);
            setBorder(new EmptyBorder(0,scale(8),0,scale(5)));
            JLabel label = new JLabel(n == null ? text("name") : n.name);
            label.putClientProperty("html.disable",Boolean.TRUE);
            if (n != null) {
                JLabel marker = new JLabel("■");
                marker.setFont(marker.getFont().deriveFont((float)scale(20)));
                marker.setForeground(SunburstPanel.color(index));
                add(marker,BorderLayout.WEST);
                setToolTipText(n.name);
            }
            add(label);
            JPanel values = panel(new BorderLayout(scale(4),0));
            JLabel ratio = new JLabel(n == null ? text("share") : percentage(n),SwingConstants.RIGHT);
            ratio.setPreferredSize(new Dimension(scale(58),scale(22)));
            values.add(ratio,BorderLayout.WEST);
            JLabel size = new JLabel(n == null ? text("bytes")+" ↓" : sizeText(n.bytes),SwingConstants.RIGHT);
            size.setPreferredSize(new Dimension(scale(82),scale(22)));
            values.add(size);
            values.add(new JLabel(n != null && n.folder() ? " ›" : "   "),BorderLayout.EAST);
            add(values,BorderLayout.EAST);
        }
    }

    private JPanel footer() {
        JPanel right = panel(new FlowLayout(FlowLayout.TRAILING,scale(10),5));
        elapsed.setIcon(IconManager.getSvgIcon(IconManager.STATUS_BAR_ICON_SET,"clock.svg",16));
        right.add(elapsed);
        stop.addActionListener(e -> { if (worker != null) worker.cancel(true); });
        right.add(stop);
        JButton close = new JButton(Translator.get("close"));
        close.addActionListener(e -> dispose());
        right.add(close);
        JPanel left = panel(new BorderLayout(scale(16),0));
        left.setBorder(new EmptyBorder(0,scale(16),0,0));
        left.add(status,BorderLayout.WEST);
        left.add(summary);
        JPanel footer = row(left,right);
        footer.setBorder(BorderFactory.createMatteBorder(1,0,0,0,divider));
        AquaDialogControls.installOn(right);
        return footer;
    }

    private static String counts(long files,long folders) {
        return String.format("%,d %s  ·  %,d %s",files,text("files"),folders,text("folders"));
    }

    private static String percentage(Node n) {
        return String.format("%.1f%%",100*n.fraction());
    }

    private void details() {
        Node n = list.getSelectedValue();
        chart.display(current,n);
        boolean folder = n != null && n.folder();
        analyze.setEnabled(folder);
        open.setEnabled(folder);
        name.setIcon(folder ? IconManager.getSvgIcon(IconManager.FILE_ICON_SET,"folder.svg",scale(22)) : null);
        name.setText(n == null ? "" : n.name);
        name.setToolTipText(n == null ? null : n.name);
        amount.setText(n == null ? "" : sizeText(n.bytes));
        counts.setText(folder ? counts(n.files,n.folders) : "");
        percent.setText(n == null ? "" : percentage(n));
        share.repaint();
        share.setValue(n == null ? 0 : (int)Math.round(n.fraction()*1000));
    }

    private void enterSelected() {
        Node n = list.getSelectedValue();
        if (n != null && n.folder()) activate(n);
    }

    private void activate(Node n) {
        Node target = n.folder() ? n : n.parent;
        if (target != current) {
            previous.push(current);
            next.clear();
            showFolder(target);
        }
        if (!n.folder()) list.setSelectedValue(n,true);
    }

    private void up() {
        if (current != null && current.parent != null) activate(current.parent);
    }

    private void history(Deque<Node> from, Deque<Node> to) {
        if (from.isEmpty()) return;
        to.push(current);
        showFolder(from.pop());
    }

    private void showFolder(Node node) {
        current = node;
        back.setEnabled(!previous.isEmpty());
        forward.setEnabled(!next.isEmpty());
        up.setEnabled(node != null && node.parent != null);
        crumbs.removeAll();
        for (Node n = node; n != null; n = n.parent) {
            Node target = n;
            JButton b = new JButton(n.parent == null ? n.name : n.label());
            b.putClientProperty("html.disable", Boolean.TRUE);
            b.setForeground(chart.getForeground());
            b.setBorder(new EmptyBorder(4,5,4,5));
            b.setContentAreaFilled(false);
            b.addActionListener(e -> activate(target));
            if (n != node) crumbs.add(new JLabel("›"),0);
            crumbs.add(b,0);
        }
        crumbs.add(new JLabel(IconManager.getSvgIcon(IconManager.STATUS_BAR_ICON_SET,"disk.svg",16)),0);
        crumbs.revalidate();
        crumbs.repaint();
        SwingUtilities.invokeLater(() -> crumbs.scrollRectToVisible(new Rectangle(crumbs.getWidth()-1,0,1,1)));
        total.setText(node == null ? "" : sizeText(node.bytes));
        list.setModel(new AbstractListModel<Node>() {
            public int getSize() { return node == null ? 0 : node.children.size(); }
            public Node getElementAt(int i) { return node.children.get(i); }
        });
        if (list.getModel().getSize()>0) {
            list.setSelectedIndex(0);
            list.ensureIndexIsVisible(0);
        }
        details();
        if (node != null && node.children.isEmpty()) name.setText(text("empty"));
    }

    private void progress() {
        if (worker == null) return;
        long seconds = (System.nanoTime()-started)/1_000_000_000L;
        elapsed.setText(String.format("%02d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60));
        summary.setText(counts(worker.walk.files,worker.walk.folders));
    }

    private void scan() {
        previous.clear();
        next.clear();
        showFolder(null);
        refresh.setEnabled(false);
        stop.setVisible(true);
        started = System.nanoTime();
        status.setText(text("scanning"));
        status.setToolTipText(path.toString());
        worker = new ScanWorker();
        progress();
        timer.start();
        worker.execute();
    }

    private final class ScanWorker extends SwingWorker<Node,Void> {
        final DiskUsageScanner walk = new DiskUsageScanner(this::isCancelled);

        @Override protected Node doInBackground() throws Exception {
            walk.scan(path);
            return walk.root;
        }
        @Override protected void done() {
            if (this != worker) return;
            timer.stop();
            progress();
            refresh.setEnabled(true);
            stop.setVisible(false);
            if (isCancelled()) {
                worker = null;
                status.setText(text("cancelled"));
                return;
            }
            try {
                Node root = get();
                showFolder(root);
                status.setText(root == null ? text("error") : walk.errors == 0 ? "●  "+text("complete")
                        : text("errors")+"  "+walk.errors);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } catch (ExecutionException ex) {
                status.setText(text("error"));
                status.setToolTipText(ex.getCause().getMessage());
            }
        }
    }

    @Override public void dispose() {
        timer.stop();
        if (worker != null) worker.cancel(true);
        super.dispose();
    }
}
