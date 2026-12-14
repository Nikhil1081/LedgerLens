package com.ledgerlens.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

class HashingEmbeddingClientTest {

    private final HashingEmbeddingClient client = new HashingEmbeddingClient(1024);

    @Test
    void matchesPythonImplementation() {
        // Expected values produced by ingestion/ledgerlens_ingest/hashing.py (see ingestion/tests/test_hashing.py).
        assertThat(HashingEmbeddingClient.fnv1a32("daily")).isEqualTo(3929933598L);
        assertThat(HashingEmbeddingClient.fnv1a32("account")).isEqualTo(693094236L);

        float[] v = client.embed("What is the daily transfer limit for retail accounts?");
        Map<Integer, Float> nonZero = new TreeMap<>();
        for (int i = 0; i < v.length; i++) {
            if (v[i] != 0f) {
                nonZero.put(i, v[i]);
            }
        }
        assertThat(nonZero).containsOnlyKeys(162, 308, 798, 860, 902);
        assertThat(nonZero.get(162)).isCloseTo(-0.447214f, within(1e-5f));
        assertThat(nonZero.get(308)).isCloseTo(0.447214f, within(1e-5f));
        assertThat(nonZero.get(798)).isCloseTo(-0.447214f, within(1e-5f));
    }

    @Test
    void isUnitLengthAndDeterministic() {
        float[] a = client.embed("Suspicious activity reports must be filed within 7 days.");
        float[] b = client.embed("Suspicious activity reports must be filed within 7 days.");
        assertThat(a).containsExactly(b);
        double norm = 0;
        for (float x : a) {
            norm += x * x;
        }
        assertThat(norm).isCloseTo(1.0, within(1e-5));
    }

    @Test
    void emptyTextGivesZeroVector() {
        assertThat(client.embed("the of and")).containsOnly(0f);
    }

    @Test
    void tokenizerDropsStopwordsAndFoldsPlurals() {
        assertThat(TextTokens.tokenize("What are the limits for business addresses?"))
                .containsExactly("limit", "business", "addresse");
    }
}
