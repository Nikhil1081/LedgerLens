package com.ledgerlens.ai;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Local stand-in for the LLM: picks the source sentences that best overlap the question and cites them.
 * Lets the whole pipeline (retrieval, citation parsing, UI) run without AWS. Not meant to be clever.
 */
public class ExtractiveChatModel implements ChatModel {

    private static final int MAX_SENTENCES = 2;

    @Override
    public String generate(GroundedPrompt prompt) {
        Set<String> queryTokens = new HashSet<>(TextTokens.tokenize(prompt.question()));
        if (queryTokens.isEmpty()) {
            return NOT_FOUND;
        }
        // Short questions need ~20% of their terms in a sentence; long prompts (transaction explanations) need 3.
        int requiredHits = (int) Math.min(3, Math.max(1, Math.ceil(0.2 * queryTokens.size())));
        record Candidate(String sentence, String label, double score) {
        }
        List<Candidate> candidates = new ArrayList<>();
        for (SourceExcerpt source : prompt.sources()) {
            for (String sentence : source.content().split("(?<=[.;:])\\s+")) {
                String s = sentence.strip();
                if (s.length() < 20) {
                    continue;
                }
                Set<String> tokens = new HashSet<>(TextTokens.tokenize(s));
                long hits = queryTokens.stream().filter(tokens::contains).count();
                if (hits >= requiredHits) {
                    candidates.add(new Candidate(s, source.label(), (double) hits / queryTokens.size()));
                }
            }
        }
        if (candidates.isEmpty()) {
            return NOT_FOUND;
        }
        candidates.sort(Comparator.comparingDouble(Candidate::score).reversed());
        StringBuilder answer = new StringBuilder();
        for (Candidate c : candidates.subList(0, Math.min(MAX_SENTENCES, candidates.size()))) {
            String sentence = c.sentence().replaceAll("[.;:]$", "");
            answer.append(sentence).append(" [").append(c.label()).append("]. ");
        }
        return answer.toString().strip();
    }
}
