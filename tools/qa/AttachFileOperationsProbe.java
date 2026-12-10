import com.sun.tools.attach.VirtualMachine;
import java.nio.file.Path;

public final class AttachFileOperationsProbe {
    public static void main(String[] args) throws Exception {
        Exception lastFailure = null;
        for (int attempt = 0; attempt < 30; attempt++) {
            try {
                var vm = VirtualMachine.attach(args[0]);
                try {
                    vm.loadAgent(Path.of(args[1]).toAbsolutePath().toString());
                } finally {
                    vm.detach();
                }
                return;
            } catch (com.sun.tools.attach.AttachNotSupportedException | java.io.IOException e) {
                lastFailure = e;
                Thread.sleep(1000);
            }
        }
        throw new IllegalStateException("Could not attach the test driver to the running launcher", lastFailure);
    }
}
