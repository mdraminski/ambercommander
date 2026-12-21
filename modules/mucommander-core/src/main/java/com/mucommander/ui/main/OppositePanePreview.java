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

import com.mucommander.commons.file.AbstractFile;
import com.mucommander.core.desktop.DesktopManager;
import com.mucommander.desktop.ActionType;
import com.mucommander.module.FileViewersLoader;
import com.mucommander.translator.Translator;
import com.mucommander.ui.action.ActionProperties;
import com.mucommander.ui.dialog.InformationDialog;
import com.mucommander.ui.event.ActivePanelListener;
import com.mucommander.ui.event.TableSelectionListener;
import com.mucommander.ui.main.table.FileTable;
import com.mucommander.ui.theme.ColorChangedEvent;
import com.mucommander.ui.theme.FontChangedEvent;
import com.mucommander.ui.theme.Theme;
import com.mucommander.ui.theme.ThemeAppearance;
import com.mucommander.ui.theme.ThemeListener;
import com.mucommander.ui.theme.ThemeManager;
import com.mucommander.viewer.TextPreviewRenderer;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.JToggleButton;
import javax.swing.event.HyperlinkEvent;
import javax.swing.text.html.HTMLDocument;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Read-only preview bound to the highlighted file in the other folder pane. */
final class OppositePanePreview extends JPanel implements TableSelectionListener, ThemeListener {
    private final MainFrame frame;
    private final JPanel header = new JPanel(new BorderLayout(8, 0));
    private final JLabel name = new JLabel();
    private final JButton close = new JButton(Translator.get("close"));
    private final JLabel message = new JLabel("", SwingConstants.CENTER);
    private final JLabel note = new JLabel();
    private final JPanel markdownControls = new JPanel(new FlowLayout(FlowLayout.TRAILING, 3, 0));
    private final JToggleButton rendered = new JToggleButton(Translator.get("preview.markdown_rendered"), true);
    private final JToggleButton markdownSource = new JToggleButton(Translator.get("preview.markdown_source"));
    private final JPanel pdfNavigation = new JPanel();
    private final JButton previous = new JButton(Translator.get("preview.pdf_previous"));
    private final JLabel pageNumber = new JLabel();
    private final JButton next = new JButton(Translator.get("preview.pdf_next"));
    private final JButton zoomOut = new JButton(Translator.get("preview.pdf_zoom_out"));
    private final JButton zoomIn = new JButton(Translator.get("preview.pdf_zoom_in"));
    private final JToggleButton fitWidth = new JToggleButton(Translator.get("preview.pdf_fit_width"));
    private final JPanel body = new JPanel(new BorderLayout());
    private final TextPreviewRenderer.Preview syntaxPreview = FileViewersLoader.getViewerServices().stream()
            .filter(TextPreviewRenderer.class::isInstance)
            .map(TextPreviewRenderer.class::cast)
            .map(TextPreviewRenderer::createTextPreview)
            .findFirst().orElse(null);
    private final JTextArea text = syntaxPreview == null ? new JTextArea() : syntaxPreview.getTextArea();
    private final JScrollPane textScroll = new JScrollPane(text);
    private final JEditorPane markdown = new JEditorPane("text/html", "");
    private final JScrollPane markdownScroll = new JScrollPane(markdown);
    private final PreviewImage image = new PreviewImage();
    private final PdfPreviewPageView pdfImage = new PdfPreviewPageView();
    private final JScrollPane pdfScroll = new JScrollPane(pdfImage);
    private final Timer debounce = new Timer(150, event -> loadFile());
    // Keep an interrupted remote read from occupying the shared SwingWorker pool.
    private final ThreadPoolExecutor reader = new ThreadPoolExecutor(1, 1, 15, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(), task -> {
                Thread thread = new Thread(task, "File preview");
                thread.setDaemon(true);
                return thread;
            });
    private final ActivePanelListener activePanelListener = folder -> SwingUtilities.invokeLater(this::activePanelChanged);
    private FileTable source;
    private FolderPanel target;
    private AbstractFile selectedFile;
    private FilePreviewContent.PdfPage pdfPage;
    private SwingWorker<FilePreviewContent, Void> worker;

    OppositePanePreview(MainFrame frame) {
        super(new BorderLayout());
        this.frame = frame;
        debounce.setRepeats(false);
        reader.allowCoreThreadTimeOut(true);
        name.putClientProperty("html.disable", true);
        close.addActionListener(event -> frame.setOppositePanePreviewVisible(false));
        header.add(name, BorderLayout.CENTER);
        JPanel headerControls = new JPanel(new BorderLayout(6, 0));
        headerControls.setOpaque(false);
        ButtonGroup markdownModes = new ButtonGroup();
        markdownModes.add(rendered);
        markdownModes.add(markdownSource);
        rendered.addActionListener(event -> showBody(markdownScroll));
        markdownSource.addActionListener(event -> showBody(textScroll));
        markdownControls.setOpaque(false);
        markdownControls.add(rendered);
        markdownControls.add(markdownSource);
        markdownControls.setVisible(false);
        headerControls.add(markdownControls, BorderLayout.CENTER);
        headerControls.add(close, BorderLayout.LINE_END);
        header.add(headerControls, BorderLayout.LINE_END);
        add(header, BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);
        JPanel footer = new JPanel(new BorderLayout());
        note.setBorder(BorderFactory.createEmptyBorder(3, 10, 4, 10));
        note.setVisible(false);
        footer.add(note, BorderLayout.NORTH);
        previous.addActionListener(event -> changePdfPage(-1));
        next.addActionListener(event -> changePdfPage(1));
        zoomOut.addActionListener(event -> zoomPdf(false));
        zoomIn.addActionListener(event -> zoomPdf(true));
        fitWidth.addActionListener(event -> {
            pdfImage.setFitWidth(fitWidth.isSelected());
            pdfScroll.getViewport().setViewPosition(new Point());
            updateZoomButtons();
        });
        pdfNavigation.setLayout(new BoxLayout(pdfNavigation, BoxLayout.PAGE_AXIS));
        pdfNavigation.add(pdfControlsRow(previous, pageNumber, next));
        pdfNavigation.add(pdfControlsRow(zoomOut, zoomIn, fitWidth));
        pdfNavigation.setVisible(false);
        pdfScroll.setBorder(BorderFactory.createEmptyBorder());
        pdfScroll.getViewport().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent event) {
                pdfImage.refreshLayout();
                updateZoomButtons();
            }
        });
        footer.add(pdfNavigation, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);

        text.setEditable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        textScroll.setBorder(BorderFactory.createEmptyBorder());
        markdown.setEditable(false);
        markdown.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        markdown.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        markdown.addHyperlinkListener(this::openMarkdownLink);
        markdownScroll.setBorder(BorderFactory.createEmptyBorder());
        setMinimumSize(new Dimension(0, 0));
        applyTheme();
        ThemeManager.addCurrentThemeListener(this);
        frame.getJFrame().addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                setOpen(false);
                reader.shutdownNow();
            }
        });
    }

    private static JPanel pdfControlsRow(Component... controls) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 5, 3));
        row.setOpaque(false);
        for (Component control : controls) {
            row.add(control);
        }
        return row;
    }

    private void zoomPdf(boolean in) {
        pdfImage.zoom(in);
        fitWidth.setSelected(false);
        updateZoomButtons();
    }

    private void updateZoomButtons() {
        zoomIn.setEnabled(pdfImage.canZoom(true));
        zoomOut.setEnabled(pdfImage.canZoom(false));
    }

    void setOpen(boolean open) {
        if (open == isOpen()) {
            return;
        }
        if (open) {
            frame.addActivePanelListener(activePanelListener);
            updateSource();
        } else {
            frame.removeActivePanelListener(activePanelListener);
            source.removeTableSelectionListener(this);
            source = null;
            target.setPreviewComponent(null);
            target = null;
            selectedFile = null;
            cancelLoad();
            showMessage("preview.select_file");
        }
    }

    boolean isOpen() {
        return target != null;
    }

    Component getPreviewFocusComponent(Component current, boolean forward) {
        var order = new ArrayList<Component>(8);
        if (markdownControls.isShowing()) {
            order.add(rendered);
            order.add(markdownSource);
        }
        if (text.isShowing()) {
            order.add(text);
        }
        if (markdown.isShowing()) {
            order.add(markdown);
        }
        if (pdfNavigation.isShowing()) {
            if (previous.isEnabled()) {
                order.add(previous);
            }
            if (next.isEnabled()) {
                order.add(next);
            }
            if (zoomOut.isEnabled()) {
                order.add(zoomOut);
            }
            if (zoomIn.isEnabled()) {
                order.add(zoomIn);
            }
            order.add(fitWidth);
        }
        order.add(close);
        int currentIndex = order.indexOf(current);
        if (currentIndex < 0) {
            return forward ? order.get(0) : order.get(order.size() - 1);
        }
        int nextIndex = currentIndex + (forward ? 1 : -1);
        return nextIndex >= 0 && nextIndex < order.size() ? order.get(nextIndex) : null;
    }

    private void activePanelChanged() {
        if (isOpen() && source != frame.getActiveTable()) {
            updateSource();
        }
    }

    private void updateSource() {
        if (source != null) {
            source.removeTableSelectionListener(this);
            target.setPreviewComponent(null);
        }
        source = frame.getActiveTable();
        target = frame.getInactivePanel();
        target.setPreviewComponent(this);
        source.addTableSelectionListener(this);
        updateSelection();
    }

    @Override
    public void selectedFileChanged(FileTable table) {
        SwingUtilities.invokeLater(() -> {
            if (source == table) {
                updateSelection();
            }
        });
    }

    @Override
    public void markedFilesChanged(FileTable table) {
        // Preview tracks the highlighted row, independently of marked files.
    }

    private void updateSelection() {
        cancelLoad();
        selectedFile = source.getSelectedFile();
        String title = ActionProperties.getActionLabel(ActionType.ToggleOppositePanePreview);
        if (selectedFile == null) {
            name.setText(title);
            showMessage("preview.select_file");
        } else {
            name.setText(Translator.get("preview.filename", title, selectedFile.getName()));
            showMessage("preview.loading");
            debounce.restart();
        }
    }

    private void cancelLoad() {
        debounce.stop();
        if (worker != null) {
            worker.cancel(true);
            reader.remove(worker);
            worker = null;
        }
    }

    private void loadFile() {
        if (!isOpen() || selectedFile == null) {
            return;
        }
        AbstractFile file = selectedFile;
        load(() -> FilePreviewContent.read(file), () -> showMessage("preview.read_error"));
    }

    private void changePdfPage(int step) {
        FilePreviewContent.PdfPage current = pdfPage;
        if (current == null || worker != null) {
            return;
        }
        int index = current.index + step;
        if (index >= 0 && index < current.count) {
            note.setText(Translator.get("preview.pdf_loading_page"));
            note.setVisible(true);
            load(() -> current.render(index), () -> note.setText(Translator.get("preview.pdf_page_error")));
        }
    }

    private void load(Callable<FilePreviewContent> task, Runnable onError) {
        worker = new SwingWorker<FilePreviewContent, Void>() {
            @Override
            protected FilePreviewContent doInBackground() throws Exception {
                return task.call();
            }

            @Override
            protected void done() {
                if (worker != this || isCancelled()) {
                    return;
                }
                worker = null;
                try {
                    display(get());
                } catch (ExecutionException e) {
                    onError.run();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        };
        reader.execute(worker);
    }

    private void display(FilePreviewContent content) {
        switch (content.kind) {
            case TEXT:
            case MARKDOWN:
                showText(content);
                break;
            case PDF:
                pdfPage = content.pdfPage;
                pageNumber.setText(Translator.get("preview.pdf_page_number", pdfPage.index + 1, pdfPage.count));
                previous.setEnabled(pdfPage.index > 0);
                next.setEnabled(pdfPage.index + 1 < pdfPage.count);
                pdfNavigation.setVisible(true);
                pdfImage.setPage(content.image);
                pdfScroll.getViewport().setViewPosition(new Point());
                updateZoomButtons();
                note.setVisible(false);
                showBody(pdfScroll);
                break;
            case IMAGE:
                image.content = content.image;
                note.setVisible(false);
                showBody(image);
                break;
            case DIRECTORY:
                showMessage("preview.directory");
                break;
            case IMAGE_TOO_LARGE:
                showMessage("preview.image_too_large");
                break;
            case PDF_TOO_LARGE:
                showMessage("preview.pdf_too_large");
                break;
            case UNSUPPORTED:
                showMessage("preview.unsupported");
                break;
        }
    }

    private void showText(FilePreviewContent content) {
        if (syntaxPreview != null) {
            syntaxPreview.setFileName(selectedFile.getName());
        }
        text.setText(content.text);
        text.setCaretPosition(0);
        textScroll.getViewport().setViewPosition(new Point());
        note.setText(Translator.get("preview.text_truncated"));
        note.setVisible(content.truncated);
        if (content.kind == FilePreviewContent.Kind.MARKDOWN) {
            markdown.setText(content.renderedMarkdown);
            applyMarkdownTheme();
            markdown.setCaretPosition(0);
            markdownScroll.getViewport().setViewPosition(new Point());
            rendered.setSelected(true);
            markdownControls.setVisible(true);
            showBody(markdownScroll);
        } else {
            showBody(textScroll);
        }
    }

    private void showMessage(String key) {
        if (text.isFocusOwner() || markdown.isFocusOwner()
                || rendered.isFocusOwner() || markdownSource.isFocusOwner()) {
            frame.getActiveTable().requestFocusInWindow();
        }
        text.setText("");
        if (markdownControls.isVisible()) {
            markdown.setText("");
            markdownControls.setVisible(false);
        }
        image.content = null;
        pdfPage = null;
        pdfImage.setPage(null);
        pdfImage.setFitWidth(false);
        fitWidth.setSelected(false);
        pdfNavigation.setVisible(false);
        note.setVisible(false);
        message.setText(Translator.get(key));
        showBody(message);
    }

    private void showBody(JComponent component) {
        if (component.getParent() != body) {
            body.removeAll();
            body.add(component, BorderLayout.CENTER);
        }
        revalidate();
        repaint();
    }

    private void openMarkdownLink(HyperlinkEvent event) {
        var link = event.getURL();
        if (event.getEventType() != HyperlinkEvent.EventType.ACTIVATED
                || link == null || !"https".equals(link.getProtocol())) {
            return;
        }
        try {
            InformationDialog.showErrorDialogIfNeeded(this, DesktopManager.browse(link));
        } catch (IOException | UnsupportedOperationException e) {
            InformationDialog.showErrorDialog(this, Translator.get("preview.link_error"));
        }
    }

    @Override
    public void themeChanged(Theme theme) {
        applyTheme();
    }

    @Override
    public void colorChanged(ColorChangedEvent event) {
        switch (event.getColorId()) {
            case Theme.EDITOR_BACKGROUND_COLOR:
            case Theme.EDITOR_FOREGROUND_COLOR:
            case Theme.EDITOR_SELECTED_BACKGROUND_COLOR:
            case Theme.EDITOR_SELECTED_FOREGROUND_COLOR:
            case Theme.STATUS_BAR_BACKGROUND_COLOR:
            case Theme.STATUS_BAR_BORDER_COLOR:
            case Theme.STATUS_BAR_FOREGROUND_COLOR:
                applyTheme();
                break;
            default:
                break;
        }
    }

    @Override
    public void fontChanged(FontChangedEvent event) {
        if (event.getFontId() == Theme.EDITOR_FONT) {
            text.setFont(event.getFont());
            applyMarkdownTheme();
        }
    }

    private void applyTheme() {
        Color background = ThemeManager.getCurrentColor(Theme.EDITOR_BACKGROUND_COLOR);
        Color foreground = ThemeManager.getCurrentColor(Theme.EDITOR_FOREGROUND_COLOR);
        Color headerForeground = ThemeManager.getCurrentColor(Theme.STATUS_BAR_FOREGROUND_COLOR);
        header.setBackground(ThemeManager.getCurrentColor(Theme.STATUS_BAR_BACKGROUND_COLOR));
        header.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0,
                ThemeManager.getCurrentColor(Theme.STATUS_BAR_BORDER_COLOR)),
                BorderFactory.createEmptyBorder(4, 8, 4, 6)));
        name.setForeground(headerForeground);
        note.setOpaque(true);
        note.setBackground(header.getBackground());
        note.setForeground(headerForeground);
        pdfNavigation.setBackground(header.getBackground());
        pageNumber.setForeground(headerForeground);
        body.setBackground(background);
        pdfScroll.getViewport().setBackground(background);
        message.setForeground(foreground);
        if (syntaxPreview != null) {
            syntaxPreview.applySyntaxTheme();
        }
        text.setBackground(background);
        text.setForeground(foreground);
        text.setCaretColor(foreground);
        text.setFont(ThemeManager.getCurrentFont(Theme.EDITOR_FONT));
        text.setSelectionColor(ThemeManager.getCurrentColor(Theme.EDITOR_SELECTED_BACKGROUND_COLOR));
        text.setSelectedTextColor(ThemeManager.getCurrentColor(Theme.EDITOR_SELECTED_FOREGROUND_COLOR));
        applyMarkdownTheme();
        repaint();
    }

    private void applyMarkdownTheme() {
        Color background = text.getBackground();
        Color foreground = text.getForeground();
        String link = ThemeManager.getCurrentTheme().getAppearance() == ThemeAppearance.COMMANDER_CLASSIC
                ? "#ffff55"
                : background.getRed() + background.getGreen() + background.getBlue() < 384 ? "#ffbd67" : "#8a4400";
        markdown.setBackground(background);
        markdownScroll.getViewport().setBackground(background);
        markdown.setForeground(foreground);
        markdown.setCaretColor(foreground);
        markdown.setFont(name.getFont().deriveFont(text.getFont().getSize2D()));
        markdown.setSelectionColor(text.getSelectionColor());
        markdown.setSelectedTextColor(text.getSelectedTextColor());
        var styles = ((HTMLDocument) markdown.getDocument()).getStyleSheet();
        styles.addRule(String.format("body { color: #%06x; }", foreground.getRGB() & 0xffffff));
        styles.addRule("a { color: " + link + "; text-decoration: underline; }");
        markdown.repaint();
    }

    private static final class PreviewImage extends JComponent {
        private BufferedImage content;

        @Override
        protected void paintComponent(Graphics graphics) {
            if (content == null) {
                return;
            }
            double ratio = Math.min(1, Math.min((double) getWidth() / content.getWidth(),
                    (double) getHeight() / content.getHeight()));
            int width = (int) Math.round(content.getWidth() * ratio);
            int height = (int) Math.round(content.getHeight() * ratio);
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(content, (getWidth() - width) / 2, (getHeight() - height) / 2, width, height, null);
            } finally {
                g.dispose();
            }
        }
    }
}
