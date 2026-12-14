package com.ledgerlens.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "aws")
public record AwsProperties(String region, Bedrock bedrock, Sagemaker sagemaker) {

    public record Bedrock(String modelId, String embeddingModelId, int maxTokens) {
    }

    public record Sagemaker(String anomalyEndpoint) {
    }
}
