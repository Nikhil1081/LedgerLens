package com.ledgerlens.chat;

import com.ledgerlens.ai.ChatModel;
import com.ledgerlens.ai.GroundedPrompt;
import com.ledgerlens.ai.SourceExcerpt;
import com.ledgerlens.retrieval.RetrievalService;
import com.ledgerlens.retrieval.RetrievedChunk;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;

/** Retrieve -> prompt with numbered sources -> verify citations. Shared by chat and transaction explanations. */
@Service
public class GroundedAnswerService {

    static final String NOT_FOUND_MESSAGE =
            "I couldn't find this in the uploaded policy documents. Try rephrasing, or check that the relevant policy has been uploaded.";

    private final RetrievalService retrieval;
    private final ChatModel model;

    public GroundedAnswerService(RetrievalService retrieval, ChatModel model) {
        this.retrieval = retrieval;
        this.model = model;
    }

    public GroundedAnswer answer(String retrievalQuery, String question) {
        long start = System.nanoTime();
        List<RetrievedChunk> chunks = retrieval.retrieve(retrievalQuery);
        if (chunks.isEmpty()) {
            return new GroundedAnswer(NOT_FOUND_MESSAGE, false, false, List.of(), elapsedMs(start));
        }

        Map<String, RetrievedChunk> byLabel = new LinkedHashMap<>();
        List<SourceExcerpt> excerpts = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            String label = "S" + (i + 1);
            RetrievedChunk c = chunks.get(i);
            byLabel.put(label, c);
            excerpts.add(new SourceExcerpt(label, c.filename(), c.page(), c.content()));
        }

        String raw = model.generate(new GroundedPrompt(question, excerpts)).strip();
        if (raw.isEmpty() || raw.startsWith(ChatModel.NOT_FOUND)) {
            return new GroundedAnswer(NOT_FOUND_MESSAGE, false, false, List.of(), elapsedMs(start));
        }

        Set<String> cited = CitationParser.labels(raw);
        List<Citation> citations = cited.stream()
                .filter(byLabel::containsKey)
                .map(label -> toCitation(label, byLabel.get(label)))
                .toList();
        if (citations.isEmpty()) {
            // The model answered without citing anything we gave it: surface the sources it saw, but mark it unverified.
            List<Citation> consulted = byLabel.entrySet().stream().map(e -> toCitation(e.getKey(), e.getValue())).toList();
            return new GroundedAnswer(raw, true, false, consulted, elapsedMs(start));
        }
        return new GroundedAnswer(raw, true, true, citations, elapsedMs(start));
    }

    private static Citation toCitation(String label, RetrievedChunk c) {
        String snippet = c.content().length() > 280 ? c.content().substring(0, 280) + "…" : c.content();
        return new Citation(label, c.documentId(), c.filename(), c.page(), snippet, round(c.similarity()));
    }

    private static double round(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }

    private static long elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }
}
