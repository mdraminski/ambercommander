import com.sun.tools.attach.AttachNotSupportedException;
import com.sun.tools.attach.VirtualMachine;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashSet;

public final class AttachFileOperationsProbe {
    public static void main(String[] args) throws Exception {
        long launcherPid = Long.parseLong(args[0]);
        Path agent = Path.of(args[1]).toAbsolutePath();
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
                        vm.loadAgent(agent.toString());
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
