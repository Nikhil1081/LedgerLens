package com.ledgerlens.ai;

import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.ContentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.ConversationRole;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseRequest;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseResponse;
import software.amazon.awssdk.services.bedrockruntime.model.InferenceConfiguration;
import software.amazon.awssdk.services.bedrockruntime.model.Message;
import software.amazon.awssdk.services.bedrockruntime.model.SystemContentBlock;

/** Calls a Bedrock chat model through the model-agnostic Converse API. */
public class BedrockChatModel implements ChatModel {

    private final BedrockRuntimeClient client;
    private final String modelId;
    private final int maxTokens;

    public BedrockChatModel(BedrockRuntimeClient client, String modelId, int maxTokens) {
        this.client = client;
        this.modelId = modelId;
        this.maxTokens = maxTokens;
    }

    @Override
    public String generate(GroundedPrompt prompt) {
        ConverseResponse response = client.converse(ConverseRequest.builder()
                .modelId(modelId)
                .system(SystemContentBlock.fromText(PromptBuilder.SYSTEM))
                .messages(Message.builder()
                        .role(ConversationRole.USER)
                        .content(ContentBlock.fromText(PromptBuilder.userMessage(prompt)))
                        .build())
                .inferenceConfig(InferenceConfiguration.builder().maxTokens(maxTokens).temperature(0f).build())
                .build());
        StringBuilder sb = new StringBuilder();
        for (ContentBlock block : response.output().message().content()) {
            if (block.text() != null) {
                sb.append(block.text());
            }
        }
        return sb.toString().strip();
    }
}
