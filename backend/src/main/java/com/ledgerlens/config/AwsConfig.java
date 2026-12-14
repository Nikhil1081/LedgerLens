package com.ledgerlens.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.sagemakerruntime.SageMakerRuntimeClient;

/** AWS SDK clients, created only in aws mode. Credentials come from the default chain (EC2 instance role in production). */
@Configuration
@ConditionalOnProperty(name = "ledgerlens.mode", havingValue = "aws", matchIfMissing = true)
public class AwsConfig {

    @Bean
    BedrockRuntimeClient bedrockRuntimeClient(AwsProperties aws) {
        return BedrockRuntimeClient.builder().region(Region.of(aws.region())).build();
    }

    @Bean
    SageMakerRuntimeClient sageMakerRuntimeClient(AwsProperties aws) {
        return SageMakerRuntimeClient.builder().region(Region.of(aws.region())).build();
    }

    @Bean
    S3Client s3Client(AwsProperties aws) {
        return S3Client.builder().region(Region.of(aws.region())).build();
    }
}
