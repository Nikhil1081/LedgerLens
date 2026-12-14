package com.ledgerlens.transactions;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Local stand-in for the SageMaker Isolation Forest endpoint. Uses the same reason codes and the same
 * engineered signals as ml/features.py, combined with fixed weights instead of a trained model.
 */
public class RuleBasedAnomalyScorer implements AnomalyScorer {

    static final BigDecimal LARGE_AMOUNT = new BigDecimal("200000");
    private static final BigDecimal TOLERANCE = BigDecimal.ONE;

    @Override
    public List<AnomalyResult> score(List<TransactionInput> batch) {
        return batch.stream().map(RuleBasedAnomalyScorer::scoreOne).toList();
    }

    @Override
    public String name() {
        return "rules-local";
    }

    static AnomalyResult scoreOne(TransactionInput t) {
        List<String> reasons = new ArrayList<>();
        double score = 0.05;
        boolean outgoing = t.type().equals("TRANSFER") || t.type().equals("CASH_OUT");

        if (outgoing && t.oldBalanceOrig().signum() > 0 && t.newBalanceOrig().signum() == 0
                && t.amount().compareTo(t.oldBalanceOrig().multiply(new BigDecimal("0.99"))) >= 0) {
            reasons.add(ReasonCode.ACCOUNT_DRAINED.name());
            score += 0.35;
        }
        if (t.amount().compareTo(LARGE_AMOUNT) > 0) {
            reasons.add(ReasonCode.LARGE_AMOUNT.name());
            score += 0.2;
        }
        if (outgoing && t.oldBalanceDest().signum() == 0 && t.newBalanceDest().signum() == 0 && t.amount().signum() > 0) {
            reasons.add(ReasonCode.DEST_BALANCE_UNCHANGED.name());
            score += 0.2;
        }
        boolean debit = outgoing || t.type().equals("PAYMENT") || t.type().equals("DEBIT");
        BigDecimal expectedNew = t.oldBalanceOrig().subtract(t.amount());
        if (debit && expectedNew.signum() >= 0 && expectedNew.subtract(t.newBalanceOrig()).abs().compareTo(TOLERANCE) > 0) {
            reasons.add(ReasonCode.BALANCE_MISMATCH.name());
            score += 0.15;
        }
        if (outgoing) {
            reasons.add(ReasonCode.HIGH_RISK_TYPE.name());
            score += 0.05;
        }
        return new AnomalyResult(Math.round(Math.min(1.0, score) * 10000) / 10000.0, reasons);
    }
}
