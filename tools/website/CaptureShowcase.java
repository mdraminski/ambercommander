/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

import com.mucommander.Application;
import com.mucommander.commons.file.AbstractFile;
import com.mucommander.commons.file.FileFactory;
import com.mucommander.commons.file.util.FileSet;
import com.mucommander.conf.*;
import com.mucommander.ui.main.*;
import com.mucommander.ui.main.table.*;
import com.mucommander.ui.theme.*;
import com.mucommander.ui.icon.IconManager;
import com.mucommander.job.JobsManager;
import com.mucommander.job.impl.CopyJob;
import com.mucommander.job.impl.DeleteJob;
import com.mucommander.ui.dialog.calculator.CalculatorDialog;
import com.mucommander.ui.diskusage.DiskUsageDialog;
import com.mucommander.ui.main.menu.TablePopupMenu;
import com.mucommander.ui.dialog.file.FileCollisionDialog.FileCollisionAction;
import com.mucommander.ui.dialog.file.ProgressDialog;
import com.mucommander.ui.dialog.file.PropertiesDialog;
import com.mucommander.ui.main.tabs.DefaultFileTableTabFactory;
import com.mucommander.ui.main.tabs.FileTableTabbedPane;
import com.mucommander.ui.action.impl.InternalViewAction;
import com.mucommander.ui.action.impl.ShowFoldersSizeAction;
import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.instrument.Instrumentation;
import java.util.Arrays;
import java.util.Map;
import java.util.function.Predicate;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Renders the real Swing application with isolated, synthetic showcase files. */
public class CaptureShowcase {
    static MainFrame frame;
    static boolean quickViewOnly = Boolean.getBoolean("amber.showcase.quickViewOnly");
    static final File frames = new File(System.getProperty("amber.showcase.frames"));
    static File output;
    static String showcase = System.getProperty("amber.showcase.root");
    static String workspace = showcase + "/Workspace";
    static String gallery = showcase + "/Gallery";
    interface Task { void run() throws Exception; }
    static void edt(Task task) throws Exception {
        SwingUtilities.invokeAndWait(() -> { try { task.run(); } catch(Exception e) { throw new RuntimeException(e); } });
    }
    public static void premain(String args, Instrumentation instrumentation) {
        output = new File(args);
        new Thread(() -> {
            try {
                Thread.sleep(2500);
                Application.waitUntilLaunched();
                Thread.sleep(2500);
                edt(() -> {
                    frame = WindowManager.getCurrentMainFrame();
                    for (Window w : Window.getWindows()) if (w instanceof JDialog) w.dispose();
                    frame.getJFrame().setSize(1440,760);
                    frame.getJFrame().setLocation(30,30);
                    var prefs=MuConfigurations.getPreferences();
                    prefs.setVariable(MuPreference.CHECK_FOR_UPDATE,false);
                    prefs.setVariable(MuPreference.LOOK_AND_FEEL, MuPreferences.THEME_DEFAULT_LOOK_AND_FEEL);
                    prefs.setVariable(MuPreference.SHOW_JVM_HEAP,true);
                    prefs.setVariable(MuPreference.SHOW_DISK_USAGE,true);
                    prefs.setVariable(MuPreference.STATUS_BAR_CLOCK,"date_and_time");
                    prefs.setVariable(MuPreference.STATUS_BAR_CLOCK_24_HOUR,true);
                    prefs.setVariable(MuPreference.COLOR_DIRECTORY_SIZES,true);
                    prefs.setVariable(MuPreference.USE_SYSTEM_FILE_ICONS,"never");
                    prefs.setVariable(MuPreference.COLORFUL_ICONS, true);
                    IconManager.setColorfulIcons(true);
                    frame.getLeftPanel().tryChangeCurrentFolder(workspace);
                    frame.getRightPanel().tryChangeCurrentFolder(gallery);
                });
                Thread.sleep(2000);
                if (Boolean.getBoolean("amber.showcase.diskUsageOnly")) {
                    captureDiskUsage();
                    System.exit(0);
                }
                if (Boolean.getBoolean("amber.showcase.syntaxColorsOnly")) {
                    captureSyntaxColors();
                    System.exit(0);
                }
                if (!quickViewOnly) {
                    edt(() -> {
                        writeFrame("folder-sizes", 0);
                        new ShowFoldersSizeAction(frame, Map.of()).performAction();
                        writeFrame("folder-sizes", 1);
                    });
                    Thread.sleep(1400);
                    edt(() -> {
                        frame.getLeftPanel().getFileTable().sortBy(Column.SIZE, true, true);
                        writeFrame("folder-sizes", 2);
                    });
                    capture("folder-sizes");
                    edt(() -> frame.getLeftPanel().getFileTable().sortBy(Column.NAME, true, true));
                }
                if (!quickViewOnly) {
                    for(String theme : new String[]{"Amber Dark","Amber Light"}) {
                        for(boolean color : new boolean[]{false,true}) {
                            edt(() -> {
                                ThemeManager.setCurrentTheme(ThemeManager.readTheme(Theme.ThemeType.PREDEFINED_THEME,theme));
                                MuConfigurations.getPreferences().setVariable(MuPreference.COLORFUL_ICONS,color);
                                IconManager.setColorfulIcons(color);
                            });
                            Thread.sleep(1200);
                            String view = (theme.equals("Amber Dark") ? "dark-" : "light-")
                                    + (color ? "color" : "flat");
                            edt(() -> frame.getLeftPanel().getFileTable()
                                    .selectFile(FileFactory.getFile(workspace + "/WorkspaceConfig.java")));
                            capture(view);
                        }
                    }
                }
                edt(() -> {
                    ThemeManager.setCurrentTheme(ThemeManager.readTheme(Theme.ThemeType.PREDEFINED_THEME,"Amber Dark"));
                    IconManager.setColorfulIcons(true);
                    frame.getRightPanel().getFileTable().setThumbnailsVisible(!quickViewOnly);
                });
                if (!quickViewOnly) {
                    Thread.sleep(2200);
                    var right = frame.getRightPanel().getFileTable();
                    var slider = findComponent(right.getAsUIComponent(), JSlider.class, component -> true);
                    for (int i = 0; i < 6; i++) {
                        int step = i;
                        edt(() -> {
                            slider.setValue(110 + step * 19);
                            String file = step < 2 ? "Baltic landscape 01.svg" :
                                    step < 4 ? "Baltic landscape 03.svg" : "Baltic landscape 05.svg";
                            right.selectFile(FileFactory.getFile(gallery + "/" + file));
                        });
                        Thread.sleep(450);
                        edt(() -> writeFrame("thumbnails-gallery", step));
                    }
                    capture("thumbnails-gallery");
                }
                edt(() -> {
                    frame.getRightPanel().getFileTable().setThumbnailsVisible(false);
                    var left = frame.getLeftPanel().getFileTable();
                    // Restoring the list after Thumbnails can leave the right pane active.
                    // Make the source explicit before opening the opposite-pane preview.
                    var activate = MainFrame.class.getDeclaredMethod("setActiveTable", FileTable.class);
                    activate.setAccessible(true);
                    activate.invoke(frame, left);
                    left.requestFocusInWindow();
                    left.selectFile(FileFactory.getFile(workspace+"/README.md"));
                });
                Thread.sleep(500);
                edt(() -> {
                    if (frame.getActiveTable() != frame.getLeftPanel().getFileTable())
                        throw new IllegalStateException("Quick View source is not the left panel");
                    frame.setOppositePanePreviewVisible(true);
                });
                waitForMarkdownPreview();
                capture("quick-view");
                if (quickViewOnly) {
                    System.out.println("QUICK_VIEW_CAPTURE_COMPLETE");
                    System.exit(0);
                }
                edt(() -> writeFrame("quick-view", 0));
                String[] previews = {"sample-notes.txt", "gallery_demo.py", "Baltic preview.png"};
                for (int i = 0; i < previews.length; i++) {
                    var name = previews[i];
                    int step = i + 1;
                    edt(() -> frame.getLeftPanel().getFileTable().selectFile(FileFactory.getFile(workspace + "/" + name)));
                    Thread.sleep(850);
                    edt(() -> writeFrame("quick-view", step));
                }
                edt(() -> frame.setOppositePanePreviewVisible(false));

                var properties = new PropertiesDialog[1];
                edt(() -> {
                    frame.getLeftPanel().getFileTable().clearSelection();
                    writeFrame("properties", 0);
                    var files = new FileSet(FileFactory.getFile(showcase), FileFactory.getFile(workspace));
                    var dialog = new PropertiesDialog(frame, files);
                    properties[0] = dialog;
                    dialog.setModal(false);
                    dialog.showDialog();
                    writeWindowFrame("properties", 1, dialog, null);
                });
                Thread.sleep(1400);
                edt(() -> writeWindowFrame("properties", 2, properties[0], null));
                captureWindow("properties", window -> window instanceof PropertiesDialog);

                captureFileFilter();

                edt(() -> {
                    var dialog = new CalculatorDialog(frame.getJFrame());
                    var input = findComponent(dialog, JTextField.class, JTextField::isEditable);
                    dialog.setModal(false);
                    dialog.showDialog();
                    writeWindowFrame("calculator", 0, dialog, null);
                    input.setText("1048576 * 3 / 1024");
                    writeWindowFrame("calculator", 1, dialog, null);
                });
                Thread.sleep(700);
                edt(() -> {
                    var dialog = Arrays.stream(Window.getWindows())
                            .filter(Window::isShowing).filter(CalculatorDialog.class::isInstance)
                            .map(CalculatorDialog.class::cast).findFirst().orElseThrow();
                    dialog.getRootPane().getDefaultButton().doClick();
                    if (findComponent(dialog, JTextField.class, field -> field.getText().equals("3072")) == null) {
                        throw new IllegalStateException("Calculator result not found");
                    }
                    writeWindowFrame("calculator", 2, dialog, null);
                });
                captureWindow("calculator", window -> window instanceof CalculatorDialog);

                captureSyntaxColors();

                captureBackgroundJobs();
                Thread.sleep(650);
                captureFolderTabs();
                captureDiskUsage();
                System.out.println("SHOWCASE_CAPTURE_COMPLETE");
                System.exit(0);
            } catch(Throwable e) { e.printStackTrace(); System.exit(2); }
        },"website-showcase").start();
    }
    static void captureDiskUsage() throws Exception {
        String view = "disk-usage-analyzer";
        var scanFolder = FileFactory.getFile(showcase + "/Studio Projects");
        var dialog = new DiskUsageDialog[1];
        var chart = new JComponent[1];
        var segment = new Point[1];
        var open = new JButton[1];

        edt(() -> frame.getLeftPanel().tryChangeCurrentFolder(showcase));
        Thread.sleep(450);
        edt(() -> {
            var panel = frame.getLeftPanel();
            var table = panel.getFileTable();
            table.requestFocusInWindow();
            table.selectFile(scanFolder);
            if (!scanFolder.equals(table.getSelectedFile()))
                throw new IllegalStateException("Could not select the analyzer demo folder");
            Rectangle row = table.getCellRect(table.getSelectedRow(), 0, true);
            writeFrame(view, 0);

            var menu = new TablePopupMenu(frame, panel.getCurrentFolder(), scanFolder, false,
                    table.getFileTableModel().getMarkedFiles());
            menu.setLightWeightPopupEnabled(true);
            menu.show(table, row.x + 95, row.y + row.height / 2);
            var item = findComponent(menu, JMenuItem.class,
                    entry -> entry.getText().startsWith("Disk Usage Analyzer"));
            if (item == null) throw new IllegalStateException("Analyzer context menu item is missing");
            item.getModel().setArmed(true);
            saveAnalyzerFrame(view, 1, menu, item, new Point(15, item.getHeight() / 2), true);
            menu.setVisible(false);
            item.doClick(0);

            dialog[0] = Arrays.stream(Window.getWindows())
                    .filter(Window::isShowing).filter(DiskUsageDialog.class::isInstance)
                    .map(DiskUsageDialog.class::cast).findFirst().orElseThrow();
            saveAnalyzerFrame(view, 2, dialog[0].getRootPane(), null, null, false);
        });

        Thread.sleep(800);
        edt(() -> {
            var root = dialog[0].getRootPane();
            open[0] = findComponent(root, JButton.class, button -> "Open in Panel".equals(button.getText()));
            if (open[0] == null || !open[0].isEnabled())
                throw new IllegalStateException("Analyzer scan did not populate the sidebar");
            chart[0] = findComponent(root, JPanel.class,
                    panel -> panel.getClass().getSimpleName().equals("SunburstPanel"));
            if (chart[0] == null) throw new IllegalStateException("Sunburst chart is missing");

            // The first sector starts at twelve o'clock and runs clockwise.
            var sunburst = chart[0];
            double ring = (Math.min(sunburst.getWidth(), sunburst.getHeight()) / 2.0 - 10) * .40;
            segment[0] = new Point(sunburst.getWidth() / 2 + (int)(ring * .71),
                    sunburst.getHeight() / 2 - (int)(ring * .71));
            saveAnalyzerFrame(view, 3, root, null, null, false);
            ImageIO.write(analyzerImage(root, null, null, false), "png", new File(output, view + ".png"));
            analyzerMouse(sunburst, segment[0], MouseEvent.MOUSE_MOVED, MouseEvent.NOBUTTON);
        });

        Thread.sleep(500);
        edt(() -> {
            var root = dialog[0].getRootPane();
            if (findComponent(root, JPanel.class, panel -> panel.getClass().getSimpleName().equals("UsageCard")) == null)
                throw new IllegalStateException("Hover did not show the analyzer details card");
            saveAnalyzerFrame(view, 4, root, chart[0], segment[0], false);
            analyzerMouse(chart[0], segment[0], MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1);
            analyzerMouse(chart[0], segment[0], MouseEvent.MOUSE_CLICKED, MouseEvent.BUTTON1);
            saveAnalyzerFrame(view, 5, root, chart[0], segment[0], true);
        });

        Thread.sleep(320);
        edt(() -> {
            var root = dialog[0].getRootPane();
            saveAnalyzerFrame(view, 6, root, null, null, false);
            var button = open[0];
            saveAnalyzerFrame(view, 7, root, button, new Point(button.getWidth() / 2, button.getHeight() / 2), true);
            button.doClick(0);
        });

        Thread.sleep(350);
        edt(() -> {
            String path = frame.getActivePanel().getCurrentFolder().getAbsolutePath();
            if (!path.contains("/Studio Projects/Photography/"))
                throw new IllegalStateException("Open in Panel did not navigate to the selected Photography subfolder: " + path);
            writeFrame(view, 8);
        });
    }

    private static void analyzerMouse(JComponent component, Point point, int event, int button) {
        component.dispatchEvent(new MouseEvent(component, event, System.currentTimeMillis(), 0,
                point.x, point.y, 1, false, button));
    }

    private static void saveAnalyzerFrame(String view, int number, JComponent overlay, Component target,
                                          Point pointer, boolean click) throws Exception {
        saveFrame(view, number, analyzerImage(overlay, target, pointer, click));
    }

    private static BufferedImage analyzerImage(JComponent overlay, Component target, Point pointer, boolean click) {
        var root = frame.getJFrame().getRootPane();
        var image = render(root, 1);
        Point origin = root.getLocationOnScreen();
        Point location = overlay.getLocationOnScreen();
        var graphics = image.createGraphics();
        graphics.drawImage(render(overlay, 1), location.x - origin.x, location.y - origin.y, null);
        if (pointer != null) {
            var screen = target.getLocationOnScreen();
            int x = screen.x + pointer.x - origin.x, y = screen.y + pointer.y - origin.y;
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (click) {
                graphics.setColor(new Color(0xf5b854));
                graphics.setStroke(new BasicStroke(2));
                graphics.drawOval(x - 10, y - 10, 20, 20);
            }
            var arrow = new Polygon(new int[]{x, x, x + 5, x + 9, x + 12, x + 8, x + 14},
                    new int[]{y, y + 17, y + 12, y + 19, y + 17, y + 10, y + 10}, 7);
            graphics.setColor(Color.WHITE);
            graphics.fill(arrow);
            graphics.setColor(Color.BLACK);
            graphics.draw(arrow);
        }
        graphics.dispose();
        return image;
    }

    static void captureSyntaxColors() throws Exception {
        String[] files = {"WorkspaceConfig.java", "gallery_demo.py", "README.md"};
        for (int i = 0; i < files.length; i++) {
            String name = files[i];
            int step = i + 1;
            edt(() -> {
                frame.getLeftPanel().getFileTable().selectFile(FileFactory.getFile(workspace + "/" + name));
                if (step == 1) writeFrame("syntax-colors", 0);
                new InternalViewAction(frame, Map.of()).performAction();
            });
            Thread.sleep(1200);
            Predicate<Window> viewer = window -> window instanceof JFrame viewerFrame
                    && window != frame.getJFrame() && viewerFrame.getTitle().contains(name);
            edt(() -> {
                Window window = Arrays.stream(Window.getWindows())
                        .filter(Window::isShowing).filter(viewer).findFirst().orElseThrow();
                writeWindowFrame("syntax-colors", step, window, null);
                if (step > 1) window.dispose();
            });
            if (step == 1) captureWindow("syntax-colors", viewer);
        }
    }

    static void captureFileFilter() throws Exception {
        var table = frame.getLeftPanel().getFileTable();
        edt(table::showFileFilter);
        var filter = findComponent(table.getAsUIComponent(), JPanel.class,
                component -> component.getClass().getSimpleName().equals("FileFilterBar"));
        var entry = findComponent(filter, JTextField.class, JTextField::isEditable);
        Thread.sleep(300);
        edt(() -> writeFrame("filter-files", 0));
        int unfilteredRows = table.getRowCount();
        String query = "invoice";
        for (int i = 0; i < query.length(); i++) {
            String character = query.substring(i, i + 1);
            edt(() -> entry.replaceSelection(character));
            Thread.sleep(85);
            int step = i + 1;
            edt(() -> writeFrame("filter-files", step));
        }
        edt(() -> {
            if (!query.equals(entry.getText()) || table.getRowCount() >= unfilteredRows) {
                throw new IllegalStateException("File filtering did not narrow the list");
            }
        });
        capture("filter-files");
        edt(() -> filter.getActionMap().get("closeFileFilter").actionPerformed(null));
    }

    static void captureBackgroundJobs() throws Exception {
        var sampleRoot = FileFactory.getFile(showcase + "/Operations");
        var copyFiles = new FileSet(sampleRoot);
        var deleteFiles = new FileSet(sampleRoot);
        for (int i = 1; i <= 30; i++) {
            copyFiles.add(FileFactory.getFile(showcase + "/Operations/copy-" + i + ".bin"));
            deleteFiles.add(FileFactory.getFile(showcase + "/Operations/delete-" + i + ".bin"));
        }
        // Hold both completed demo jobs until their 100% meters have been captured.
        var finished = new CountDownLatch(2);
        var release = new CountDownLatch(1);
        var copyDialog = new ProgressDialog(frame, "Copy");
        var copy = new CopyJob(copyDialog, frame, copyFiles, FileFactory.getFile(showcase + "/Destination"),
                null, CopyJob.TransferMode.COPY, FileCollisionAction.SKIP) {
            @Override
            protected boolean processFile(AbstractFile file, Object params) {
                slowDemoJob();
                return super.processFile(file, params);
            }

            @Override
            protected void jobCompleted() {
                holdCompletion(finished, release);
                super.jobCompleted();
            }
        };
        var deleteDialog = new ProgressDialog(frame, "Delete");
        var delete = new DeleteJob(deleteDialog, frame, deleteFiles, false) {
            @Override
            protected boolean processFile(AbstractFile file, Object params) {
                slowDemoJob();
                return super.processFile(file, params);
            }

            @Override
            protected void jobCompleted() {
                holdCompletion(finished, release);
                super.jobCompleted();
            }
        };
        edt(() -> SwingUtilities.invokeLater(() -> copyDialog.start(copy)));
        Thread.sleep(650);
        edt(() -> {
            writeProgressFrame(copyDialog, 0);
            hideProgressDialog(copyDialog);
        });
        Thread.sleep(330);
        edt(() -> writeFrame("background-tasks", 1));
        edt(() -> SwingUtilities.invokeLater(() -> deleteDialog.start(delete)));
        Thread.sleep(650);
        edt(() -> {
            writeProgressFrame(deleteDialog, 2);
            hideProgressDialog(deleteDialog);
        });
        try {
            for (int i = 3; i <= 9; i++) {
                Thread.sleep(550);
                int step = i;
                edt(() -> writeFrame("background-tasks", step));
            }
            if (!finished.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Copy and delete jobs did not finish");
            }
            Thread.sleep(1400);
            edt(() -> {
                if (copy.getJobProgress().getTotalPercentInt() != 100
                        || delete.getJobProgress().getTotalPercentInt() != 100
                        || !JobsManager.getInstance().getBackgroundJobs().containsAll(java.util.List.of(copy, delete))) {
                    throw new IllegalStateException("Both progress bars should show completed work");
                }
                writeFrame("background-tasks", 10);
            });
            capture("background-tasks");
        } finally {
            release.countDown();
        }
    }

    private static void holdCompletion(CountDownLatch finished, CountDownLatch release) {
        finished.countDown();
        try {
            release.await(15, TimeUnit.SECONDS);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
        }
    }

    private static JButton hideButton(ProgressDialog dialog) {
        return findComponent(dialog, JButton.class, button -> "Hide".equals(button.getText()));
    }

    private static void hideProgressDialog(ProgressDialog dialog) {
        hideButton(dialog).doClick(0);
        if (dialog.isShowing()) throw new IllegalStateException("The progress dialog did not hide");
    }

    private static void writeProgressFrame(ProgressDialog dialog, int step) throws Exception {
        if (!dialog.isShowing()) throw new IllegalStateException("Progress dialog is missing");
        writeWindowFrame("background-tasks", step, dialog, hideButton(dialog));
    }

    private static void writeWindowFrame(String view, int step, Window window, JButton button) throws Exception {
        var root = frame.getJFrame().getRootPane();
        var dialogRoot = ((RootPaneContainer) window).getRootPane();
        var image = render(root, 1);
        var graphics = image.createGraphics();
        var origin = root.getLocationOnScreen();
        var position = dialogRoot.getLocationOnScreen();
        int x = position.x - origin.x;
        int y = position.y - origin.y;
        graphics.drawImage(render(dialogRoot, 1), x, y, null);
        if (button != null) {
            var point = SwingUtilities.convertPoint(button, 0, 0, dialogRoot);
            graphics.setColor(new Color(255, 181, 79));
            graphics.setStroke(new BasicStroke(3));
            graphics.drawRoundRect(x + point.x - 3, y + point.y - 3,
                    button.getWidth() + 6, button.getHeight() + 6, 8, 8);
        }
        graphics.dispose();
        saveFrame(view, step, image);
    }

    private static void slowDemoJob() {
        try {
            Thread.sleep(230);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
        }
    }

    static void captureFolderTabs() throws Exception {
        edt(() -> {
            var left = frame.getLeftPanel();
            var factory = new DefaultFileTableTabFactory(left);
            for (String folder : new String[]{"01 Photography", "02 Design assets", "03 Documents"}) {
                var tab = factory.createTab(FileFactory.getFile(workspace + "/" + folder).getURL());
                tab.setTitle(folder.substring(3));
                left.getTabs().add(tab);
            }
            left.getTabs().selectTab(0);
        });
        Thread.sleep(650);
        edt(() -> {
            var pane = findComponent(frame.getJFrame(), FileTableTabbedPane.class, tabs -> tabs.getTabCount() == 4);
            var originalHeader = pane.getTabComponentAt(1);
            var start = pane.getBoundsAt(1);
            var end = pane.getBoundsAt(3);
            int startX = start.x + start.width / 2;
            int y = start.y + start.height / 2;
            int endX = end.x + end.width - 6;
            var target = SwingUtilities.getDeepestComponentAt(pane, startX, y);
            writeFrame("folder-tabs", 0);
            sendMouse(pane, target, MouseEvent.MOUSE_PRESSED, startX, y);
            for (int step = 1; step <= 10; step++) {
                int x = startX + (endX - startX) * step / 10;
                sendMouse(pane, target, MouseEvent.MOUSE_DRAGGED, x, y);
                writeFrame("folder-tabs", step);
            }
            sendMouse(pane, target, MouseEvent.MOUSE_RELEASED, endX, y);
            if (pane.getTabComponentAt(3) != originalHeader) {
                throw new IllegalStateException("The tab was not reordered");
            }
        });
        Thread.sleep(350);
        edt(() -> writeFrame("folder-tabs", 11));
        capture("folder-tabs");
    }

    private static void sendMouse(JComponent pane, Component target, int event, int x, int y) {
        var point = SwingUtilities.convertPoint(pane, x, y, target);
        int modifiers = event == MouseEvent.MOUSE_RELEASED ? 0 : InputEvent.BUTTON1_DOWN_MASK;
        int button = event == MouseEvent.MOUSE_DRAGGED ? MouseEvent.NOBUTTON : MouseEvent.BUTTON1;
        target.dispatchEvent(new MouseEvent(target, event, System.currentTimeMillis(), modifiers,
                point.x, point.y, 1, false, button));
    }

    private static void writeFrame(String view, int number) throws Exception {
        saveFrame(view, number, render(frame.getJFrame().getRootPane(), 1));
    }

    private static void saveFrame(String view, int number, BufferedImage image) throws Exception {
        ImageIO.write(image, "png", new File(new File(frames, view), "%02d.png".formatted(number)));
    }

    static void captureWindow(String name, Predicate<Window> selector) throws Exception {
        edt(() -> {
            Window window = Arrays.stream(Window.getWindows())
                    .filter(Window::isShowing).filter(selector).findFirst().orElseThrow();
            var root = frame.getJFrame().getRootPane();
            var image = render(root);
            var graphics = image.createGraphics();
            var child = ((RootPaneContainer) window).getRootPane();
            window.setLocation(root.getLocationOnScreen().x + (root.getWidth() - child.getWidth()) / 2,
                    root.getLocationOnScreen().y + (root.getHeight() - child.getHeight()) / 2);
            Point origin = root.getLocationOnScreen();
            Point location = child.getLocationOnScreen();
            graphics.drawImage(render(child), (location.x - origin.x) * 2, (location.y - origin.y) * 2, null);
            graphics.dispose();
            ImageIO.write(image, "png", new File(output, name + ".png"));
            window.dispose();
        });
        System.out.println("Captured " + name);
    }

    static <T extends Component> T findComponent(Container root, Class<T> type, Predicate<T> selector) {
        if (type.isInstance(root) && selector.test(type.cast(root))) return type.cast(root);
        for (Component child : root.getComponents()) {
            if (type.isInstance(child) && selector.test(type.cast(child))) return type.cast(child);
            if (child instanceof Container container) {
                T match = findComponent(container, type, selector);
                if (match != null) return match;
            }
        }
        return null;
    }

    static BufferedImage render(JComponent component) {
        return render(component, 2);
    }

    static BufferedImage render(JComponent component, int scale) {
        var image = new BufferedImage(component.getWidth() * scale, component.getHeight() * scale,
                BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        graphics.scale(scale, scale);
        RepaintManager.currentManager(component).setDoubleBufferingEnabled(false);
        component.paintAll(graphics);
        graphics.dispose();
        return image;
    }
    static void waitForMarkdownPreview() throws Exception {
        for (int attempt = 0; attempt < 40; attempt++) {
            boolean[] ready = {false};
            edt(() -> {
                var previewField = MainFrame.class.getDeclaredField("oppositePanePreview");
                previewField.setAccessible(true);
                Object preview = previewField.get(frame);
                var markdownField = preview.getClass().getDeclaredField("markdown");
                markdownField.setAccessible(true);
                var markdown = (JEditorPane) markdownField.get(preview);
                ready[0] = markdown.isShowing()
                        && markdown.getText().contains("A clearer view of your files")
                        && frame.getActiveTable().getSelectedFile() != null
                        && "README.md".equals(frame.getActiveTable().getSelectedFile().getName());
            });
            if (ready[0]) return;
            Thread.sleep(250);
        }
        throw new IllegalStateException("Markdown content did not become visible; refusing an empty Quick View capture");
    }
    static void capture(String name) throws Exception {
        if (quickViewOnly && !"quick-view".equals(name)) return;
        edt(() -> ImageIO.write(render(frame.getJFrame().getRootPane()),"png",new File(output,name+".png")));
        System.out.println("Captured "+name);
    }
}
