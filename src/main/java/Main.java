import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);

        while (true) {
            System.out.print("$ ");
            if (!scanner.hasNextLine()) {
                break;
            }
            String line = scanner.nextLine();

            if (line.trim().isEmpty()) {
                continue;
            }

            List<String> tokens = tokenize(line);
            if (tokens.isEmpty()) {
                continue;
            }

            int pipeIndex = tokens.indexOf("|");

            if (pipeIndex != -1) {
                List<String> cmd1 = new ArrayList<>(tokens.subList(0, pipeIndex));
                List<String> cmd2 = new ArrayList<>(tokens.subList(pipeIndex + 1, tokens.size()));
                runPipeline(cmd1, cmd2);
            } else {
                String command = tokens.get(0);

                if (command.equals("exit")) {
                    System.exit(0);
                } else if (command.equals("echo")) {
                    System.out.println(String.join(" ", tokens.subList(1, tokens.size())));
                } else if (command.equals("pwd")) {
                    System.out.println(System.getProperty("user.dir"));
                } else if (command.equals("cd")) {
                    handleCd(tokens);
                } else if (command.equals("type")) {
                    handleType(tokens);
                } else {
                    runSingleCommand(tokens);
                }
            }
        }
    }

    // ---------- Tokenizer (handles single/double quotes, basic) ----------
    static List<String> tokenize(String line) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;
        boolean hasToken = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);

            if (inSingleQuotes) {
                if (c == '\'') {
                    inSingleQuotes = false;
                } else {
                    current.append(c);
                }
                continue;
            }

            if (inDoubleQuotes) {
                if (c == '"') {
                    inDoubleQuotes = false;
                } else if (c == '\\' && i + 1 < line.length()
                        && (line.charAt(i + 1) == '"' || line.charAt(i + 1) == '\\' || line.charAt(i + 1) == '$')) {
                    current.append(line.charAt(i + 1));
                    i++;
                } else {
                    current.append(c);
                }
                continue;
            }

            if (c == '\'') {
                inSingleQuotes = true;
                hasToken = true;
            } else if (c == '"') {
                inDoubleQuotes = true;
                hasToken = true;
            } else if (c == '\\' && i + 1 < line.length()) {
                current.append(line.charAt(i + 1));
                i++;
                hasToken = true;
            } else if (c == '|') {
                if (hasToken) {
                    tokens.add(current.toString());
                    current.setLength(0);
                    hasToken = false;
                }
                tokens.add("|");
            } else if (Character.isWhitespace(c)) {
                if (hasToken) {
                    tokens.add(current.toString());
                    current.setLength(0);
                    hasToken = false;
                }
            } else {
                current.append(c);
                hasToken = true;
            }
        }

        if (hasToken) {
            tokens.add(current.toString());
        }

        return tokens;
    }

    // ---------- Builtins ----------
    static void handleCd(List<String> tokens) {
        String path = tokens.size() > 1 ? tokens.get(1) : System.getProperty("user.home");

        if (path.equals("~")) {
            path = System.getProperty("user.home");
        }

        File dir = new File(path);
        if (!dir.isAbsolute()) {
            dir = new File(System.getProperty("user.dir"), path);
        }

        if (dir.exists() && dir.isDirectory()) {
            System.setProperty("user.dir", dir.getAbsolutePath());
        } else {
            System.out.println("cd: " + path + ": No such file or directory");
        }
    }

    static void handleType(List<String> tokens) {
        if (tokens.size() < 2) return;
        String target = tokens.get(1);
        List<String> builtins = Arrays.asList("echo", "exit", "type", "pwd", "cd");

        if (builtins.contains(target)) {
            System.out.println(target + " is a shell builtin");
            return;
        }

        String pathEnv = System.getenv("PATH");
        if (pathEnv != null) {
            for (String dir : pathEnv.split(File.pathSeparator)) {
                File f = new File(dir, target);
                if (f.isFile() && f.canExecute()) {
                    System.out.println(target + " is " + f.getAbsolutePath());
                    return;
                }
            }
        }
        System.out.println(target + ": not found");
    }

    // ---------- External command execution ----------
    static void runSingleCommand(List<String> tokens) {
        try {
            ProcessBuilder pb = new ProcessBuilder(tokens);
            pb.directory(new File(System.getProperty("user.dir")));
            pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
            pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
            pb.redirectError(ProcessBuilder.Redirect.INHERIT);
            Process process = pb.start();
            process.waitFor();
        } catch (IOException e) {
            System.out.println(tokens.get(0) + ": command not found");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // ---------- Pipeline execution ----------
    static void runPipeline(List<String> cmd1, List<String> cmd2) {
        try {
            File workDir = new File(System.getProperty("user.dir"));

            List<ProcessBuilder> builders = new ArrayList<>();

            ProcessBuilder pb1 = new ProcessBuilder(cmd1);
            pb1.directory(workDir);
            pb1.redirectInput(ProcessBuilder.Redirect.INHERIT);
            pb1.redirectError(ProcessBuilder.Redirect.INHERIT);
            builders.add(pb1);

            ProcessBuilder pb2 = new ProcessBuilder(cmd2);
            pb2.directory(workDir);
            pb2.redirectOutput(ProcessBuilder.Redirect.INHERIT);
            pb2.redirectError(ProcessBuilder.Redirect.INHERIT);
            builders.add(pb2);

            List<Process> processes = ProcessBuilder.startPipeline(builders);

            for (Process p : processes) {
                p.waitFor();
            }
        } catch (IOException e) {
            System.out.println(cmd1.get(0) + ": command not found");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}