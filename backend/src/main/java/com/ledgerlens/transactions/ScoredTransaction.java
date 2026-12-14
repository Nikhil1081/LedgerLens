package com.ledgerlens.transactions;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "transactions")
public class ScoredTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "batch_id", nullable = false)
    private UUID batchId;

    @Column(nullable = false)
    private int step;

    @Column(nullable = false, length = 16)
    private String type;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    @Column(name = "name_orig", nullable = false, length = 32)
    private String nameOrig;

    @Column(name = "old_balance_orig", nullable = false, precision = 18, scale = 2)
    private BigDecimal oldBalanceOrig;

    @Column(name = "new_balance_orig", nullable = false, precision = 18, scale = 2)
    private BigDecimal newBalanceOrig;

    @Column(name = "name_dest", nullable = false, length = 32)
    private String nameDest;

    @Column(name = "old_balance_dest", nullable = false, precision = 18, scale = 2)
    private BigDecimal oldBalanceDest;

    @Column(name = "new_balance_dest", nullable = false, precision = 18, scale = 2)
    private BigDecimal newBalanceDest;

    @Column(name = "is_fraud")
    private Boolean isFraud;

    @Column(name = "anomaly_score", nullable = false)
    private double anomalyScore;

    @Column(nullable = false)
    private boolean flagged;

    /** Comma-separated {@link ReasonCode} names. */
    @Column(columnDefinition = "text")
    private String reasons;

    /** Cached explanation (JSON of a GroundedAnswer). */
    @Column(columnDefinition = "text")
    private String explanation;

    protected ScoredTransaction() {
    }

    public ScoredTransaction(UUID batchId, TransactionInput in, AnomalyResult result, boolean flagged) {
        this.batchId = batchId;
        this.step = in.step();
        this.type = in.type();
        this.amount = in.amount();
        this.nameOrig = truncate(in.nameOrig());
        this.oldBalanceOrig = in.oldBalanceOrig();
        this.newBalanceOrig = in.newBalanceOrig();
        this.nameDest = truncate(in.nameDest());
        this.oldBalanceDest = in.oldBalanceDest();
        this.newBalanceDest = in.newBalanceDest();
        this.isFraud = in.isFraud();
        this.anomalyScore = result.score();
        this.flagged = flagged;
        this.reasons = String.join(",", result.reasons());
    }

    private static String truncate(String s) {
        return s.length() > 32 ? s.substring(0, 32) : s;
    }

    public Long getId() { return id; }
    public UUID getBatchId() { return batchId; }
    public int getStep() { return step; }
    public String getType() { return type; }
    public BigDecimal getAmount() { return amount; }
    public String getNameOrig() { return nameOrig; }
    public BigDecimal getOldBalanceOrig() { return oldBalanceOrig; }
    public BigDecimal getNewBalanceOrig() { return newBalanceOrig; }
    public String getNameDest() { return nameDest; }
    public BigDecimal getOldBalanceDest() { return oldBalanceDest; }
    public BigDecimal getNewBalanceDest() { return newBalanceDest; }
    public Boolean getIsFraud() { return isFraud; }
    public double getAnomalyScore() { return anomalyScore; }
    public boolean isFlagged() { return flagged; }
    public String getExplanation() { return explanation; }

    public List<String> getReasons() {
        return reasons == null || reasons.isBlank() ? List.of() : Arrays.asList(reasons.split(","));
    }

    public void setExplanation(String explanation) {
        this.explanation = explanation;
    }
}
