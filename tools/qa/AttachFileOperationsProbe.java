import com.sun.tools.attach.AttachNotSupportedException;
import com.sun.tools.attach.VirtualMachine;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Base64;
import java.util.LinkedHashSet;

public final class AttachFileOperationsProbe {
    public static void main(String[] args) throws Exception {
        long launcherPid = Long.parseLong(args[0]);
        Path agent = Path.of(args[1]).toAbsolutePath();
        var encoding = Base64.getUrlEncoder();
        String options = encoding.encodeToString(args[2].getBytes(StandardCharsets.UTF_8)) + "."
                + encoding.encodeToString(args[3].getBytes(StandardCharsets.UTF_8));
        Exception lastFailure = null;
        for (int attempt = 0; attempt < 30; attempt++) {
            var candidates = new LinkedHashSet<Long>();
            ProcessHandle.of(launcherPid).ifPresent(launcher -> {
                launcher.descendants().map(ProcessHandle::pid).forEach(candidates::add);
                candidates.add(launcher.pid());
            });
            VirtualMachine.list().stream()
                    .filter(vm -> vm.displayName().contains("com.mucommander.main.muCommander"))
                    .map(vm -> Long.parseLong(vm.id())).forEach(candidates::add);
            for (long pid : candidates) {
                try {
                    var vm = VirtualMachine.attach(Long.toString(pid));
                    try {
                        System.out.printf("Loading QA agent into JVM PID %d%n", pid);
                        vm.loadAgent(agent.toString(), options);
                    } finally {
                        vm.detach();
                    }
                    System.out.printf("Attached QA driver to JVM PID %d (launcher PID %d)%n", pid, launcherPid);
                    return;
                } catch (AttachNotSupportedException | IOException e) {
                    lastFailure = e;
                }
            }
            Thread.sleep(1000);
        }
        throw new IllegalStateException("Could not attach the test driver to the application JVM", lastFailure);
    }
}
