package com.ledgerlens.transactions;

import java.util.List;

public interface AnomalyScorer {

    /** Returns one result per input, in the same order. */
    List<AnomalyResult> score(List<TransactionInput> batch);

    String name();
}
