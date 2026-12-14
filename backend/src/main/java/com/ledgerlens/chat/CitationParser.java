package com.ledgerlens.chat;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Extracts citation labels such as [S1] or [S1, S3] from a model answer, in order of first use. */
public final class CitationParser {

    private static final Pattern GROUP = Pattern.compile("\\[(S\\d+(?:\\s*,\\s*S\\d+)*)]");
    private static final Pattern LABEL = Pattern.compile("S\\d+");

    private CitationParser() {
    }

    public static Set<String> labels(String answer) {
        Set<String> out = new LinkedHashSet<>();
        Matcher group = GROUP.matcher(answer);
        while (group.find()) {
            Matcher label = LABEL.matcher(group.group(1));
            while (label.find()) {
                out.add(label.group());
            }
        }
        return out;
    }
}
