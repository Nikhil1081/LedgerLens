package com.ledgerlens.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "ledgerlens")
public record LedgerLensProperties(
        String mode,
        Security security,
        Retrieval retrieval,
        Anomaly anomaly,
        Storage storage) {

    public boolean isLocal() {
        return "local".equalsIgnoreCase(mode);
    }

    public record Security(String jwtSecret, long tokenTtlMinutes,
                           String bootstrapAdminUsername, String bootstrapAdminPassword) {
    }

    public record Retrieval(int topK, double minSimilarity, int embeddingDimensions) {
    }

    public record Anomaly(double flagThreshold, int maxRowsPerUpload, int batchSize) {
    }

    public record Storage(String bucket, String localDir) {
    }
}
