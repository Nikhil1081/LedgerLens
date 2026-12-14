package com.ledgerlens.ai;

public interface EmbeddingClient {

    /** Returns an L2-normalised embedding of the configured dimension. */
    float[] embed(String text);
}
