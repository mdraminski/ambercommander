import com.mucommander.Application;
import com.mucommander.commons.file.FileFactory;
import com.mucommander.commons.file.util.FileSet;
import com.mucommander.conf.*;
import com.mucommander.ui.main.*;
import com.mucommander.ui.main.table.*;
import com.mucommander.ui.theme.*;
import com.mucommander.ui.icon.IconManager;
import com.mucommander.ui.dialog.file.PropertiesDialog;
import com.mucommander.ui.action.impl.ShowFoldersSizeAction;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.instrument.Instrumentation;
import java.util.Map;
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
                edt(() -> {
                    ThemeManager.setCurrentTheme(ThemeManager.readTheme(Theme.ThemeType.PREDEFINED_THEME,"Amber Dark"));
                    frame.getRightPanel().getFileTable().setThumbnailsVisible(true);
                });
                Thread.sleep(3000); capture("thumbnails");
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
                    var files=new FileSet(FileFactory.getFile(showcase),FileFactory.getFile(workspace));
                    var dialog=new PropertiesDialog(frame,files);
                    dialog.setLocation(frame.getJFrame().getX()+420,frame.getJFrame().getY()+125);
                    SwingUtilities.invokeLater(() -> dialog.showDialog());
                });
                Thread.sleep(3000);
                edt(() -> {
                    var image=render(frame.getJFrame().getRootPane());
                    Graphics2D g=image.createGraphics();
                    for(Window w:Window.getWindows()) if(w instanceof PropertiesDialog && w.isVisible()) {
                        Point p=frame.getJFrame().getRootPane().getLocationOnScreen();
                        g.drawImage(render(((JDialog)w).getRootPane()),(w.getX()-p.x)*2,(w.getY()-p.y)*2,null);
                    }
                    g.dispose(); ImageIO.write(image,"png",new File(output,"properties.png"));
                });
                System.out.println("SHOWCASE_CAPTURE_COMPLETE");
                System.exit(0);
            } catch(Throwable e) { e.printStackTrace(); System.exit(2); }
        },"website-showcase").start();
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
