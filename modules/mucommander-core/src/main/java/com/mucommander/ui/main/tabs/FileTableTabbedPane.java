/*
 * Modified for AmberCommander in 2026.
 *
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

package com.mucommander.ui.main.tabs;

import com.mucommander.commons.file.protocol.local.LocalFile;
import com.mucommander.commons.file.util.PathUtils;
import com.mucommander.core.desktop.DesktopManager;
import com.mucommander.desktop.ActionType;
import com.mucommander.ui.action.ActionManager;
import com.mucommander.ui.main.FolderPanel;
import com.mucommander.ui.main.MainFrame;
import com.mucommander.ui.tabs.TabbedPane;
import com.mucommander.ui.theme.UiScale;

import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/**
 * TabbedPane that present the FileTable tabs.
 * 
 * This TabbedPane doesn't contain different FileTable for each tab, instead
 * it use one FileTable instance as a shared object for all tabs. when switching between
 * tabs, the FileTable instance is updated as needed according to the selected tab state.
 * 
 * @author Arik Hadas
 */
public class FileTableTabbedPane extends TabbedPane<FileTableTab> implements FocusListener {

	/** The FileTable instance presented in each tab */
	private JComponent fileTableComponent;
	
	private MainFrame mainFrame;
	private FolderPanel folderPanel;
	private FileTableTabHeaderFactory headersFactory;

	/**
	 * cache the index of the last selected tab since apparently in some cases we look for this value (in order to
	 * store it in the snapshot.xml file) after the tab selection is cleared.
	 */
	private int lastSelectedIndex = -1;

    private Component draggedHeader;
    private Point dragStart;
    private Point dragPoint;
    private Rectangle previewOrigin;
    private BufferedImage dragPreview;
    private boolean dragging;
    private boolean suppressClick;
    private int insertionIndex = -1;
    private final MouseAdapter tabMouseHandler = new MouseAdapter() {
        @Override
        public void mousePressed(MouseEvent event) {
            suppressClick = false;
            if (getTabCount() < 2 || mainFrame.getNoEventsMode() || !SwingUtilities.isLeftMouseButton(event)
                    || DesktopManager.isRightMouseButton(event)) {
                return;
            }
            Point point = tabPoint(event);
            int index = indexAtLocation(point.x, point.y);
            if (index >= 0) {
                draggedHeader = getTabComponentAt(index);
                dragStart = point;
            }
        }

        @Override
        public void mouseDragged(MouseEvent event) {
            if (draggedHeader == null) {
                return;
            }
            Point point = tabPoint(event);
            if (!dragging) {
                if (Math.abs(point.x - dragStart.x) < UiScale.scale(5)) {
                    return;
                }
                captureDragPreview();
                dragging = true;
            }
            dragPoint = point;
            insertionIndex = insertionAt(point);
            repaint();
        }

        @Override
        public void mouseReleased(MouseEvent event) {
            if (draggedHeader == null) {
                return;
            }
            int source = indexOfTabComponent(draggedHeader);
            int insertion = dragging ? insertionAt(tabPoint(event)) : -1;
            suppressClick = dragging;
            draggedHeader = null;
            dragging = false;
            dragStart = null;
            dragPoint = null;
            previewOrigin = null;
            dragPreview = null;
            insertionIndex = -1;
            repaint();
            if (source >= 0 && insertion >= 0 && !mainFrame.getNoEventsMode()) {
                int target = insertion > source ? insertion - 1 : insertion;
                if (target != source) {
                    folderPanel.getTabs().moveTab(FileTableTabbedPane.this, source, target);
                }
            }
        }

        @Override
        public void mouseClicked(MouseEvent event) {
            if (suppressClick) {
                suppressClick = false;
                return;
            }
            Point point = tabPoint(event);
            int index = indexAtLocation(point.x, point.y);
            if (index < 0) {
                return;
            }
            setSelectedIndex(index);
            if (DesktopManager.isRightMouseButton(event)) {
                // Let the tab and active panel selection settle before showing its menu.
                SwingUtilities.invokeLater(() ->
                        new FileTableTabPopupMenu(mainFrame).show(FileTableTabbedPane.this, point.x, point.y));
            } else if (DesktopManager.isMiddleMouseButton(event)) {
                ActionManager.performAction(ActionType.CloseTab, mainFrame);
            }
        }
    };

    private Point tabPoint(MouseEvent event) {
        return SwingUtilities.convertPoint(event.getComponent(), event.getPoint(), this);
    }

    private int insertionAt(Point point) {
        int source = indexOfTabComponent(draggedHeader);
        int target = indexAtLocation(point.x, point.y);
        if (source < 0 || target < 0 || !contains(point)) {
            return -1;
        }
        Rectangle bounds = getBoundsAt(target);
        boolean leftHalf = point.x < bounds.getCenterX();
        boolean before = leftHalf == getComponentOrientation().isLeftToRight();
        int insertion = before ? target : target + 1;
        return insertion == source || insertion == source + 1 ? -1 : insertion;
    }

    private void captureDragPreview() {
        int source = indexOfTabComponent(draggedHeader);
        Rectangle bounds = source < 0 ? null : getBoundsAt(source);
        if (bounds == null || bounds.isEmpty()) {
            return;
        }

        // Capture the tab strip and header together, at the display's scale for HiDPI screens.
        var configuration = getGraphicsConfiguration();
        var transform = configuration == null ? new AffineTransform() : configuration.getDefaultTransform();
        double scaleX = transform.getScaleX();
        double scaleY = transform.getScaleY();
        var image = new BufferedImage((int) Math.ceil(bounds.width * scaleX),
                (int) Math.ceil(bounds.height * scaleY), BufferedImage.TYPE_INT_ARGB);
        Graphics2D capture = image.createGraphics();
        try {
            capture.scale(scaleX, scaleY);
            capture.clip(tabOutline(0, 0, bounds.width, bounds.height));
            capture.translate(-bounds.x, -bounds.y);
            printAll(capture);
        } finally {
            capture.dispose();
        }
        previewOrigin = bounds;
        dragPreview = image;
    }

    private static RoundRectangle2D tabOutline(int x, int y, int width, int height) {
        int arc = UiScale.scale(8);
        return new RoundRectangle2D.Float(x, y, width, height, arc, arc);
    }

    private void paintDraggedTab(Graphics2D graphics) {
        if (dragPreview == null || dragPoint == null) {
            return;
        }
        var preview = (Graphics2D) graphics.create();
        try {
            int source = indexOfTabComponent(draggedHeader);
            Rectangle bounds = source < 0 ? null : getBoundsAt(source);
            if (bounds != null) {
                Color strip = UIManager.getColor("AmberCommander.aquaTabBackground");
                preview.setColor(strip == null ? getBackground() : strip);
                preview.setComposite(AlphaComposite.SrcOver.derive(0.52f));
                preview.fill(tabOutline(bounds.x, bounds.y, bounds.width, bounds.height));
            }
            int x = previewOrigin.x + dragPoint.x - dragStart.x;
            int y = previewOrigin.y + dragPoint.y - dragStart.y;
            preview.setComposite(AlphaComposite.SrcOver.derive(0.76f));
            preview.drawImage(dragPreview, x, y, previewOrigin.width, previewOrigin.height, null);
        } finally {
            preview.dispose();
        }
    }

    private void registerTabMouseHandler(Component component) {
        component.addMouseListener(tabMouseHandler);
        component.addMouseMotionListener(tabMouseHandler);
    }

    void moveTabHeader(int from, int to) {
        // The pages share one file table at slot zero. Reorder only the headers and tooltips.
        Component movedHeader = getTabComponentAt(from);
        String movedTooltip = getToolTipTextAt(from);
        int step = Integer.compare(to, from);
        for (int index = from; index != to; index += step) {
            setTabComponentAt(index, getTabComponentAt(index + step));
            setToolTipTextAt(index, getToolTipTextAt(index + step));
        }
        setTabComponentAt(to, movedHeader);
        setToolTipTextAt(to, movedTooltip);
    }

	public FileTableTabbedPane(MainFrame mainFrame, FolderPanel folderPanel, JComponent fileTableComponent, FileTableTabHeaderFactory headersFactory) {
		this.fileTableComponent = fileTableComponent;
		this.mainFrame = mainFrame;
		this.folderPanel = folderPanel;
		this.headersFactory = headersFactory;

		setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);

		registerTabMouseHandler(this);

		DesktopManager.customizeTabbedPaneUI(this);

		addFocusListener(this);
	}

    @Override
    public void updateUI() {
        super.updateUI();
        if (fileTableComponent != null) {
            DesktopManager.customizeTabbedPaneUI(this);
        }
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Color background = UIManager.getColor("AmberCommander.aquaFilePaneBackground");
        if (background != null) {
            graphics.setColor(background);
            graphics.fillRect(0, 0, getWidth(), getHeight());
        }
        super.paintComponent(graphics);
    }

    @Override
    protected void paintChildren(Graphics graphics) {
        super.paintChildren(graphics);
        paintDraggedTab((Graphics2D) graphics);
        if (insertionIndex < 0 || insertionIndex > getTabCount() || getTabCount() == 0) {
            return;
        }
        boolean afterLast = insertionIndex == getTabCount();
        Rectangle bounds = getBoundsAt(afterLast ? insertionIndex - 1 : insertionIndex);
        if (bounds == null) {
            return;
        }
        boolean rightEdge = afterLast == getComponentOrientation().isLeftToRight();
        int width = Math.max(2, UiScale.scale(2));
        int x = (rightEdge ? bounds.x + bounds.width : bounds.x) - width / 2;
        int inset = 2;
        Graphics marker = graphics.create();
        try {
            marker.setColor(new Color(0x513006));
            marker.fillRect(x - 1, bounds.y + inset, width + 2, bounds.height - 2 * inset);
            marker.setColor(new Color(0xffbf55));
            marker.fillRect(x, bounds.y + inset + 1, width, bounds.height - 2 * inset - 2);
        } finally {
            marker.dispose();
        }
    }

	@Override
	public boolean requestFocusInWindow() {
		return folderPanel.getFileTable().requestFocusInWindow();
	}

    @Override
    public void removeTabAt(int index) {
        // Detach the shared view before Swing removes the page and fires a selection change.
        if (getComponentAt(index) == fileTableComponent) {
            setComponentAt(index, null);
        }
        super.removeTabAt(index);
    }

    @Override
    protected void fireStateChanged() {
        int selected = super.getSelectedIndex();
        // Keep the shared file view on the selected page before Swing updates page visibility.
        // The superclass can invoke this method during construction.
        if (fileTableComponent != null && selected >= 0 && selected < getTabCount()
                && getComponentAt(selected) != fileTableComponent) {
            int previous = indexOfComponent(fileTableComponent);
            if (previous != -1) {
                setComponentAt(previous, null);
            }
            setComponentAt(selected, fileTableComponent);
        }
        super.fireStateChanged();
    }

	/**
	 * Not in use yet
	 * 
	 * @param index
	 * @param component
	 */
	public void setTabHeader(int index, FileTableTabHeader component) {
		super.setTabComponentAt(index, component);
	}

	@Override
	public void add(FileTableTab tab) {
		add(tab, getTabCount());
	}

	@Override
	public void add(FileTableTab tab, int index) {
		insertTab("", null, null, null, index);

		update(tab, index);
	}

	@Override
	public void setSelectedIndex(int index) {
		// Allow tabs switching only when no-events-mode is disabled
		if (!mainFrame.getNoEventsMode()) {
			super.setSelectedIndex(index);
			lastSelectedIndex = index;
			requestFocusInWindow();
		}
	}

	@Override
	public int getSelectedIndex() {
		// When there are no tabs, always return -1 to prevent IndexOutOfBoundsException
		if (getTabCount() == 0) {
			return -1;
		}
		var index = super.getSelectedIndex();
		return index != -1 ? index : lastSelectedIndex;
	}

	@Override
	public void update(FileTableTab tab, int index) {
        FileTableTabHeader header = headersFactory.create(tab);
        registerTabMouseHandler(header);
        for (Component child : header.getComponents()) {
            if (!(child instanceof AbstractButton)) {
                registerTabMouseHandler(child);
            }
        }
        setTabHeader(index, header);

		String locationText = tab.getLocation().getPath();
		// For OSes with 'root drives' (Windows, OS/2), remove the leading '/' character
		if(LocalFile.hasRootDrives())
			locationText = PathUtils.removeLeadingSeparator(locationText, "/");
		setToolTipTextAt(index, locationText);

		SwingUtilities.invokeLater(this::validate);
	}

	//////////////////////////////////
	// FocusListener implementation //
	//////////////////////////////////

	public void focusGained(FocusEvent e) {
		folderPanel.getTabs().requestFocus();
	}

	public void focusLost(FocusEvent e) { }
}
