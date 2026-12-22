package com.mucommander.desktop.windows;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.event.KeyEvent;
import java.io.*;
import java.nio.file.*;
import java.text.Collator;
import java.util.ArrayList;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import com.sun.jna.*;
import com.sun.jna.platform.win32.*;
import com.sun.jna.platform.win32.WinDef.*;
import com.sun.jna.ptr.IntByReference;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class NativeDesktopTest {
    static Path out=Path.of("build","qa");
    @BeforeAll static void setup() throws Exception {
        Files.createDirectories(out);
        System.out.println("QA os="+System.getProperty("os.name")+" headless="+GraphicsEnvironment.isHeadless());
    }
    static String assoc(String ext,int kind) {
        char[] chars=new char[32768];
        int hr=WindowsOpenWith.Associations.API.AssocQueryStringW(0,kind,new WString(ext),null,chars,new IntByReference(chars.length));
        return hr==0?Native.toString(chars):"";
    }
    @Test @Order(1) void associationsAndIcons(@TempDir Path temp) throws Exception {
        var problems=new ArrayList<String>();
        for(String ext:new String[]{".txt",".png",".pdf",".html",".jpg",".log",".amberunknown",""}) {
            var f=Files.writeString(temp.resolve("Zażółć 1"+ext),"QA").toFile();
            var g=Files.writeString(temp.resolve("Kopia 2"+ext),"QA").toFile();
            String exe=assoc(ext,2), label=assoc(ext,4);
            var first=WindowsOpenWith.applications(f);
            var next=WindowsOpenWith.applications(g);
            System.out.printf("QA %s Shell default=%s %s count=%d%n",ext,exe,label,first.size());
            if(ext.equals(".txt")&&first.isEmpty())problems.add("empty txt list");
            if(first.size()!=next.size())problems.add("count "+ext);
            if(new File(exe).getName().equalsIgnoreCase("OpenWith.exe")||ext.isEmpty()){
                if(first.stream().anyMatch(a->a.isDefault))problems.add("unexpected default "+ext);
            } else if(!exe.isEmpty() || !label.isEmpty()){
                if(first.isEmpty() || !first.get(0).isDefault)problems.add("missing default "+ext);
                else if(!label.isEmpty()&&!label.equalsIgnoreCase(first.get(0).name))problems.add("wrong default "+ext);
            }
            int i=0;
            String previous=null;
            for(var a:first){
                var b=next.get(i);
                boolean same=a.icon!=null&&a.icon==b.icon;
                if(!a.name.equals(b.name)||a.isDefault!=b.isDefault)problems.add("unstable "+ext);
                if(a.isDefault&&i!=0)problems.add("default order "+ext);
                if(previous!=null&&Collator.getInstance().compare(previous,a.name)>0)problems.add("sort "+ext);
                if(!a.isDefault) previous=a.name;
                int visible=0;
                if(a.icon!=null) {
                    var image=new BufferedImage(a.icon.getIconWidth(),a.icon.getIconHeight(),BufferedImage.TYPE_INT_ARGB);
                    var gr=image.createGraphics(); a.icon.paintIcon(new JLabel(),gr,0,0); gr.dispose();
                    for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++)if((image.getRGB(x,y)>>>24)>0)visible++;
                    ImageIO.write(image,"png",out.resolve("icon"+ext+"-"+i+".png").toFile());
                }
                System.out.printf("QA item %s %s default=%s pixels=%d cache=%s%n",ext,a.name,a.isDefault,visible,same);
                if(visible==0||!same)problems.add("icon/cache "+ext+" "+a.name);
                i++;
            }
        }
        assertTrue(problems.isEmpty(),problems.toString());
    }
    static String title(HWND h) {
        char[] buf=new char[512];User32.INSTANCE.GetWindowText(h,buf,buf.length);return Native.toString(buf);
    }
    static HWND find(String text) {
        var found=new AtomicReference<HWND>();
        User32.INSTANCE.EnumWindows((h,data)->{
            if(User32.INSTANCE.IsWindowVisible(h)&&title(h).contains(text)){found.set(h);return false;}
            return true;
        },null);
        return found.get();
    }
    static void windows(){
        User32.INSTANCE.EnumWindows((h,data)->{
            if(User32.INSTANCE.IsWindowVisible(h)&&!title(h).isEmpty()){
                var pid=new IntByReference();User32.INSTANCE.GetWindowThreadProcessId(h,pid);
                String name=ProcessHandle.of(pid.getValue()).flatMap(p->p.info().command()).map(s->new File(s).getName()).orElse("");
                System.out.println("QA window "+name+" "+title(h));
            }
            return true;
        },null);
    }
    static void shot(String name) throws Exception {
        Dimension size=Toolkit.getDefaultToolkit().getScreenSize();
        ImageIO.write(new Robot().createScreenCapture(new Rectangle((size.width-540)/2,(size.height-660)/2,540,660)),"png",out.resolve(name+".png").toFile());
    }
    @Test @Order(2) void invokeHandler(@TempDir Path temp)throws Exception{
        var f=Files.writeString(temp.resolve("AmberDirect Zażółć 1.txt"),"Amber test").toFile();
        var app=WindowsOpenWith.applications(f).stream().filter(a->a.name.contains("Notepad")).findFirst().orElseThrow();
        app.open.accept(null);
        for(int i=0;i<50&&find("AmberDirect")==null;i++)Thread.sleep(150);
        windows();
        var h=find("AmberDirect");assertNotNull(h);
        User32.INSTANCE.PostMessage(h,WinUser.WM_CLOSE,null,null);
    }
    @Test @Order(3) void other(@TempDir Path temp)throws Exception{
        var f=Files.writeString(temp.resolve("AmberOther Zażółć 2.txt"),"Amber test").toFile();
        String initial=assoc(".txt",2);
        var frame=new JFrame("QA Owner");
        try {
            SwingUtilities.invokeAndWait(()->{frame.setSize(300,220);frame.setVisible(true);WindowsOpenWith.choose(frame,f);});
            Thread.sleep(3000);windows();shot("other");
            var cancel=new Robot();
            cancel.keyPress(KeyEvent.VK_ESCAPE);cancel.keyRelease(KeyEvent.VK_ESCAPE);
            Thread.sleep(1500);
            assertNull(find("AmberOther"));
            assertEquals(initial,assoc(".txt",2));
            assertTrue(frame.isEnabled());
            System.out.println("QA Other cancelled without opening editor");
            SwingUtilities.invokeAndWait(()->WindowsOpenWith.choose(frame,f));
            Thread.sleep(2500);
            var robot=new Robot();
            HWND chooser=User32.INSTANCE.GetForegroundWindow();
            if(chooser!=null)System.out.println("QA foreground "+title(chooser));
            robot.keyPress(KeyEvent.VK_ENTER);robot.keyRelease(KeyEvent.VK_ENTER);
            Thread.sleep(2500);windows();shot("chosen");
            assertEquals(initial,assoc(".txt",2));
            System.out.println("QA default unchanged after confirmation: "+initial);
            HWND opened=find("AmberOther");assertNotNull(opened,"no editor after Other");
            User32.INSTANCE.PostMessage(opened,WinUser.WM_CLOSE,null,null);
        } finally {SwingUtilities.invokeLater(frame::dispose);}
    }
}
