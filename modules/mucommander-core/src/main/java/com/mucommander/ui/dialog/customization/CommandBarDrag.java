/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.dialog.customization;

import com.mucommander.ui.action.ActionId;
import com.mucommander.ui.dialog.customization.CommandBarLayout.Drag;
import com.mucommander.ui.dialog.customization.CommandBarLayout.Row;
import com.mucommander.ui.main.commandbar.CommandBarButtonForDisplay;

import javax.swing.DropMode;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.ListSelectionModel;
import javax.swing.TransferHandler;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Map;

/** One local transfer handler per dialog. Only a successful drop changes the working copy. */
final class CommandBarDrag extends TransferHandler {
    private static final DataFlavor LOCAL = new DataFlavor(DataFlavor.javaJVMLocalObjectMimeType
            + ";class=" + Drag.class.getName(), "Command bar action");
    private static final Color AMBER = new Color(0xe59a25);
    private final CommandBarLayout layout;
    private final Runnable changed;
    private Drag active;

    CommandBarDrag(CommandBarLayout layout, Runnable changed) {
        this.layout = layout;
        this.changed = changed;
    }

    final class ButtonList extends JList<ActionId> {
        private final Row row;
        private Point press;

        ButtonList(Row row, Map<ActionId, CommandBarButtonForDisplay> buttons) {
            this.row = row;
            var size = CommandBarButtonForDisplay.PREFERRED_SIZE;
            setFixedCellWidth(size.width);
            setFixedCellHeight(size.height);
            setLayoutOrientation(HORIZONTAL_WRAP);
            setVisibleRowCount(row == Row.AVAILABLE ? 0 : 1);
            setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            JPanel empty = new JPanel();
            empty.setOpaque(false);
            setCellRenderer((list, id, index, selected, focused) -> id == null ? empty : buttons.get(id));
            setDropMode(row == Row.REGULAR ? DropMode.INSERT : DropMode.ON);
            setTransferHandler(CommandBarDrag.this);
            setDragEnabled(true);
            addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent event) {
                    press = event.getPoint();
                }
            });
        }

        int targetIndex(DropLocation drop) {
            return row == Row.REGULAR && layout.regular.isEmpty() ? 0 : drop.getIndex();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            if (active == null)
                return;
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                if (active.row == row) {
                    Rectangle cell = getCellBounds(active.index, active.index);
                    if (cell != null) {
                        g.setColor(getBackground());
                        g.setComposite(AlphaComposite.SrcOver.derive(0.55f));
                        g.fill(cell);
                        g.setComposite(AlphaComposite.SrcOver);
                    }
                }
                var drop = getDropLocation();
                if (drop == null || !layout.accepts(active, row, targetIndex(drop)))
                    return;
                int index = targetIndex(drop);
                g.setColor(AMBER);
                if (row == Row.REGULAR) {
                    int last = getModel().getSize() - 1;
                    Rectangle cell = getCellBounds(Math.min(index, last), Math.min(index, last));
                    int x = index > last ? cell.x + cell.width : cell.x;
                    g.fillRect(Math.max(0, Math.min(x - 1, getWidth() - 3)), cell.y, 3, cell.height);
                } else if (row == Row.ALTERNATE) {
                    Rectangle cell = getCellBounds(index, index);
                    g.setStroke(new BasicStroke(2));
                    g.drawRoundRect(cell.x + 1, cell.y + 1, cell.width - 3, cell.height - 3, 8, 8);
                }
            } finally {
                g.dispose();
            }
        }
    }

    @Override public int getSourceActions(JComponent source) {
        return MOVE;
    }

    @Override protected Transferable createTransferable(JComponent source) {
        ButtonList list = (ButtonList) source;
        if (list.press == null)
            return null;
        int index = list.locationToIndex(list.press);
        if (index < 0)
            return null;
        Rectangle cell = list.getCellBounds(index, index);
        ActionId id = list.getModel().getElementAt(index);
        if (id == null || !cell.contains(list.press))
            return null;

        var image = new BufferedImage(cell.width, cell.height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            g.translate(-cell.x, -cell.y);
            list.printAll(g);
            // Fade the completed cell once, not each overlapping Swing paint operation.
            g.setComposite(AlphaComposite.DstIn.derive(0.75f));
            g.setColor(Color.WHITE);
            g.fill(cell);
        } finally {
            g.dispose();
        }
        setDragImage(image);
        setDragImageOffset(new Point(cell.x - list.press.x, cell.y - list.press.y));
        active = new Drag(list.row, index, id);
        list.repaint(cell);
        return new LocalTransfer(active);
    }

    private static final class LocalTransfer implements Transferable {
        private final Drag drag;

        LocalTransfer(Drag drag) {
            this.drag = drag;
        }

        public DataFlavor[] getTransferDataFlavors() { return new DataFlavor[]{LOCAL}; }
        public boolean isDataFlavorSupported(DataFlavor flavor) { return LOCAL.equals(flavor); }
        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
            if (!isDataFlavorSupported(flavor))
                throw new UnsupportedFlavorException(flavor);
            return drag;
        }
    }

    @Override public boolean canImport(TransferSupport support) {
        if (active == null || !support.isDrop() || !support.isDataFlavorSupported(LOCAL))
            return false;
        ButtonList list = (ButtonList) support.getComponent();
        var drop = (JList.DropLocation) support.getDropLocation();
        return layout.accepts(active, list.row, list.targetIndex(drop));
    }

    @Override public boolean importData(TransferSupport support) {
        if (!canImport(support))
            return false;
        try {
            if (support.getTransferable().getTransferData(LOCAL) != active)
                return false;
        } catch (UnsupportedFlavorException | IOException e) {
            return false;
        }
        ButtonList list = (ButtonList) support.getComponent();
        int index = list.targetIndex((JList.DropLocation) support.getDropLocation());
        if (!layout.move(active, list.row, index))
            return false;
        ActionId moved = active.action;
        active = null;
        changed.run();
        list.setSelectedValue(moved, true);
        return true;
    }

    @Override protected void exportDone(JComponent source, Transferable data, int action) {
        active = null;
        setDragImage(null);
        source.repaint();
    }
}
