import com.mucommander.Application;
import com.mucommander.commons.file.AbstractFile;
import com.mucommander.commons.file.FileFactory;
import com.mucommander.commons.file.util.FileSet;
import com.mucommander.conf.*;
import com.mucommander.ui.main.*;
import com.mucommander.ui.main.table.*;
import com.mucommander.ui.theme.*;
import com.mucommander.ui.icon.IconManager;
import com.mucommander.job.impl.CopyJob;
import com.mucommander.job.impl.DeleteJob;
import com.mucommander.ui.dialog.calculator.CalculatorDialog;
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
import javax.imageio.ImageIO;
import javax.swing.*;

/** Renders the real Swing application with isolated, synthetic showcase files. */
public class CaptureShowcase {
    static MainFrame frame;
    static boolean quickViewOnly = Boolean.getBoolean("amber.showcase.quickViewOnly");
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
                    frame.getLeftPanel().tryChangeCurrentFolder(workspace);
                    frame.getRightPanel().tryChangeCurrentFolder(gallery);
                });
                Thread.sleep(2000);
                edt(() -> new ShowFoldersSizeAction(frame,Map.of()).performAction());
                Thread.sleep(1500);
                if (!quickViewOnly) {
                    for(String theme : new String[]{"Amber Dark","Amber Light"}) {
                        for(boolean color : new boolean[]{false,true}) {
                            edt(() -> {
                                ThemeManager.setCurrentTheme(ThemeManager.readTheme(Theme.ThemeType.PREDEFINED_THEME,theme));
                                MuConfigurations.getPreferences().setVariable(MuPreference.COLORFUL_ICONS,color);
                                IconManager.setColorfulIcons(color);
                            });
                            Thread.sleep(1200);
                            capture(theme.equals("Amber Dark") ? "dark-"+(color?"color":"flat") : "light-"+(color?"color":"flat"));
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
                edt(() -> {
                    frame.setOppositePanePreviewVisible(false);
                    frame.getLeftPanel().getFileTable().sortBy(Column.SIZE, true, true);
                });
                capture("folder-sizes");
                edt(() -> frame.getLeftPanel().getFileTable().sortBy(Column.NAME, true, true));

                edt(() -> {
                    var files = new FileSet(FileFactory.getFile(showcase), FileFactory.getFile(workspace));
                    var dialog = new PropertiesDialog(frame, files);
                    SwingUtilities.invokeLater(dialog::showDialog);
                });
                Thread.sleep(2000);
                captureWindow("properties", window -> window instanceof PropertiesDialog);

                edt(() -> {
                    var table = frame.getLeftPanel().getFileTable();
                    table.showFileFilter();
                    var filter = findComponent(table.getAsUIComponent(), JPanel.class,
                            component -> component.getClass().getSimpleName().equals("FileFilterBar"));
                    findComponent(filter, JTextField.class, component -> true).setText("invoice");
                });
                Thread.sleep(500);
                capture("filter-files");
                edt(() -> {
                    var filter = findComponent(frame.getLeftPanel().getFileTable().getAsUIComponent(),
                            JPanel.class, component -> component.getClass().getSimpleName().equals("FileFilterBar"));
                    filter.getActionMap().get("closeFileFilter").actionPerformed(null);
                });

                edt(() -> {
                    var dialog = new CalculatorDialog(frame.getJFrame());
                    var input = findComponent(dialog, JTextField.class, JTextField::isEditable);
                    input.setText("1048576 * 3 / 1024");
                    SwingUtilities.invokeLater(dialog::showDialog);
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
                });
                captureWindow("calculator", window -> window instanceof CalculatorDialog);

                edt(() -> {
                    var sample = FileFactory.getFile(workspace + "/WorkspaceConfig.java");
                    frame.getLeftPanel().getFileTable().selectFile(sample);
                    new InternalViewAction(frame, Map.of()).performAction();
                });
                Thread.sleep(1400);
                captureWindow("syntax-colors", window -> window instanceof JFrame && window != frame.getJFrame()
                        && ((JFrame) window).getTitle().contains("WorkspaceConfig.java"));

                edt(CaptureShowcase::startBackgroundJobs);
                Thread.sleep(1200);
                capture("background-tasks");

                Thread.sleep(2500);
                captureFolderTabs();
                System.out.println("SHOWCASE_CAPTURE_COMPLETE");
                System.exit(0);
            } catch(Throwable e) { e.printStackTrace(); System.exit(2); }
        },"website-showcase").start();
    }
    static void startBackgroundJobs() throws Exception {
        var sampleRoot = FileFactory.getFile(showcase + "/Operations");
        var copyFiles = new FileSet(sampleRoot);
        var deleteFiles = new FileSet(sampleRoot);
        for (int i = 1; i <= 30; i++) {
            copyFiles.add(FileFactory.getFile(showcase + "/Operations/copy-" + i + ".bin"));
            deleteFiles.add(FileFactory.getFile(showcase + "/Operations/delete-" + i + ".bin"));
        }
        var copyDialog = new ProgressDialog(frame, "Copy");
        var copy = new CopyJob(copyDialog, frame, copyFiles, FileFactory.getFile(showcase + "/Destination"),
                null, CopyJob.TransferMode.COPY, FileCollisionAction.SKIP) {
            @Override
            protected boolean processFile(AbstractFile file, Object params) {
                slowDemoJob();
                return super.processFile(file, params);
            }
        };
        var deleteDialog = new ProgressDialog(frame, "Delete");
        var delete = new DeleteJob(deleteDialog, frame, deleteFiles, false) {
            @Override
            protected boolean processFile(AbstractFile file, Object params) {
                slowDemoJob();
                return super.processFile(file, params);
            }
        };
        copy.setRunInBackground(true);
        delete.setRunInBackground(true);
        copyDialog.start(copy);
        deleteDialog.start(delete);
    }

    private static void slowDemoJob() {
        try {
            Thread.sleep(110);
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
            var frames = new File(System.getProperty("amber.showcase.frames"));
            writeFrame(frames, 0);
            sendMouse(pane, target, MouseEvent.MOUSE_PRESSED, startX, y);
            for (int step = 1; step <= 10; step++) {
                int x = startX + (endX - startX) * step / 10;
                sendMouse(pane, target, MouseEvent.MOUSE_DRAGGED, x, y);
                writeFrame(frames, step);
            }
            sendMouse(pane, target, MouseEvent.MOUSE_RELEASED, endX, y);
            if (pane.getTabComponentAt(3) != originalHeader) {
                throw new IllegalStateException("The tab was not reordered");
            }
        });
        Thread.sleep(350);
        edt(() -> writeFrame(new File(System.getProperty("amber.showcase.frames")), 11));
        capture("folder-tabs");
    }

    private static void sendMouse(JComponent pane, Component target, int event, int x, int y) {
        var point = SwingUtilities.convertPoint(pane, x, y, target);
        int modifiers = event == MouseEvent.MOUSE_RELEASED ? 0 : InputEvent.BUTTON1_DOWN_MASK;
        int button = event == MouseEvent.MOUSE_DRAGGED ? MouseEvent.NOBUTTON : MouseEvent.BUTTON1;
        target.dispatchEvent(new MouseEvent(target, event, System.currentTimeMillis(), modifiers,
                point.x, point.y, 1, false, button));
    }

    private static void writeFrame(File directory, int number) throws Exception {
        var root = frame.getJFrame().getRootPane();
        var image = new BufferedImage(root.getWidth(), root.getHeight(), BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        root.paintAll(graphics);
        graphics.dispose();
        ImageIO.write(image, "png", new File(directory, "%02d.png".formatted(number)));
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

    static BufferedImage render(JComponent c) {
        var image=new BufferedImage(c.getWidth()*2,c.getHeight()*2,BufferedImage.TYPE_INT_RGB);
        var g=image.createGraphics();g.scale(2,2);RepaintManager.currentManager(c).setDoubleBufferingEnabled(false);c.paintAll(g);g.dispose();return image;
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
