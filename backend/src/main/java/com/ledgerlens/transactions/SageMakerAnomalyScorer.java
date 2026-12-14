package com.ledgerlens.transactions;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.sagemakerruntime.SageMakerRuntimeClient;
import software.amazon.awssdk.services.sagemakerruntime.model.InvokeEndpointRequest;

/** Calls the Isolation Forest real-time endpoint deployed from ml/ (contract defined in ml/serving/inference.py). */
public class SageMakerAnomalyScorer implements AnomalyScorer {

    private final SageMakerRuntimeClient client;
    private final ObjectMapper mapper;
    private final String endpointName;

    public SageMakerAnomalyScorer(SageMakerRuntimeClient client, ObjectMapper mapper, String endpointName) {
        this.client = client;
        this.mapper = mapper;
        this.endpointName = endpointName;
    }

    @Override
    public List<AnomalyResult> score(List<TransactionInput> batch) {
        List<Map<String, Object>> instances = batch.stream().map(SageMakerAnomalyScorer::toInstance).toList();
        try {
            String body = mapper.writeValueAsString(Map.of("instances", instances));
            String response = client.invokeEndpoint(InvokeEndpointRequest.builder()
                            .endpointName(endpointName)
                            .contentType("application/json")
                            .accept("application/json")
                            .body(SdkBytes.fromUtf8String(body))
                            .build())
                    .body().asUtf8String();
            JsonNode predictions = mapper.readTree(response).get("predictions");
            if (predictions == null || predictions.size() != batch.size()) {
                throw new IllegalStateException("Anomaly endpoint returned an unexpected number of predictions");
            }
            List<AnomalyResult> out = new ArrayList<>(batch.size());
            for (JsonNode p : predictions) {
                List<String> reasons = new ArrayList<>();
                p.path("reasons").forEach(r -> reasons.add(r.asText()));
                out.add(new AnomalyResult(p.get("score").asDouble(), reasons));
            }
            return out;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to call anomaly endpoint " + endpointName, e);
        }
    }

    @Override
    public String name() {
        return "sagemaker:" + endpointName;
    }

    private static Map<String, Object> toInstance(TransactionInput t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("step", t.step());
        m.put("type", t.type());
        m.put("amount", t.amount());
        m.put("oldbalanceOrg", t.oldBalanceOrig());
        m.put("newbalanceOrig", t.newBalanceOrig());
        m.put("oldbalanceDest", t.oldBalanceDest());
        m.put("newbalanceDest", t.newBalanceDest());
        return m;
    }
}
