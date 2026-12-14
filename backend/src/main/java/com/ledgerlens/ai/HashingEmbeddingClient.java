package com.ledgerlens.ai;

import java.nio.charset.StandardCharsets;

/**
 * Deterministic feature-hashing embedding for local development and tests (no AWS).
 * Each token is hashed with 32-bit FNV-1a; the low bits pick a dimension and bit 31 picks the sign.
 * Mirrors ingestion/ledgerlens_ingest/hashing.py exactly.
 */
public class HashingEmbeddingClient implements EmbeddingClient {

    private final int dimensions;

    public HashingEmbeddingClient(int dimensions) {
        this.dimensions = dimensions;
    }

    @Override
    public float[] embed(String text) {
        double[] acc = new double[dimensions];
        for (String token : TextTokens.tokenize(text)) {
            long h = fnv1a32(token);
            int index = (int) (h % dimensions);
            double sign = ((h >>> 31) & 1L) == 1L ? -1.0 : 1.0;
            acc[index] += sign;
        }
        double norm = 0;
        for (double v : acc) {
            norm += v * v;
        }
        norm = Math.sqrt(norm);
        float[] out = new float[dimensions];
        if (norm == 0) {
            return out;
        }
        for (int i = 0; i < dimensions; i++) {
            out[i] = (float) (acc[i] / norm);
        }
        return out;
    }

    static long fnv1a32(String s) {
        long hash = 0x811C9DC5L;
        for (byte b : s.getBytes(StandardCharsets.UTF_8)) {
            hash ^= (b & 0xFF);
            hash = (hash * 0x01000193L) & 0xFFFFFFFFL;
        }
        return hash;
    }
}
