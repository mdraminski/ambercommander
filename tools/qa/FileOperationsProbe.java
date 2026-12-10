import java.awt.Component;
import java.awt.Container;
import java.awt.Frame;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.image.BufferedImage;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

public final class FileOperationsProbe {
    private static Path root;
    private static Path leftPath;
    private static Path otherVolume;
    private static JFrame frame;
    private static JTable left;
    private static JTable right;
    private static Robot robot;
    private static Method fileName;
    private static Method thumbnailMode;
    private static Method selectRow;
    private static Method action;
    private static Class<?> actionType;
    private static Object mainFrame;
    private static Instrumentation instrumentation;
    private static final String TRASH_FIXTURE = "amber-ci-trash-fixture.txt";

    public static void main(String[] args) throws Exception {
        Path root=Path.of(args[0]);
        Path other=Path.of(args[1]);
        var left=root.resolve("left");
        Files.createDirectories(left.resolve("subfolder"));
        Files.createDirectories(other.resolve("cross-target"));
        Files.createDirectories(root.resolve("local-target"));
        Files.createDirectories(root.resolve("preferences"));
        Files.createDirectories(left.resolve("delete-folder/child"));
        Files.writeString(left.resolve("delete-folder/child/document.txt"), "temporary delete fixture");
        for (String name : List.of("drag-list.txt", "drag-thumbnail.txt", "drag-cross.txt",
                "copy-action.txt", "move-action.txt", "always-copy.txt", TRASH_FIXTURE)) {
            Files.writeString(left.resolve(name), name);
        }
        check(!Files.getFileStore(left).equals(Files.getFileStore(other)), "Expected separate source and destination volumes");
        Files.writeString(root.resolve("preferences/preferences.xml"), """
                <?xml version="1.0" encoding="UTF-8"?>
                <preferences>
                    <show_splash_screen>false</show_splash_screen>
                    <check_for_updates_on_startup>false</check_for_updates_on_startup>
                    <language>en</language>
                    <change_drop_action_to_copy>false</change_drop_action_to_copy>
                    <uiScale>100</uiScale>
                    <progress_dialog><close_when_finished>true</close_when_finished></progress_dialog>
                    <bonjour><discovery_enabled>false</discovery_enabled></bonjour>
                    <startup_folder>
                        <on_startup>customFolders</on_startup>
                        <custom_folders><left>%s</left><right>%s</right></custom_folders>
                    </startup_folder>
                    <theme><path>Amber Light</path><type>predefined</type></theme>
                </preferences>
                """.formatted(xml(left),xml(other)));
    }

    private static String xml(Path path) {
        return path.toString().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    public static void agentmain(String args, Instrumentation inst) throws Exception {
        instrumentation=inst;
        var decoder = java.util.Base64.getUrlDecoder();
        String[] configuration = args.split("[.]", 2);
        root=Path.of(new String(decoder.decode(configuration[0]), java.nio.charset.StandardCharsets.UTF_8));
        otherVolume=Path.of(new String(decoder.decode(configuration[1]), java.nio.charset.StandardCharsets.UTF_8));
        leftPath=root.resolve("left");
        var log=new java.io.PrintStream(Files.newOutputStream(root.resolve("probe.log")),true,java.nio.charset.StandardCharsets.UTF_8);
        System.setOut(log);
        System.setErr(log);
        Thread.ofPlatform().daemon().start(() -> {
            try {
                var vmArguments = java.lang.management.ManagementFactory.getRuntimeMXBean().getInputArguments();
                check(vmArguments.stream().noneMatch(option -> option.contains("org.mucommander.os.linux=java.desktop")
                        || option.startsWith("-javaagent") || option.startsWith("-Dqa.")), "Unexpected diagnostic launcher option");
                check(System.getenv("JAVA_TOOL_OPTIONS") == null && System.getenv("JDK_JAVA_OPTIONS") == null
                        && System.getenv("_JAVA_OPTIONS") == null, "Inherited JVM options must be unset");
                System.out.println("Normal application launcher verified; test driver attached after startup");
                initialize();
                int failures=0;
                failures+=run("drag into folder in same pane, list, same volume", () ->
                        drag("drag-list.txt",left,"subfolder",leftPath.resolve("subfolder"),false));
                failures+=run("drag into folder in same pane, thumbnails, same volume", () -> {
                    edt(() -> { thumbnailMode.invoke(left,true); frame.validate(); return null; });
                    try {
                        drag("drag-thumbnail.txt",left,"subfolder",leftPath.resolve("subfolder"),false);
                    } finally {
                        edt(() -> { thumbnailMode.invoke(left,false); frame.validate(); return null; });
                    }
                });
                failures+=run("drag into folder in other pane, different volume", () ->
                        drag("drag-cross.txt",right,"cross-target",otherVolume.resolve("cross-target"),true));
                failures+=run("Always Copy preference on same volume", () -> {
                    setAlwaysCopy(true);
                    try {
                        drag("always-copy.txt",left,"subfolder",leftPath.resolve("subfolder"),true);
                    } finally {
                        setAlwaysCopy(false);
                    }
                });
                failures+=run("Copy action and destination dialog", () ->
                        transfer("Copy","copy-action.txt",root.resolve("local-target"),true));
                failures+=run("Move action and destination dialog, different volume", () ->
                        transfer("Move","move-action.txt",otherVolume,false));
                failures+=run("Permanent Delete action, recursive folder", () -> delete("delete-folder",false));
                failures+=run("Delete action, system Trash or Recycle Bin", () -> delete(TRASH_FIXTURE,true));
                System.out.printf("SUMMARY passed=%d failed=%d%n",8-failures,failures);
                System.exit(failures==0 ? 0 : 42);
            } catch (Throwable ex) {
                ex.printStackTrace();
                System.exit(43);
            }
        });
    }

    private static void initialize() throws Exception {
        var panes=await("file panels loaded", () -> edt(() -> {
            for (Frame f:Frame.getFrames()) {
                if (!(f instanceof JFrame j) || !j.isShowing() || j.getJMenuBar()==null) continue;
                var tables=components(j,JTable.class).stream().filter(c ->
                        c.isShowing() && c.getRowCount()>1 && c.getClass().getSimpleName().equals("FileTable"))
                        .sorted(Comparator.comparingInt(t -> t.getLocationOnScreen().x)).toList();
                if (tables.size()==2) {
                    frame=j;
                    return tables;
                }
            }
            return null;
        }));
        left=panes.getFirst();
        right=panes.getLast();
        var type=left.getClass();
        export(type);
        fileName=type.getMethod("getFileNameAtRow",int.class);
        thumbnailMode=type.getMethod("setThumbnailsVisible",boolean.class);
        selectRow=type.getMethod("selectRow",int.class);
        actionType=export(Class.forName("com.mucommander.desktop.ActionType"));
        var wm=export(Class.forName("com.mucommander.ui.main.WindowManager"));
        var actions=export(Class.forName("com.mucommander.ui.action.ActionManager"));
        action=actions.getMethod("performAction",actionType,Class.forName("com.mucommander.ui.main.MainFrame"));
        edt(() -> {
            var display=frame.getGraphicsConfiguration().getBounds();
            var insets=Toolkit.getDefaultToolkit().getScreenInsets(frame.getGraphicsConfiguration());
            frame.setBounds(display.x+insets.left+25, display.y+insets.top+25,
                    Math.min(1150,display.width-insets.left-insets.right-50),
                    Math.min(760,display.height-insets.top-insets.bottom-50));
            thumbnailMode.invoke(left,false);
            thumbnailMode.invoke(right,false);
            frame.toFront();
            frame.requestFocus();
            return null;
        });
        robot=new Robot(frame.getGraphicsConfiguration().getDevice());
        Point first=await("source row displayed", () -> edt(() -> point(left,"drag-list.txt")));
        robot.mouseMove(first.x,first.y);
        robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
        robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
        mainFrame=await("active app frame", () -> edt(() -> wm.getMethod("getCurrentMainFrame").invoke(null)));
        System.out.printf("ENV os=%s %s arch=%s java=%s source=%s target=%s%n", System.getProperty("os.name"),
                System.getProperty("os.version"),System.getProperty("os.arch"),System.getProperty("java.version"),
                Files.getFileStore(leftPath),Files.getFileStore(otherVolume));
    }

    private static void drag(String name,JTable target,String folder,Path destination,boolean copy) throws Exception {
        Point from=await("drag source "+name, () -> edt(() -> point(left,name)));
        Point to=await("drop folder "+folder, () -> edt(() -> point(target,folder)));
        robot.mouseMove(from.x,from.y);
        robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
        try {
            Thread.sleep(100);
            for (int step=1;step<=32;step++) {
                robot.mouseMove(from.x+(to.x-from.x)*step/32,from.y+(to.y-from.y)*step/32);
                Thread.sleep(22);
            }
            Thread.sleep(220);
        } finally {
            robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
        }
        verifyTransfer(name,destination,copy);
    }

    private static void transfer(String mode,String name,Path destination,boolean copy) throws Exception {
        invokeAction(mode,name);
        var dialog=await(mode+" destination dialog", () -> edt(() -> dialog(mode+"Dialog")));
        edt(() -> {
            var field=components(dialog,JTextField.class).stream().filter(c -> c.isShowing()
                    && c.getClass().getSimpleName().equals("FilePathField")).findFirst().orElseThrow();
            field.setText(destination.toString());
            return null;
        });
        press(dialog,mode);
        verifyTransfer(name,destination,copy);
    }

    private static void verifyTransfer(String name,Path destination,boolean copy) throws Exception {
        var target=destination.resolve(name);
        await("transfer "+name, () -> Files.isRegularFile(target)
                && Files.exists(leftPath.resolve(name))==copy ? true : null);
        check(Files.readString(target).equals(name),"Wrong destination contents: "+target);
        if (copy) check(Files.readString(leftPath.resolve(name)).equals(name),"Copy changed the source");
        awaitNoDialogs();
    }

    private static void delete(String name,boolean trash) throws Exception {
        invokeAction(trash ? "Delete" : "PermanentDelete",name);
        var dialog=await("delete confirmation", () -> edt(() -> dialog("DeleteDialog")));
        boolean isTrash=edt(() -> components(dialog,JCheckBox.class).stream().anyMatch(c -> c.isShowing() && c.isSelected()
                && c.getText().toLowerCase(java.util.Locale.ROOT).contains("trash")));
        if (trash && !isTrash) {
            var desktop=export(Class.forName("com.mucommander.core.desktop.DesktopManager"));
            var provider=desktop.getMethod("getTrash").invoke(null);
            System.out.printf("TRASH desktop trash=%s user.home=%s title=%s%n",
                    provider==null ? "none" : provider.getClass().getName(),System.getProperty("user.home"),dialog.getTitle());
            if (provider!=null) {
                var files=export(Class.forName("com.mucommander.commons.file.FileFactory"));
                var abstractFile=export(Class.forName("com.mucommander.commons.file.AbstractFile"));
                var file=files.getMethod("getFile",String.class).invoke(null,leftPath.toString());
                var trashType=export(Class.forName("com.mucommander.desktop.AbstractTrash"));
                System.out.printf("TRASH candidate volume=%s canMoveToTrash=%s folderExists=%s%n",
                        abstractFile.getMethod("getVolume").invoke(file),
                        trashType.getMethod("canMoveToTrash",abstractFile).invoke(provider,file),
                        Files.isDirectory(Path.of(System.getenv("XDG_DATA_HOME"),"Trash","files")));
            }
        }
        check(isTrash==trash,"Unexpected deletion mode (Trash checkbox selected="+isTrash+")");
        press(dialog,"Delete");
        await("deletion of "+name, () -> !Files.exists(leftPath.resolve(name)) ? true : null);
        awaitNoDialogs();
        if (trash && System.getProperty("os.name").startsWith("Linux")) {
            var trashed=Path.of(System.getenv("XDG_DATA_HOME"),"Trash","files",name);
            check(Files.isRegularFile(trashed) && Files.readString(trashed).equals(name),"Fixture did not reach GNOME Trash");
        }
    }

    private static void press(JDialog dialog,String text) throws Exception {
        var button=await("enabled "+text+" button", () -> edt(() -> components(dialog,JButton.class).stream()
                .filter(c -> c.isShowing() && c.isEnabled() && text.equals(c.getText())).findFirst().orElse(null)));
        SwingUtilities.invokeLater(() -> button.doClick(0));
    }

    @SuppressWarnings({"rawtypes","unchecked"})
    private static void invokeAction(String mode,String name) throws Exception {
        Point where=await("visible fixture "+name, () -> edt(() -> point(left,name)));
        robot.mouseMove(where.x,where.y);
        robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
        robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
        edt(() -> {
            left.requestFocusInWindow();
            selectRow.invoke(left,row(left,name));
            return null;
        });
        Object value=Enum.valueOf((Class)actionType,mode);
        SwingUtilities.invokeLater(() -> {
            try { action.invoke(null,value,mainFrame); }
            catch(Exception e) { e.printStackTrace(); }
        });
    }

    @SuppressWarnings({"rawtypes","unchecked"})
    private static void setAlwaysCopy(boolean enabled) throws Exception {
        var conf=export(Class.forName("com.mucommander.conf.MuConfigurations"));
        var preference=export(Class.forName("com.mucommander.conf.MuPreference"));
        var key=Enum.valueOf((Class)preference,"SET_DROP_ACTION_TO_COPY");
        var config=conf.getMethod("getPreferences").invoke(null);
        edt(() -> {
            conf.getMethod("getPreferences").getReturnType().getMethod("setVariable",preference,boolean.class)
                    .invoke(config,key,enabled);
            return null;
        });
    }

    private static int row(JTable table,String name) throws Exception {
        for (int r=0;r<table.getRowCount();r++) if(name.equals(fileName.invoke(table,r))) return r;
        return -1;
    }

    private static Point point(JTable table,String name) throws Exception {
        int row=row(table,name);
        if (row<0) return null;
        int column=0;
        for(int i=0;i<table.getColumnCount();i++) if ("Name".equals(table.getColumnName(i))) column=i;
        Rectangle bounds=table.getCellRect(row,column,true);
        if (!bounds.intersects(table.getVisibleRect())) table.scrollRectToVisible(bounds);
        var point=new Point(bounds.x+Math.min(bounds.width/2,36),bounds.y+bounds.height/2);
        if (!table.getVisibleRect().contains(point)) return null;
        SwingUtilities.convertPointToScreen(point,table);
        return point;
    }

    private static JDialog dialog(String type) {
        for(Window window:Window.getWindows()) if(window instanceof JDialog d && d.isShowing()
                && d.getClass().getSimpleName().equals(type)) return d;
        return null;
    }

    private static void awaitNoDialogs() throws Exception {
        await("file operation dialogs closed", () -> edt(() -> {
            for (Window w:Window.getWindows()) if(w instanceof JDialog && w.isShowing()) return null;
            return true;
        }));
    }

    private static Class<?> export(Class<?> cls) {
        instrumentation.redefineModule(cls.getModule(),Set.of(),
                Map.of(cls.getPackageName(),Set.of(FileOperationsProbe.class.getModule())),
                Map.of(),Set.of(),Map.of());
        return cls;
    }

    private static <T extends Component> List<T> components(Component parent,Class<T> cls) {
        var result=new ArrayList<T>();
        if(cls.isInstance(parent)) result.add(cls.cast(parent));
        if(parent instanceof Container c) for(var child:c.getComponents()) result.addAll(components(child,cls));
        return result;
    }

    private static int run(String name,Task task) throws Exception {
        try {
            task.run();
            System.out.println("PASS "+name);
            Thread.sleep(350);
            return 0;
        } catch(Throwable ex) {
            System.out.println("FAIL "+name);
            ex.printStackTrace();
            try {
                if(robot!=null) {
                    BufferedImage shot=robot.createScreenCapture(frame.getGraphicsConfiguration().getBounds());
                    ImageIO.write(shot,"png",root.resolve("failed-"+name.replaceAll("[^A-Za-z0-9]+","-")+".png").toFile());
                }
                edt(() -> {
                    for (Window w:Window.getWindows()) if(w instanceof JDialog && w.isShowing()) w.dispose();
                    return null;
                });
            } catch(Exception recovery) {
                System.out.println("Could not capture or reset dialog: "+recovery);
            }
            return 1;
        }
    }

    @FunctionalInterface
    private interface Task {void run() throws Exception;}

    private static void check(boolean ok,String message) { if(!ok) throw new AssertionError(message); }

    private static <T> T edt(Callable<T> code) throws Exception {
        var task=new FutureTask<>(code);
        SwingUtilities.invokeLater(task);
        return task.get(8,TimeUnit.SECONDS);
    }

    private static <T> T await(String label,Callable<T> condition) throws Exception {
        long end=System.nanoTime()+Duration.ofSeconds(14).toNanos();
        do {
            T result=condition.call();
            if(result!=null) return result;
            Thread.sleep(50);
        } while(System.nanoTime()<end);
        throw new AssertionError("Timed out waiting for "+label);
    }
}
