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