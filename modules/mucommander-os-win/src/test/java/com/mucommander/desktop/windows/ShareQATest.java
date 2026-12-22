package com.mucommander.desktop.windows;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.nio.file.*;
import java.util.List;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import javax.swing.*;
import com.sun.jna.*;
import com.sun.jna.platform.win32.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ShareQATest {
    @Test void single(@TempDir Path temp) throws Exception { test(temp,1); }
    @Test void multiple(@TempDir Path temp) throws Exception { test(temp,2); }
    void test(Path dir,int count)throws Exception {
        var frame=new JFrame("AmberCommander QA");
        var robot=new Robot();
        var out=Files.createDirectories(Path.of("build","qa"));
        var files=new java.util.ArrayList<java.io.File>();
        files.add(Files.writeString(dir.resolve("Amber One.txt"),"Amber test").toFile());
        if(count>1) files.add(Files.writeString(dir.resolve("Zażółć 2.txt"),"Amber two").toFile());
        try {
            SwingUtilities.invokeAndWait(()->{frame.setSize(520,360);frame.setLocationRelativeTo(null);frame.setVisible(true);frame.toFront();});
            Thread.sleep(800);
            char[] titleBuf = new char[256];
            var prior = User32.INSTANCE.GetForegroundWindow();
            User32.INSTANCE.GetWindowText(prior,titleBuf,256);
            if ("Microsoft account".equals(Native.toString(titleBuf))) {
                var pid = new com.sun.jna.ptr.IntByReference();
                User32.INSTANCE.GetWindowThreadProcessId(prior,pid);
                var exe=ProcessHandle.of(pid.getValue()).get().info().command().orElse("");
                System.out.println("OOBE "+exe);
                if (exe.toLowerCase().endsWith("wwahost.exe") || exe.toLowerCase().contains("cloudexperiencehost")) {
                    User32.INSTANCE.ShowWindow(prior,WinUser.SW_MINIMIZE);
                    User32.INSTANCE.PostMessage(prior,WinUser.WM_CLOSE,null,null);
                    Thread.sleep(1600);
                    if (User32.INSTANCE.GetForegroundWindow().equals(prior)) {
                        User32.INSTANCE.ShowWindow(prior,WinUser.SW_HIDE);
                        Thread.sleep(800);
                    }
                    SwingUtilities.invokeAndWait(frame::toFront);
                }
            }
            robot.keyPress(KeyEvent.VK_ESCAPE);robot.keyRelease(KeyEvent.VK_ESCAPE);
            Thread.sleep(800);
            SwingUtilities.invokeAndWait(()->{frame.setAlwaysOnTop(true);frame.toFront();});
            Thread.sleep(650);
            var expected=new WinDef.HWND(Native.getComponentPointer(frame));
            var pos=frame.getLocationOnScreen();
            var point=new WinDef.POINT(pos.x+130,pos.y+75);
            User32.INSTANCE.SetForegroundWindow(expected);
            if(expected.equals(User32.INSTANCE.GetForegroundWindow())) {
                robot.mouseMove(point.x,point.y);
                robot.mousePress(java.awt.event.InputEvent.BUTTON1_DOWN_MASK);
                robot.mouseRelease(java.awt.event.InputEvent.BUTTON1_DOWN_MASK);
            }
            SwingUtilities.invokeAndWait(()->frame.setAlwaysOnTop(false));
            Thread.sleep(300);
            System.out.println("QA active "+expected.equals(User32.INSTANCE.GetForegroundWindow()));
            var future=new WindowsDesktopAdapter().shareFiles(frame,files).toCompletableFuture();
            for(int i=1;i<=6;i++) {
                Thread.sleep(i==1?9500:1800);
                if(future.isCompletedExceptionally())future.get();
                var hwnd=User32.INSTANCE.GetForegroundWindow();
                char[] buf=new char[512];User32.INSTANCE.GetWindowText(hwnd,buf,512);
                var title=Native.toString(buf);
                User32.INSTANCE.GetClassName(hwnd,buf,512);
                var cls=Native.toString(buf);
                var current=new com.sun.jna.ptr.IntByReference();
                User32.INSTANCE.GetWindowThreadProcessId(hwnd,current);
                var app=ProcessHandle.of(current.getValue()).flatMap(ph->ph.info().command()).orElse("");
                System.out.println("Foreground "+title+" "+cls+" "+app);
                ImageIO.write(robot.createScreenCapture(new Rectangle(Toolkit.getDefaultToolkit().getScreenSize())),"png",out.resolve(count+"-"+i+".png").toFile());
                if(app.toLowerCase().contains("shareexperience") || cls.equals("ApplicationFrameWindow") || title.toLowerCase().contains("share")||cls.toLowerCase().contains("share")) {
                    robot.keyPress(KeyEvent.VK_ESCAPE);robot.keyRelease(KeyEvent.VK_ESCAPE);
                    Thread.sleep(1000);
                    if (hwnd.equals(User32.INSTANCE.GetForegroundWindow())) {
                        System.out.println("Dismissing Share with window close");
                        User32.INSTANCE.PostMessage(hwnd,WinUser.WM_CLOSE,null,null);
                        Thread.sleep(1000);
                    }
                    ImageIO.write(robot.createScreenCapture(new Rectangle(Toolkit.getDefaultToolkit().getScreenSize())),"png",out.resolve(count+"-after.png").toFile());
                    System.out.println("afterEsc "+User32.INSTANCE.IsWindowVisible(hwnd));
                    assertFalse(future.get(10,TimeUnit.SECONDS));
                    return;
                }
            }
            fail("No foreground Share UI, invocation="+future);
        }finally{SwingUtilities.invokeAndWait(frame::dispose);}
    }
}
