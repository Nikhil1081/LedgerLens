package com.ledgerlens.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tokenizer shared by the local hashing embedder and the extractive answerer.
 * Must stay identical to ingestion/ledgerlens_ingest/hashing.py so locally ingested vectors match query vectors.
 */
public final class TextTokens {

    private static final Pattern TOKEN = Pattern.compile("[a-z0-9]+");

    static final Set<String> STOPWORDS = Set.of(
            "a", "an", "and", "are", "as", "at", "be", "by", "can", "do", "does", "for", "from", "how", "i",
            "if", "in", "is", "it", "its", "may", "must", "of", "on", "or", "our", "shall", "should", "that",
            "the", "their", "this", "to", "was", "we", "what", "when", "where", "which", "who", "will", "with",
            "within", "you", "your");

    private TextTokens() {
    }

    public static List<String> tokenize(String text) {
        List<String> out = new ArrayList<>();
        Matcher m = TOKEN.matcher(text.toLowerCase(Locale.ROOT));
        while (m.find()) {
            String t = m.group();
            if (STOPWORDS.contains(t)) {
                continue;
            }
            out.add(normalize(t));
        }
        return out;
    }

    /** Very light plural folding: "limits" -> "limit", but keep "address", "business". */
    static String normalize(String token) {
        if (token.length() > 4 && token.endsWith("s") && !token.endsWith("ss")) {
            return token.substring(0, token.length() - 1);
        }
        return token;
    }
}
