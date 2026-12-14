package com.ledgerlens.documents;

import com.ledgerlens.config.LedgerLensProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.services.s3.S3Client;

@Configuration
public class StorageConfig {

    @Bean
    DocumentStorage documentStorage(LedgerLensProperties props, ObjectProvider<S3Client> s3) {
        if (props.isLocal()) {
            return new LocalDocumentStorage(props.storage().localDir());
        }
        return new S3DocumentStorage(s3.getObject(), props.storage().bucket());
    }
}
