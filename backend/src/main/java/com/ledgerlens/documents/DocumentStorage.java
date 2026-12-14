package com.ledgerlens.documents;

import java.io.IOException;
import java.io.InputStream;

/** Where uploaded policy PDFs go. In AWS mode an S3 put triggers the ingestion Lambda. */
public interface DocumentStorage {

    void put(String key, InputStream content, long size, String contentType) throws IOException;

    void delete(String key) throws IOException;

    /** Human-readable note returned to the uploader about what happens next. */
    String ingestionHint();
}
