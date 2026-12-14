package com.ledgerlens.transactions;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionBatchRepository extends JpaRepository<TransactionBatch, UUID> {
    List<TransactionBatch> findTop20ByOrderByCreatedAtDesc();
}
