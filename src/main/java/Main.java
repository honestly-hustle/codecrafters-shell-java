import java.io.File;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) throws Exception {

        Scanner scanner = new Scanner(System.in);

        while (true) {

            System.out.print("$ ");

            String input = scanner.nextLine();
            String[] parts = input.split(" ");

            if (input.equals("exit")) {
                break;
            }

            else if (input.startsWith("echo ")) {
                System.out.println(input.substring(5));
            }

            else if (parts[0].equals("type")) {

                if (parts.length < 2)
                    continue;

                String command = parts[1];

                if (command.equals("echo")
                        || command.equals("exit")
                        || command.equals("type")) {

                    System.out.println(command + " is a shell builtin");
                }

                else {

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

            else {
                System.out.println(input + ": command not found");
            }
        }
    }
}