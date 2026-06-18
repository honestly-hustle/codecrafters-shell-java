import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.Set;

class Main {

    private static String currentDirectory = System.getProperty("user.dir");

    private static String findExecutable(String command) {
        String pathEnv = System.getenv("PATH");

        if (pathEnv == null) {
            return null;
        }

        for (String dir : pathEnv.split(File.pathSeparator)) {
            Path path = Paths.get(dir, command);

            if (Files.isExecutable(path)) {
                return path.toString();
            }
        }

        return null;
    }

    private static List<String> parseInput(String input) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();

        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;
        boolean tokenStarted = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            if (c == '\\') {

                if (inSingleQuotes) {
                    current.append(c);
                    tokenStarted = true;

                } else if (inDoubleQuotes) {
                    if (i + 1 < input.length()) {
                        char next = input.charAt(i + 1);

                        if (next == '"' || next == '\\') {
                            current.append(next);
                            i++;
                        } else {
                            current.append('\\');
                        }
                    } else {
                        current.append('\\');
                    }

                    tokenStarted = true;

                } else {
                    tokenStarted = true;

                    if (i + 1 < input.length()) {
                        current.append(input.charAt(i + 1));
                        i++;
                    }
                }

            } else if (c == '\'' && !inDoubleQuotes) {
                inSingleQuotes = !inSingleQuotes;
                tokenStarted = true;

            } else if (c == '"' && !inSingleQuotes) {
                inDoubleQuotes = !inDoubleQuotes;
                tokenStarted = true;

            } else if (Character.isWhitespace(c) && !inSingleQuotes && !inDoubleQuotes) {
                if (tokenStarted || current.length() > 0) {
                    tokens.add(current.toString());
                    current.setLength(0);
                    tokenStarted = false;
                }

            } else {
                current.append(c);
                tokenStarted = true;
            }
        }

        if (tokenStarted || current.length() > 0) {
            tokens.add(current.toString());
        }

        return tokens;
    }

    private static void writeToFile(String fileName, String content, boolean append) {
        try {
            Files.writeString(
                    Paths.get(fileName),
                    content,
                    StandardOpenOption.CREATE,
                    append
                            ? StandardOpenOption.APPEND
                            : StandardOpenOption.TRUNCATE_EXISTING
            );
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        Set<String> builtins = Set.of("echo", "exit", "type", "pwd", "cd", "jobs");
        java.util.List<Process> backgroundJobs = new java.util.ArrayList<>();

        while (true) {
            System.out.print("$ ");

            String input = scanner.nextLine();
            List<String> parts = parseInput(input);

            if (parts.isEmpty()) {
                continue;
            }

            String stdoutFile = null;
            String stderrFile = null;

            boolean appendStdout = false;
            boolean appendStderr = false;

            List<String> commandParts = new ArrayList<>();

            for (int i = 0; i < parts.size(); i++) {
                String token = parts.get(i);

                if (token.equals(">") || token.equals("1>")) {
                    if (i + 1 < parts.size()) {
                        stdoutFile = parts.get(i + 1);
                        appendStdout = false;
                        i++;
                    }
                } else if (token.equals(">>") || token.equals("1>>")) {
                    if (i + 1 < parts.size()) {
                        stdoutFile = parts.get(i + 1);
                        appendStdout = true;
                        i++;
                    }
                } else if (token.equals("2>")) {
                    if (i + 1 < parts.size()) {
                        stderrFile = parts.get(i + 1);
                        appendStderr = false;
                        i++;
                    }
                } else if (token.equals("2>>")) {
                    if (i + 1 < parts.size()) {
                        stderrFile = parts.get(i + 1);
                        appendStderr = true;
                        i++;
                    }
                } else {
                    commandParts.add(token);
                }
            }

            parts = commandParts;

            if (parts.isEmpty()) {
                continue;
            }

            if (stderrFile != null && !appendStderr) {
                writeToFile(stderrFile, "", false);
            }

            boolean background = false;
            if (!parts.isEmpty() && parts.get(parts.size()-1).equals("&")) {
                background = true;
                parts = new java.util.ArrayList<>(parts.subList(0, parts.size()-1));
                if(parts.isEmpty()) continue;
            }
            String command = parts.get(0);

            if (command.equals("exit")) {
                break;

            } else if (command.equals("echo")) {
                String output = "";

                if (parts.size() > 1) {
                    output = String.join(" ", parts.subList(1, parts.size()));
                }

                if (stdoutFile != null) {
                    writeToFile(stdoutFile, output + System.lineSeparator(), appendStdout);
                } else {
                    System.out.println(output);
                }

            } else if (command.equals("type")) {
                if (parts.size() < 2) {
                    continue;
                }

                String target = parts.get(1);
                String output;

                if (builtins.contains(target)) {
                    output = target + " is a shell builtin";
                } else {
                    String executable = findExecutable(target);

                    if (executable != null) {
                        output = target + " is " + executable;
                    } else {
                        output = target + ": not found";
                    }
                }

                if (stdoutFile != null) {
                    writeToFile(stdoutFile, output + System.lineSeparator(), appendStdout);
                } else {
                    System.out.println(output);
                }

            } else if (command.equals("pwd")) {
                if (stdoutFile != null) {
                    writeToFile(stdoutFile, currentDirectory + System.lineSeparator(), appendStdout);
                } else {
                    System.out.println(currentDirectory);
                }

            } else if (command.equals("cd")) {                if (parts.size() < 2) {
                    continue;
                }

                String target = parts.get(1);
                Path newPath;

                if (target.equals("~")) {
                    newPath = Paths.get(System.getenv("HOME"));
                } else if (Paths.get(target).isAbsolute()) {
                    newPath = Paths.get(target);
                } else {
                    newPath = Paths.get(currentDirectory).resolve(target);
                }

                newPath = newPath.normalize();

                if (Files.isDirectory(newPath)) {
                    currentDirectory = newPath.toAbsolutePath().toString();
                } else {
                    String error = "cd: " + target + ": No such file or directory";

                    if (stderrFile != null) {
                        writeToFile(stderrFile, error + System.lineSeparator(), appendStderr);
                    } else {
                        System.out.println(error);
                    }
                }

            } else if (command.equals("jobs")) {
                for(int i=0;i<backgroundJobs.size();){
                    if(!backgroundJobs.get(i).isAlive()) backgroundJobs.remove(i);
                    else i++;
                }
                int idx=1;
                for(Process p: backgroundJobs){
                    System.out.println("["+(idx++)+"] Running");
                }

            } else {
                String executable = findExecutable(command);

                if (executable != null) {
                    try {
                        ProcessBuilder processBuilder = new ProcessBuilder(parts);
                        processBuilder.directory(new File(currentDirectory));

                        if (stdoutFile != null) {
                            if (appendStdout) {
                                processBuilder.redirectOutput(
                                        ProcessBuilder.Redirect.appendTo(new File(stdoutFile)));
                            } else {
                                processBuilder.redirectOutput(
                                        ProcessBuilder.Redirect.to(new File(stdoutFile)));
                            }
                        } else {
                            processBuilder.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                        }

                        if (stderrFile != null) {
                            if (appendStderr) {
                                processBuilder.redirectError(
                                        ProcessBuilder.Redirect.appendTo(new File(stderrFile)));
                            } else {
                                processBuilder.redirectError(
                                        ProcessBuilder.Redirect.to(new File(stderrFile)));
                            }
                        } else {
                            processBuilder.redirectError(ProcessBuilder.Redirect.INHERIT);
                        }

                        Process process = processBuilder.start();
                        if(background){
                            backgroundJobs.add(process);
                            System.out.println("[" + backgroundJobs.size() + "] " + process.pid());
                        } else {
                            process.waitFor();
                        }

                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                } else {
                    String error = command + ": command not found";

                    if (stderrFile != null) {
                        writeToFile(stderrFile, error + System.lineSeparator(), appendStderr);
                    } else {
                        System.out.println(error);
                    }
                }
            }        }

        scanner.close();
    }
}