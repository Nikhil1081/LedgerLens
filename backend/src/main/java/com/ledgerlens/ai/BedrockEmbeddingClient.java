package com.ledgerlens.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.InvokeModelRequest;
import software.amazon.awssdk.services.bedrockruntime.model.InvokeModelResponse;

/** Amazon Titan Text Embeddings V2 via Bedrock. Same model and settings as the ingestion Lambda. */
public class BedrockEmbeddingClient implements EmbeddingClient {

    private final BedrockRuntimeClient client;
    private final ObjectMapper mapper;
    private final String modelId;
    private final int dimensions;

    public BedrockEmbeddingClient(BedrockRuntimeClient client, ObjectMapper mapper, String modelId, int dimensions) {
        this.client = client;
        this.mapper = mapper;
        this.modelId = modelId;
        this.dimensions = dimensions;
    }

    @Override
    public float[] embed(String text) {
        try {
            String body = mapper.writeValueAsString(Map.of("inputText", text, "dimensions", dimensions, "normalize", true));
            InvokeModelResponse response = client.invokeModel(InvokeModelRequest.builder()
                    .modelId(modelId)
                    .contentType("application/json")
                    .accept("application/json")
                    .body(SdkBytes.fromUtf8String(body))
                    .build());
            JsonNode embedding = mapper.readTree(response.body().asUtf8String()).get("embedding");
            float[] out = new float[embedding.size()];
            for (int i = 0; i < out.length; i++) {
                out[i] = (float) embedding.get(i).asDouble();
            }
            return out;
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Failed to call Bedrock embeddings", e);
        }
    }
}
