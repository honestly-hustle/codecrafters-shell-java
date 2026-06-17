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

            } else if (input.startsWith("echo ")) {
                System.out.println(input.substring(5));

            } else if (parts[0].equals("type")) {

                if (parts.length > 1) {
                    String command = parts[1];

                    if (command.equals("echo") ||
                        command.equals("exit") ||
                        command.equals("type")) {

                        System.out.println(command + " is a shell builtin");

                    } else {
                        System.out.println(command + ": not found");
                    }
                }

            } else {
                System.out.println(input + ": command not found");
            }
        }
    }
}