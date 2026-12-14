package com.ledgerlens.retrieval;

import com.ledgerlens.ai.EmbeddingClient;
import com.ledgerlens.config.LedgerLensProperties;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class RetrievalService {

    private final EmbeddingClient embeddings;
    private final PolicyChunkRepository chunks;
    private final LedgerLensProperties.Retrieval config;

    public RetrievalService(EmbeddingClient embeddings, PolicyChunkRepository chunks, LedgerLensProperties props) {
        this.embeddings = embeddings;
        this.chunks = chunks;
        this.config = props.retrieval();
    }

    /** Top-k chunks above the similarity cutoff, best first. Empty means "nothing relevant in the policies". */
    public List<RetrievedChunk> retrieve(String query) {
        float[] vector = embeddings.embed(query);
        return chunks.findNearest(vector, config.topK()).stream()
                .filter(c -> c.similarity() >= config.minSimilarity())
                .toList();
    }
}
