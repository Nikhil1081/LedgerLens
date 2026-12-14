package com.ledgerlens.retrieval;

import java.util.UUID;

public record RetrievedChunk(long chunkId, UUID documentId, String filename, int page, String content, double similarity) {
}
