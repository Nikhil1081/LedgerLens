package com.ledgerlens.transactions;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScoredTransactionRepository extends JpaRepository<ScoredTransaction, Long> {
    List<ScoredTransaction> findByBatchIdAndFlaggedTrueOrderByAnomalyScoreDesc(UUID batchId, Pageable page);

    List<ScoredTransaction> findByBatchIdOrderByAnomalyScoreDesc(UUID batchId, Pageable page);
}
