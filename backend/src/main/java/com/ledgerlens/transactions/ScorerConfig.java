package com.ledgerlens.transactions;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ledgerlens.config.AwsProperties;
import com.ledgerlens.config.LedgerLensProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.services.sagemakerruntime.SageMakerRuntimeClient;

@Configuration
public class ScorerConfig {

    @Bean
    AnomalyScorer anomalyScorer(LedgerLensProperties props, AwsProperties aws, ObjectMapper mapper,
                                ObjectProvider<SageMakerRuntimeClient> sagemaker) {
        if (props.isLocal()) {
            return new RuleBasedAnomalyScorer();
        }
        return new SageMakerAnomalyScorer(sagemaker.getObject(), mapper, aws.sagemaker().anomalyEndpoint());
    }
}
