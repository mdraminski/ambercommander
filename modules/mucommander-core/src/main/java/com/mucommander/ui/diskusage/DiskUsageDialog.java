/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.diskusage;

import com.mucommander.commons.file.AbstractFile;
import com.mucommander.commons.file.FileFactory;
import com.mucommander.commons.file.util.FileSet;
import com.mucommander.core.desktop.DesktopManager;
import com.mucommander.job.FileJobListener;
import com.mucommander.job.FileJobState;
import com.mucommander.ui.dialog.file.DeleteDialog;
import com.mucommander.ui.dialog.file.PropertiesDialog;
import com.mucommander.conf.MuConfigurations;
import com.mucommander.conf.MuPreference;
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
import java.awt.datatransfer.StringSelection;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ExecutionException;
import static com.mucommander.ui.theme.UiScale.scale;

public final class DiskUsageDialog extends JDialog {
    private final MainFrame frame;
    private Path path;
    private final Deque<Path> previous = new ArrayDeque<>(), next = new ArrayDeque<>();
    private final SunburstPanel chart = new SunburstPanel(this::activate, this::popup);
    private final JList<Node> list = new JList<>();
    private final JLabel total = heading(), name = heading(), amount = heading();
    private final JLabel counts = new JLabel(), percent = new JLabel(), elapsed = new JLabel();
    private final JLabel status = new JLabel(), summary = new JLabel();
    private final JLabel logicalSize = new JLabel(), diskSize = new JLabel();
    private final JComboBox<String> metric = new JComboBox<>(new String[]{text("disk"), text("size")});
    private boolean disk = preferDisk();
    private final UsagePathBar crumbs = new UsagePathBar(this::navigate);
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

    private static boolean preferDisk() {
        return MuConfigurations.getPreferences().getVariable(MuPreference.DISK_USAGE_ALLOCATED, true);
    }

    private JPanel toolbar() {
        JPanel actions = panel(new FlowLayout(FlowLayout.LEADING,2,0));
        for (JButton b : new JButton[]{back,forward,up,refresh}) actions.add(b);
        JPanel bar = panel(new BorderLayout(scale(12),0));
        bar.setBorder(new EmptyBorder(9,10,9,16));
        bar.add(actions, BorderLayout.WEST);
        crumbs.setBorder(BorderFactory.createLineBorder(divider));
        crumbs.setBackground(chart.getBackground());
        crumbs.setForeground(chart.getForeground());
        bar.add(crumbs);
        metric.setSelectedIndex(disk ? 0 : 1);
        metric.setToolTipText(text("note"));
        metric.addActionListener(e -> {
            if (!metric.isEnabled() || current == null) return;
            disk = metric.getSelectedIndex() == 0;
            MuConfigurations.getPreferences().setVariable(MuPreference.DISK_USAGE_ALLOCATED, disk);
            Node selected = list.getSelectedValue();
            showFolder(current);
            if (selected != null) list.setSelectedValue(selected, true);
        });
        JPanel mode = panel(new BorderLayout());
        mode.add(metric);
        AquaDialogControls.installOn(mode);
        bar.add(mode, BorderLayout.EAST);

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
            private void menu(MouseEvent e) {
                if (!e.isPopupTrigger()) return;
                int index = list.locationToIndex(e.getPoint());
                if (index >= 0 && list.getCellBounds(index, index).contains(e.getPoint())) {
                    list.setSelectedIndex(index);
                    popup(e, list.getSelectedValue());
                }
            }

            @Override public void mousePressed(MouseEvent e) { menu(e); }
            @Override public void mouseReleased(MouseEvent e) { menu(e); }

            @Override public void mouseClicked(MouseEvent e) {
                int i = list.locationToIndex(e.getPoint());
                if (SwingUtilities.isLeftMouseButton(e) && !e.isControlDown() && i >= 0 && list.getCellBounds(i,i).contains(e.getPoint())
                        && (e.getClickCount()==2 || e.getX() >= list.getWidth()-scale(24))) enterSelected();
            }
        });
        list.registerKeyboardAction(e -> enterSelected(),KeyStroke.getKeyStroke("ENTER"),JComponent.WHEN_FOCUSED);
        JScrollPane scroll = new JScrollPane(list,JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        side.add(scroll);
        JPanel detail = panel(new GridLayout(4,1,0,scale(5)));
        name.putClientProperty("html.disable",Boolean.TRUE);
        detail.add(row(name,amount));
        detail.add(row(new JLabel(text("size")), logicalSize));
        detail.add(row(new JLabel(text("disk")), diskSize));
        diskSize.setToolTipText(text("note"));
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
            JLabel size = new JLabel(n == null ? text("bytes")+" ↓" : sizeText(n.size(disk)),SwingConstants.RIGHT);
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
        left.add(status, BorderLayout.WEST);
        left.add(summary);
        JPanel footer = row(left,right);
        footer.setBorder(BorderFactory.createMatteBorder(1,0,0,0,divider));
        AquaDialogControls.installOn(right);
        return footer;
    }

    static String counts(long files,long folders) {
        return String.format("%,d %s  ·  %,d %s",files,text("files"),folders,text("folders"));
    }

    private String percentage(Node n) {
        return String.format("%.1f%%",100*n.fraction(disk));
    }

    private void details() {
        Node n = list.getSelectedValue();
        chart.display(current,n,disk);
        boolean folder = n != null && n.folder();
        analyze.setEnabled(folder);
        open.setEnabled(folder);
        name.setIcon(folder ? IconManager.getSvgIcon(IconManager.FILE_ICON_SET,"folder.svg",scale(22)) : null);
        name.setText(n == null ? "" : n.name);
        name.setToolTipText(n == null ? null : n.name);
        amount.setText(n == null ? "" : sizeText(n.size(disk)));
        logicalSize.setText(n == null ? "" : sizeText(n.bytes));
        diskSize.setText(n == null ? "" : worker.walk.available ? sizeText(n.allocated) : text("unknown"));
        counts.setText(folder ? counts(n.files,n.folders) : "");
        percent.setText(n == null ? "" : percentage(n));
        share.repaint();
        share.setValue(n == null ? 0 : (int)Math.round(n.fraction(disk)*1000));
    }

    private final AWTEventListener mouseHistory = event -> {
        if (!(event instanceof MouseEvent)) return;
        MouseEvent e = (MouseEvent)event;
        if (e.getID() != MouseEvent.MOUSE_PRESSED || e.isConsumed()
                || SwingUtilities.getWindowAncestor(e.getComponent()) != this) return;
        if (DesktopManager.isBackMouseButton(e)) history(previous, next);
        else if (DesktopManager.isForwardMouseButton(e)) history(next, previous);
        else return;
        e.consume();
    };

    @Override public void addNotify() {
        super.addNotify();
        Toolkit.getDefaultToolkit().addAWTEventListener(mouseHistory, AWTEvent.MOUSE_EVENT_MASK);
    }

    @Override public void removeNotify() {
        Toolkit.getDefaultToolkit().removeAWTEventListener(mouseHistory);
        super.removeNotify();
    }

    private static JMenuItem item(JPopupMenu menu, String title, String icon) {
        return menu.add(new JMenuItem(title, IconManager.getSvgIcon(
                IconManager.ACTION_ICON_SET, icon + ".svg", 16)));
    }

    private void popup(MouseEvent e, Node n) {
        JPopupMenu menu = new JPopupMenu();
        if (n.folder()) item(menu, text("analyze"), "DiskUsageAnalyzer").addActionListener(event -> activate(n));
        item(menu, text(n.folder() ? "open" : "enclosing"), "ShowInEnclosingFolder").addActionListener(event -> {
            frame.getActivePanel().tryChangeCurrentFolder((n.folder() ? n : n.parent).path().toString());
            dispose();
        });
        item(menu, text("copy"), "CopyFilePaths").addActionListener(event -> Toolkit.getDefaultToolkit()
                .getSystemClipboard().setContents(new StringSelection(n.path().toString()), null));
        menu.addSeparator();
        item(menu, Translator.get("ShowFileProperties.label") + "…", "ShowFileProperties").addActionListener(event -> inspect(n, false));
        JMenuItem delete = item(menu, Translator.get("delete") + "…", "Delete");
        delete.setEnabled(n.canDelete());
        delete.addActionListener(event -> inspect(n, true));
        menu.show(e.getComponent(), e.getX(), e.getY());
    }

    private boolean validateTarget(Node n) {
        if (n.matchesScan()) return true;
        JOptionPane.showMessageDialog(this, text("changed"), getTitle(), JOptionPane.WARNING_MESSAGE);
        return false;
    }

    private void inspect(Node n, boolean delete) {
        Path target = n.path();
        AbstractFile file = FileFactory.getFile(target.toString());
        if (file == null || !target.equals(PropertiesJob.localPath(file)) || !file.exists() || file.getParent() == null) {
            JOptionPane.showMessageDialog(this, text("changed"), getTitle(), JOptionPane.WARNING_MESSAGE);
            return;
        }
        FileSet files = new FileSet(file.getParent(), file);
        if (!delete) {
            new PropertiesDialog(frame, files).showDialog();
        } else if (validateTarget(n)) {
            new DeleteDialog(frame, files, false, () -> validateTarget(n), deletionFinished).showDialog();
        }
    }

    // FileJob retains listeners weakly. Keep this one alive for the lifetime of the analyzer.
    private final FileJobListener deletionFinished = (job, before, after) -> {
        if (after == FileJobState.FINISHED || after == FileJobState.INTERRUPTED) {
            SwingUtilities.invokeLater(() -> {
                if (!isShowing()) return;
                if (worker != null && !worker.isDone()) worker.cancel(true);
                scan();
            });
        }
    };

    private void enterSelected() {
        Node n = list.getSelectedValue();
        if (n != null && n.folder()) activate(n);
    }

    private void activate(Node n) {
        Node target = n.folder() ? n : n.parent;
        if (target != current) navigate(target.path());
        if (!n.folder()) list.setSelectedValue(n,true);
    }

    private Path currentPath() {
        return current == null ? path : current.path();
    }

    private void up() {
        Path parent = currentPath().getParent();
        if (parent != null && up.isEnabled()) navigate(parent);
    }

    private void navigate(Path target) {
        if (currentPath().equals(target)) return;
        previous.push(currentPath());
        next.clear();
        visit(target);
    }

    private void history(Deque<Path> from, Deque<Path> to) {
        if (from.isEmpty() || stop.isVisible()) return;
        to.push(currentPath());
        visit(from.pop());
    }

    private void visit(Path target) {
        Node root = current;
        while (root != null && root.parent != null) root = root.parent;
        Node known = root == null ? null : root.findFolder(target);
        if (known != null) showFolder(known);
        else {
            path = target;
            scan();
        }
    }

    private void showFolder(Node node) {
        current = node;
        back.setEnabled(!previous.isEmpty());
        forward.setEnabled(!next.isEmpty());
        up.setEnabled(currentPath().getParent() != null);
        crumbs.display(currentPath(), node, disk);
        total.setText(node == null ? "" : sizeText(node.size(disk)));
        java.util.List<Node> entries = node == null ? java.util.List.of() : node.entries(disk);
        list.setModel(new AbstractListModel<Node>() {
            public int getSize() { return entries.size(); }
            public Node getElementAt(int i) { return entries.get(i); }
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
        Path folder = worker.walk.scanning;
        status.setToolTipText((folder == null ? path : folder).toString());
    }

    private void scan() {
        metric.setEnabled(false);
        disk = preferDisk();
        metric.setSelectedIndex(disk ? 0 : 1);
        status.setIcon(null);
        showFolder(null);
        back.setEnabled(false);
        forward.setEnabled(false);
        up.setEnabled(false);
        crumbs.busy();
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
        final Path scanRoot = path;
        final DiskUsageScanner walk = new DiskUsageScanner(this::isCancelled);

        @Override protected Node doInBackground() throws Exception {
            if (!java.nio.file.Files.isDirectory(scanRoot, java.nio.file.LinkOption.NOFOLLOW_LINKS))
                throw new java.io.IOException(text("local"));
            walk.scan(scanRoot);
            return walk.root;
        }
        @Override protected void done() {
            if (this != worker) return;
            timer.stop();
            progress();
            refresh.setEnabled(true);
            stop.setVisible(false);
            showFolder(null);
            if (isCancelled()) {
                worker = null;
                status.setText(text("cancelled"));
                return;
            }
            try {
                Node root = get();
                disk = walk.available && preferDisk();
                metric.setSelectedIndex(disk ? 0 : 1);
                metric.setEnabled(root != null && walk.available);
                metric.setToolTipText(text(walk.available ? "note" : "unavailable"));
                showFolder(root);
                boolean complete = root != null && walk.available && walk.errors == 0;
                status.setIcon(new Icon() {
                    public int getIconWidth() { return scale(9); }
                    public int getIconHeight() { return getIconWidth(); }
                    public void paintIcon(Component c, Graphics g, int x, int y) {
                        g.setColor(new Color(complete ? 0x36AE65 : 0xEF952D));
                        g.fillOval(x, y, getIconWidth(), getIconHeight());
                    }
                });
                status.setText(root == null ? text("error") : !walk.available ? text("unavailable")
                        : walk.errors > 0 ? text("errors")+"  "+walk.errors : text("complete"));
                if (walk.errors > 0) status.setToolTipText(text("errors")+"  "+walk.errors);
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
