import java.io.*;
import java.util.*;

public class Main {
    static List<String> builtins =
            Arrays.asList("echo", "exit", "type", "pwd", "cd", "complete", "jobs");
    static Map<String, String> completions = new HashMap<>();
    static int jobCounter = 0;
    static List<Job> jobs = new ArrayList<>();

    static class Job {
        int number;
        long pid;
        String command;
        String status;
        Process process;

        Job(int number, long pid, String command, String status, Process process) {
            this.number = number;
            this.pid = pid;
            this.command = command;
            this.status = status;
            this.process = process;
        }
    }

    public static void main(String[] args) throws Exception {
        ProcessBuilder pb2 =
                new ProcessBuilder("/bin/sh", "-c", "stty -echo -icanon min 1 < /dev/tty");
        pb2.inheritIO();
        pb2.start().waitFor();

        StringBuilder current = new StringBuilder();

        while (true) {
            System.out.print("$ ");
            System.out.flush();
            current.setLength(0);
            int tabCount = 0;

            while (true) {
                int c = System.in.read();
                if (c == '\n' || c == '\r') {
                    System.out.println();
                    tabCount = 0;
                    break;
                } else if (c == 9) {
                    String input = current.toString();
                    int lastSpace = input.lastIndexOf(' ');

                    if (lastSpace == -1) {
                        List<String> matches = findAllCompletions(input);
                        Collections.sort(matches);
                        if (matches.size() == 0) {
                            System.out.print("\007");
                            System.out.flush();
                            tabCount = 0;
                        } else if (matches.size() == 1) {
                            System.out.print("\r$ " + matches.get(0) + " ");
                            System.out.flush();
                            current = new StringBuilder(matches.get(0) + " ");
                            tabCount = 0;
                        } else {
                            String lcp = longestCommonPrefix(matches);
                            if (lcp.length() > input.length()) {
                                System.out.print("\r$ " + lcp);
                                System.out.flush();
                                current = new StringBuilder(lcp);
                                tabCount = 0;
                            } else {
                                tabCount++;
                                if (tabCount == 1) {
                                    System.out.print("\007");
                                    System.out.flush();
                                } else {
                                    System.out.println();
                                    System.out.println(String.join("  ", matches));
                                    System.out.print("$ " + input);
                                    System.out.flush();
                                    tabCount = 0;
                                }
                            }
                        }
                    } else {
                        String cmdPrefix = input.substring(0, lastSpace + 1);
                        String partial = input.substring(lastSpace + 1);
                        String firstWord = input.trim().split(" ")[0];
                        String[] inputWords = input.trim().split(" ");
                        String prevWord =
                                inputWords.length >= 2
                                        ? inputWords[inputWords.length - 2]
                                        : firstWord;

                        if (completions.containsKey(firstWord)) {
                            String scriptPath = completions.get(firstWord);
                            try {
                                ProcessBuilder scriptPb =
                                        new ProcessBuilder(
                                                scriptPath, firstWord, partial, prevWord);
                                scriptPb.environment().put("COMP_LINE", input);
                                scriptPb.environment()
                                        .put("COMP_POINT", String.valueOf(input.length()));
                                scriptPb.redirectErrorStream(true);
                                Process scriptProcess = scriptPb.start();
                                BufferedReader reader =
                                        new BufferedReader(
                                                new InputStreamReader(
                                                        scriptProcess.getInputStream()));
                                List<String> candidates = new ArrayList<>();
                                String line;
                                while ((line = reader.readLine()) != null) {
                                    if (!line.isEmpty()) candidates.add(line.trim());
                                }
                                scriptProcess.waitFor();
                                Collections.sort(candidates);

                                if (candidates.size() == 1) {
                                    String completed = cmdPrefix + candidates.get(0) + " ";
                                    System.out.print("\r$ " + completed);
                                    System.out.flush();
                                    current = new StringBuilder(completed);
                                    tabCount = 0;
                                } else if (candidates.size() > 1) {
                                    String lcp = longestCommonPrefix(candidates);
                                    if (lcp.length() > partial.length()) {
                                        String completed = cmdPrefix + lcp;
                                        System.out.print("\r$ " + completed);
                                        System.out.flush();
                                        current = new StringBuilder(completed);
                                        tabCount = 0;
                                    } else {
                                        tabCount++;
                                        if (tabCount == 1) {
                                            System.out.print("\007");
                                            System.out.flush();
                                        } else {
                                            System.out.println();
                                            System.out.println(String.join("  ", candidates));
                                            System.out.print("$ " + input);
                                            System.out.flush();
                                            tabCount = 0;
                                        }
                                    }
                                } else {
                                    System.out.print("\007");
                                    System.out.flush();
                                    tabCount = 0;
                                }
                            } catch (Exception e) {
                                System.out.print("\007");
                                System.out.flush();
                                tabCount = 0;
                            }
                        } else {
                            List<String> matches = findFileCompletions(partial);
                            Collections.sort(matches);
                            if (matches.size() == 0) {
                                System.out.print("\007");
                                System.out.flush();
                                tabCount = 0;
                            } else if (matches.size() == 1) {
                                String match = matches.get(0);
                                File matchFile = resolveFile(partial, match);
                                String suffix = matchFile.isDirectory() ? "/" : " ";
                                String completed = cmdPrefix + match + suffix;
                                System.out.print("\r$ " + completed);
                                System.out.flush();
                                current = new StringBuilder(completed);
                                tabCount = 0;
                            } else {
                                String lcp = longestCommonPrefix(matches);
                                if (lcp.length() > partial.length()) {
                                    String completed = cmdPrefix + lcp;
                                    System.out.print("\r$ " + completed);
                                    System.out.flush();
                                    current = new StringBuilder(completed);
                                    tabCount = 0;
                                } else {
                                    tabCount++;
                                    if (tabCount == 1) {
                                        System.out.print("\007");
                                        System.out.flush();
                                    } else {
                                        System.out.println();
                                        List<String> display = new ArrayList<>();
                                        for (String m : matches) {
                                            File f = resolveFile(partial, m);
                                            display.add(f.isDirectory() ? m + "/" : m);
                                        }
                                        System.out.println(String.join("  ", display));
                                        System.out.print("$ " + input);
                                        System.out.flush();
                                        tabCount = 0;
                                    }
                                }
                            }
                        }
                    }
                } else if (c == 127) {
                    if (current.length() > 0) {
                        current.deleteCharAt(current.length() - 1);
                        System.out.print("\b \b");
                        System.out.flush();
                    }
                    tabCount = 0;
                } else {
                    current.append((char) c);
                    System.out.print((char) c);
                    System.out.flush();
                    tabCount = 0;
                }
            }

            String input = current.toString().trim();
            if (input.isEmpty()) continue;

            String stdoutFile = null;
            String stderrFile = null;
            boolean appendStdout = false;
            boolean appendStderr = false;

            List<String> tokens = tokenize(input);
            List<String> cmdTokens = new ArrayList<>();
            for (int i = 0; i < tokens.size(); i++) {
                String t = tokens.get(i);
                if ((t.equals(">") || t.equals("1>")) && i + 1 < tokens.size()) {
                    stdoutFile = tokens.get(++i);
                } else if ((t.equals(">>") || t.equals("1>>")) && i + 1 < tokens.size()) {
                    stdoutFile = tokens.get(++i);
                    appendStdout = true;
                } else if (t.equals("2>") && i + 1 < tokens.size()) {
                    stderrFile = tokens.get(++i);
                } else if (t.equals("2>>") && i + 1 < tokens.size()) {
                    stderrFile = tokens.get(++i);
                    appendStderr = true;
                } else {
                    cmdTokens.add(t);
                }
            }

            if (cmdTokens.isEmpty()) continue;
            String cmdName = cmdTokens.get(0);
            String[] cmdParts = cmdTokens.toArray(new String[0]);

            if (cmdName.equals("complete")) {
                if (cmdParts.length >= 4 && cmdParts[1].equals("-C")) {
                    completions.put(cmdParts[3], cmdParts[2]);
                } else if (cmdParts.length >= 3 && cmdParts[1].equals("-p")) {
                    String cmd = cmdParts[2];
                    if (completions.containsKey(cmd)) {
                        System.out.println("complete -C '" + completions.get(cmd) + "' " + cmd);
                    } else {
                        System.out.println("complete: " + cmd + ": no completion specification");
                    }
                } else if (cmdParts.length >= 3 && cmdParts[1].equals("-r")) {
                    // Remove the completion rule silently; no output even if not found
                    completions.remove(cmdParts[2]);
                }
            } else if (cmdName.equals("jobs")) {
                // Poll each job; flip to Done if the process has exited (non-blocking check)
                for (Job job : jobs) {
                    if (job.status.equals("Running") && !job.process.isAlive()) {
                        job.status = "Done";
                    }
                }

                List<Job> sorted = new ArrayList<>(jobs);
                sorted.sort((a, b) -> Integer.compare(a.number, b.number));

                int maxNum = -1, secondMaxNum = -1;
                for (Job job : sorted) {
                    if (job.number > maxNum) {
                        secondMaxNum = maxNum;
                        maxNum = job.number;
                    } else if (job.number > secondMaxNum) {
                        secondMaxNum = job.number;
                    }
                }

                for (Job job : sorted) {
                    String marker =
                            (job.number == maxNum) ? "+" : (job.number == secondMaxNum) ? "-" : " ";
                    String displayCommand =
                            job.status.equals("Running") ? job.command + " &" : job.command;
                    System.out.println(
                            "["
                                    + job.number
                                    + "]"
                                    + marker
                                    + "  "
                                    + String.format("%-24s", job.status)
                                    + displayCommand);
                }

                // Reap: remove jobs that were just shown as Done
                jobs.removeIf(job -> job.status.equals("Done"));
            } else if (cmdName.equals("exit")) {
                System.exit(0);
            } else if (cmdName.equals("echo")) {
                StringBuilder msg = new StringBuilder();
                for (int i = 1; i < cmdParts.length; i++) {
                    if (i > 1) msg.append(" ");
                    msg.append(cmdParts[i]);
                }
                PrintStream out = getOutStream(stdoutFile, appendStdout);
                out.println(msg.toString());
                if (out != System.out) out.close();
                createFile(stderrFile, appendStderr);
            } else if (cmdName.equals("type")) {
                if (cmdParts.length < 2) continue;
                String cmd = cmdParts[1];
                PrintStream out = getOutStream(stdoutFile, appendStdout);
                if (builtins.contains(cmd)) {
                    out.println(cmd + " is a shell builtin");
                } else {
                    String found = findInPath(cmd);
                    if (found != null) {
                        out.println(cmd + " is " + found);
                    } else {
                        out.println(cmd + ": not found");
                    }
                }
                if (out != System.out) out.close();
                createFile(stderrFile, appendStderr);
            } else if (cmdName.equals("pwd")) {
                PrintStream out = getOutStream(stdoutFile, appendStdout);
                out.println(System.getProperty("user.dir"));
                if (out != System.out) out.close();
                createFile(stderrFile, appendStderr);
            } else if (cmdName.equals("cd")) {
                String path = cmdParts.length > 1 ? cmdParts[1] : System.getenv("HOME");
                if (path.equals("~")) path = System.getenv("HOME");
                File dir = new File(path);
                if (!dir.isAbsolute()) {
                    dir = new File(System.getProperty("user.dir"), path);
                }
                if (dir.exists() && dir.isDirectory()) {
                    System.setProperty("user.dir", dir.getCanonicalPath());
                } else {
                    System.err.println("cd: " + path + ": No such file or directory");
                }
            } else {
                boolean runInBackground = false;
                if (cmdTokens.size() > 0 && cmdTokens.get(cmdTokens.size() - 1).equals("&")) {
                    runInBackground = true;
                    cmdTokens.remove(cmdTokens.size() - 1);
                    cmdParts = cmdTokens.toArray(new String[0]);
                    if (cmdParts.length > 0) cmdName = cmdParts[0];
                }
                String execPath = findInPath(cmdName);
                if (execPath != null || new File(cmdName).exists()) {
                    ProcessBuilder procBuilder = new ProcessBuilder(cmdParts);
                    procBuilder.directory(new File(System.getProperty("user.dir")));
                    if (stdoutFile != null) {
                        File f = new File(stdoutFile);
                        if (f.getParentFile() != null) f.getParentFile().mkdirs();
                        procBuilder.redirectOutput(
                                appendStdout
                                        ? ProcessBuilder.Redirect.appendTo(f)
                                        : ProcessBuilder.Redirect.to(f));
                    } else {
                        procBuilder.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                    }
                    if (stderrFile != null) {
                        File f = new File(stderrFile);
                        if (f.getParentFile() != null) f.getParentFile().mkdirs();
                        procBuilder.redirectError(
                                appendStderr
                                        ? ProcessBuilder.Redirect.appendTo(f)
                                        : ProcessBuilder.Redirect.to(f));
                    } else {
                        procBuilder.redirectError(ProcessBuilder.Redirect.INHERIT);
                    }
                    Process proc = procBuilder.start();
                    if (runInBackground) {
                        jobCounter++;
                        String commandStr = String.join(" ", cmdTokens);
                        jobs.add(new Job(jobCounter, proc.pid(), commandStr, "Running", proc));
                        System.out.println("[" + jobCounter + "] " + proc.pid());
                    } else {
                        proc.waitFor();
                    }
                } else {
                    System.out.println(cmdName + ": command not found");
                }
            }
        }
    }

    static File resolveFile(String partial, String match) {
        int lastSlash = partial.lastIndexOf('/');
        if (lastSlash == -1) {
            return new File(System.getProperty("user.dir"), match);
        } else {
            String dirPart = partial.substring(0, lastSlash + 1);
            File d = new File(dirPart);
            if (!d.isAbsolute()) {
                d = new File(System.getProperty("user.dir"), dirPart);
            }
            int matchSlash = match.lastIndexOf('/');
            String matchName = matchSlash == -1 ? match : match.substring(matchSlash + 1);
            return new File(d, matchName);
        }
    }

    static List<String> findFileCompletions(String partial) {
        List<String> matches = new ArrayList<>();
        String dirPath;
        String prefix;
        int lastSlash = partial.lastIndexOf('/');
        if (lastSlash == -1) {
            dirPath = System.getProperty("user.dir");
            prefix = partial;
        } else {
            String partialDir = partial.substring(0, lastSlash + 1);
            prefix = partial.substring(lastSlash + 1);
            File d = new File(partialDir);
            if (!d.isAbsolute()) {
                d = new File(System.getProperty("user.dir"), partialDir);
            }
            dirPath = d.getAbsolutePath();
        }
        File dir = new File(dirPath);
        if (!dir.exists() || !dir.isDirectory()) return matches;
        File[] files = dir.listFiles();
        if (files == null) return matches;
        for (File f : files) {
            if (f.getName().startsWith(prefix)) {
                if (lastSlash == -1) {
                    matches.add(f.getName());
                } else {
                    matches.add(partial.substring(0, lastSlash + 1) + f.getName());
                }
            }
        }
        return matches;
    }

    static String longestCommonPrefix(List<String> strs) {
        if (strs.isEmpty()) return "";
        String prefix = strs.get(0);
        for (String s : strs) {
            while (!s.startsWith(prefix)) {
                prefix = prefix.substring(0, prefix.length() - 1);
                if (prefix.isEmpty()) return "";
            }
        }
        return prefix;
    }

    static List<String> findAllCompletions(String partial) {
        List<String> matches = new ArrayList<>();
        for (String b : builtins) {
            if (b.startsWith(partial)) matches.add(b);
        }
        String pathEnv = System.getenv("PATH");
        if (pathEnv != null) {
            for (String dir : pathEnv.split(File.pathSeparator)) {
                File d = new File(dir);
                if (!d.exists() || !d.isDirectory()) continue;
                File[] files = d.listFiles();
                if (files == null) continue;
                for (File f : files) {
                    if (f.getName().startsWith(partial)
                            && f.canExecute()
                            && !matches.contains(f.getName())) {
                        matches.add(f.getName());
                    }
                }
            }
        }
        return matches;
    }

    static List<String> tokenize(String input) {
        List<String> tokens = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (i < input.length()) {
            char c = input.charAt(i);
            if (c == '\'') {
                i++;
                while (i < input.length() && input.charAt(i) != '\'') {
                    sb.append(input.charAt(i));
                    i++;
                }
                i++;
            } else if (c == '"') {
                i++;
                while (i < input.length() && input.charAt(i) != '"') {
                    char dc = input.charAt(i);
                    if (dc == '\\' && i + 1 < input.length()) {
                        char next = input.charAt(i + 1);
                        if (next == '"' || next == '\\' || next == '$' || next == '`') {
                            sb.append(next);
                            i += 2;
                        } else {
                            sb.append(dc);
                            i++;
                        }
                    } else {
                        sb.append(dc);
                        i++;
                    }
                }
                i++;
            } else if (c == '\\') {
                if (i + 1 < input.length()) {
                    sb.append(input.charAt(i + 1));
                    i += 2;
                } else {
                    i++;
                }
            } else if (c == ' ') {
                if (sb.length() > 0) {
                    tokens.add(sb.toString());
                    sb.setLength(0);
                }
                i++;
            } else {
                sb.append(c);
                i++;
            }
        }
        if (sb.length() > 0) tokens.add(sb.toString());
        return tokens;
    }

    static PrintStream getOutStream(String file, boolean append) throws Exception {
        if (file == null) return System.out;
        File f = new File(file);
        if (f.getParentFile() != null) f.getParentFile().mkdirs();
        return new PrintStream(new FileOutputStream(f, append));
    }

    static void createFile(String file, boolean append) throws Exception {
        if (file == null) return;
        File f = new File(file);
        if (f.getParentFile() != null) f.getParentFile().mkdirs();
        if (!append || !f.exists()) {
            new FileOutputStream(f, append).close();
        }
    }

    static String findInPath(String command) {
        String pathEnv = System.getenv("PATH");
        if (pathEnv == null) return null;
        for (String dir : pathEnv.split(File.pathSeparator)) {
            File file = new File(dir, command);
            if (file.exists() && file.canExecute()) {
                return file.getAbsolutePath();
            }
        }
        return null;
    }
}
