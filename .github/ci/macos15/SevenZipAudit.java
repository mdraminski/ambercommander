import com.mucommander.Activator;
import com.mucommander.Application;
import com.mucommander.RuntimeConstants;
import com.mucommander.commons.file.FileFactory;
import com.mucommander.commons.file.util.FileSet;
import com.mucommander.conf.*;
import com.mucommander.job.FileJobState;
import com.mucommander.job.impl.UnpackJob;
import com.mucommander.ui.dialog.file.FileCollisionDialog;
import com.mucommander.ui.dialog.file.ProgressDialog;
import com.mucommander.ui.main.WindowManager;
import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowEvent;
import java.nio.file.*;
import java.util.concurrent.*;

public class SevenZipAudit {
    static final Path BASE = Path.of(System.getProperty("audit.home"));
    static final Path INPUT = BASE.resolve("input");

    static <T> T edt(Callable<T> code) throws Exception {
        var task = new FutureTask<T>(code);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }

    static void await(Callable<Boolean> condition, String label) throws Exception {
        for (int i = 0; i < 95; i++) {
            if (edt(condition)) return;
            Thread.sleep(100);
        }
        throw new AssertionError(label);
    }

    public static void main(String[] args) {
        try {
            if (!System.getProperty("os.version").startsWith("15.")
                    || !System.getProperty("os.arch").equals("aarch64")
                    || !RuntimeConstants.VERSION.equals("0.1.0")
                    || !RuntimeConstants.GIT_HASH.equals("94e5887"))
                throw new AssertionError("Unexpected OS, CPU or application build");
            var prefs = MuConfigurations.getPreferences();
            prefs.setVariable(MuPreference.CHECK_FOR_UPDATE, false);
            prefs.setVariable(MuPreference.ENABLE_SYSTEM_NOTIFICATIONS, false);
            prefs.setVariable(MuPreference.COLOR_DIRECTORY_SIZES, MuPreferences.DEFAULT_COLOR_DIRECTORY_SIZES);
            prefs.setVariable(MuPreference.LANGUAGE, "en");
            prefs.setVariable(MuPreference.STARTUP_FOLDERS, MuPreferences.STARTUP_FOLDERS_CUSTOM);
            prefs.setVariable(MuPreference.LEFT_CUSTOM_FOLDER, INPUT.toString());
            prefs.setVariable(MuPreference.RIGHT_CUSTOM_FOLDER, INPUT.toString());
            MuConfigurations.savePreferences();
            Activator.getInstance().start();
            Application.waitUntilLaunched();
            var frame = WindowManager.getMainFrames().getFirst();
            var panel = frame.getLeftPanel();
            var table = panel.getFileTable();
            await(() -> frame.getJFrame().isShowing(), "Main app window did not appear");
            System.out.println("PASS: AmberCommander displayed its main window on macOS " +
                    System.getProperty("os.version") + " (" + System.getProperty("os.arch") + ")");

            String name = "normal.7z";
            var archive = FileFactory.getFile(INPUT.resolve(name).toString());
            edt(() -> { panel.tryChangeCurrentFolder(archive); return null; });
            await(() -> panel.getCurrentFolder().isArchive()
                    && name.equals(panel.getCurrentFolder().getName()) && table.getRowCount() > 1,
                    "7z did not open in the file pane");
            if (panel.getCurrentFolder().getChild("bzip-source.txt") == null)
                throw new AssertionError("Expected 7z entry missing");
            System.out.println("PASS: file pane opened the 7z archive and listed bzip-source.txt");

            var output = Files.createTempDirectory(BASE, "unpack-");
            var items = new FileSet(archive.getParent(), archive);
            var dialog = edt(() -> new ProgressDialog(frame, "Unpacking files"));
            var job = new UnpackJob(dialog, frame, items, FileFactory.getFile(output.toString()),
                    FileCollisionDialog.FileCollisionAction.OVERWRITE);
            SwingUtilities.invokeLater(() -> dialog.start(job));
            await(() -> dialog.isShowing() || job.getState() == FileJobState.FINISHED, "Unpack dialog never appeared");
            edt(() -> {
                if (job.getState() == FileJobState.NOT_STARTED)
                    dialog.windowActivated(new WindowEvent(dialog, WindowEvent.WINDOW_ACTIVATED));
                return null;
            });
            await(() -> job.getState() == FileJobState.FINISHED, "Unpack job did not finish");
            if (Files.mismatch(output.resolve("bzip-source.txt"), INPUT.resolve("bzip-source.txt")) != -1)
                throw new AssertionError("Extracted 7z entry differs from its original");
            System.out.println("PASS: Unpack extracted the 7z entry byte-for-byte");
            System.exit(0);
        } catch (Throwable problem) {
            problem.printStackTrace();
            System.exit(1);
        }
    }
}
