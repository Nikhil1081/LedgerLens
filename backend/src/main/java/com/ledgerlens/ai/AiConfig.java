package com.ledgerlens.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ledgerlens.config.AwsProperties;
import com.ledgerlens.config.LedgerLensProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;

@Configuration
public class AiConfig {

    @Configuration
    @ConditionalOnProperty(name = "ledgerlens.mode", havingValue = "aws", matchIfMissing = true)
    static class Aws {
        @Bean
        EmbeddingClient embeddingClient(BedrockRuntimeClient client, ObjectMapper mapper, AwsProperties aws,
                                        LedgerLensProperties props) {
            return new BedrockEmbeddingClient(client, mapper, aws.bedrock().embeddingModelId(),
                    props.retrieval().embeddingDimensions());
        }

        @Bean
        ChatModel chatModel(BedrockRuntimeClient client, AwsProperties aws) {
            return new BedrockChatModel(client, aws.bedrock().modelId(), aws.bedrock().maxTokens());
        }
    }

    @Configuration
    @ConditionalOnProperty(name = "ledgerlens.mode", havingValue = "local")
    static class Local {
        @Bean
        EmbeddingClient embeddingClient(LedgerLensProperties props) {
            return new HashingEmbeddingClient(props.retrieval().embeddingDimensions());
        }

        @Bean
        ChatModel chatModel() {
            return new ExtractiveChatModel();
        }
    }
}
