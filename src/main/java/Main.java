import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) throws Exception {

        Scanner scanner = new Scanner(System.in);

        while (true) {

            System.out.print("$ ");

            String input = scanner.nextLine();

            if (input.isEmpty()) {
                continue;
            }

            String[] parts = input.split(" ");

            // exit
            if (parts[0].equals("exit")) {
                break;
            }

            // echo
            else if (parts[0].equals("echo")) {
                for (int i = 1; i < parts.length; i++) {
                    System.out.print(parts[i]);
                    if (i != parts.length - 1) {
                        System.out.print(" ");
                    }
                }
                System.out.println();
            }

            // pwd
            else if (parts[0].equals("pwd")) {
                System.out.println(System.getProperty("user.dir"));
            }

            // type
            else if (parts[0].equals("type")) {

                if (parts.length < 2)
                    continue;

                String command = parts[1];

                if (command.equals("echo")
                        || command.equals("exit")
                        || command.equals("type")
                        || command.equals("pwd")) {

                    System.out.println(command + " is a shell builtin");

                } else {

                    String path = System.getenv("PATH");
                    String[] directories = path.split(File.pathSeparator);

                    boolean found = false;

                    for (String dir : directories) {

                        File file = new File(dir, command);

                        if (file.exists() && file.canExecute()) {
                            System.out.println(command + " is " + file.getAbsolutePath());
                            found = true;
                            break;
                        }
                    }

                    if (!found) {
                        System.out.println(command + ": not found");
                    }
                }
            }

            // External Programs
            else {

                String path = System.getenv("PATH");
                String[] directories = path.split(File.pathSeparator);

                File executable = null;

                for (String dir : directories) {

                    File file = new File(dir, parts[0]);

                    if (file.exists() && file.canExecute()) {
                        executable = file;
                        break;
                    }
                }

                if (executable != null) {

                    List<String> command = new ArrayList<>();
                    command.add(executable.getAbsolutePath());

                    for (int i = 1; i < parts.length; i++) {
                        command.add(parts[i]);
                    }

                    ProcessBuilder pb = new ProcessBuilder(command);
                    pb.inheritIO();

                    Process process = pb.start();
                    process.waitFor();

                } else {

                    System.out.println(parts[0] + ": command not found");
                }
            }
        }

        scanner.close();
    }
}