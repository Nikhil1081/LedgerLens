package com.ledgerlens.transactions;

import java.util.List;

/** score is in [0, 1], higher = more anomalous. reasons are codes from {@link ReasonCode}. */
public record AnomalyResult(double score, List<String> reasons) {
}
