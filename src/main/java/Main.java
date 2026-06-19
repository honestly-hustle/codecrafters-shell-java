import java.io.IOException;
import java.util.List;
import java.util.ArrayList;

public class Main {

    // Call this when you detect a `|` in the parsed command line.
    // cmd1 and cmd2 are each List<String>: [command, arg1, arg2, ...]
    static int runPipeline(List<String> cmd1, List<String> cmd2) {
        try {
            List<ProcessBuilder> builders = new ArrayList<>();

            ProcessBuilder pb1 = new ProcessBuilder(cmd1);
            pb1.redirectInput(ProcessBuilder.Redirect.INHERIT); // inherit shell's stdin
            builders.add(pb1);

            ProcessBuilder pb2 = new ProcessBuilder(cmd2);
            pb2.redirectOutput(ProcessBuilder.Redirect.INHERIT); // inherit shell's stdout
            pb2.redirectError(ProcessBuilder.Redirect.INHERIT);
            builders.add(pb2);

            // Also inherit stderr for the first command
            pb1.redirectError(ProcessBuilder.Redirect.INHERIT);

            // This wires pb1's stdout -> pb2's stdin automatically
            List<Process> processes = ProcessBuilder.startPipeline(builders);

            // Wait for all processes in the pipeline to finish
            int exitCode = 0;
            for (Process p : processes) {
                exitCode = p.waitFor();
            }
            return exitCode;

        } catch (IOException e) {
            System.out.println(cmd1.get(0) + ": command not found");
            return 1;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return 1;
        }
    }
}