package com.ledgerlens.documents;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "policy_documents")
public class PolicyDocument {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String filename;

    @Column(name = "storage_key", nullable = false, unique = true, length = 512)
    private String storageKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private DocumentStatus status;

    @Column(name = "page_count")
    private Integer pageCount;

    @Column(name = "chunk_count")
    private Integer chunkCount;

    @Column(columnDefinition = "text")
    private String error;

    @Column(name = "uploaded_by", length = 64)
    private String uploadedBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PolicyDocument() {
    }

    public PolicyDocument(UUID id, String filename, String storageKey, String uploadedBy) {
        this.id = id;
        this.filename = filename;
        this.storageKey = storageKey;
        this.uploadedBy = uploadedBy;
        this.status = DocumentStatus.PENDING;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public UUID getId() { return id; }
    public String getFilename() { return filename; }
    public String getStorageKey() { return storageKey; }
    public DocumentStatus getStatus() { return status; }
    public Integer getPageCount() { return pageCount; }
    public Integer getChunkCount() { return chunkCount; }
    public String getError() { return error; }
    public String getUploadedBy() { return uploadedBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
