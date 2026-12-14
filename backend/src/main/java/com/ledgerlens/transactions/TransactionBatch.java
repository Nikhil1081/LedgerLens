package com.ledgerlens.transactions;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "transaction_batches")
public class TransactionBatch {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String filename;

    @Column(name = "row_count", nullable = false)
    private int rowCount;

    @Column(name = "flagged_count", nullable = false)
    private int flaggedCount;

    @Column(nullable = false, length = 32)
    private String scorer;

    @Column(name = "uploaded_by", length = 64)
    private String uploadedBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected TransactionBatch() {
    }

    public TransactionBatch(UUID id, String filename, int rowCount, int flaggedCount, String scorer, String uploadedBy) {
        this.id = id;
        this.filename = filename;
        this.rowCount = rowCount;
        this.flaggedCount = flaggedCount;
        this.scorer = scorer.length() > 32 ? scorer.substring(0, 32) : scorer;
        this.uploadedBy = uploadedBy;
    }

    public UUID getId() { return id; }
    public String getFilename() { return filename; }
    public int getRowCount() { return rowCount; }
    public int getFlaggedCount() { return flaggedCount; }
    public String getScorer() { return scorer; }
    public String getUploadedBy() { return uploadedBy; }
    public Instant getCreatedAt() { return createdAt; }
}
