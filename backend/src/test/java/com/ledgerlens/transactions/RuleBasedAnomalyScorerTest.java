package com.ledgerlens.transactions;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class RuleBasedAnomalyScorerTest {

    private static TransactionInput txn(String type, String amount, String oldOrig, String newOrig, String oldDest, String newDest) {
        return new TransactionInput(1, type, new BigDecimal(amount), "C1", new BigDecimal(oldOrig), new BigDecimal(newOrig),
                "C2", new BigDecimal(oldDest), new BigDecimal(newDest), null);
    }

    @Test
    void drainingTransferToEmptyAccountScoresHigh() {
        AnomalyResult r = RuleBasedAnomalyScorer.scoreOne(txn("TRANSFER", "350000", "350000", "0", "0", "0"));
        assertThat(r.score()).isGreaterThanOrEqualTo(0.5);
        assertThat(r.reasons()).contains("ACCOUNT_DRAINED", "LARGE_AMOUNT", "DEST_BALANCE_UNCHANGED");
    }

    @Test
    void ordinaryPaymentScoresLow() {
        AnomalyResult r = RuleBasedAnomalyScorer.scoreOne(txn("PAYMENT", "9839.64", "170136", "160296.36", "0", "0"));
        assertThat(r.score()).isLessThan(0.5);
        assertThat(r.reasons()).isEmpty();
    }

    @Test
    void reasonCodesAreKnown() {
        AnomalyResult r = RuleBasedAnomalyScorer.scoreOne(txn("CASH_OUT", "500", "1000", "200", "10", "510"));
        assertThat(r.reasons()).allSatisfy(code -> assertThat(ReasonCode.valueOf(code)).isNotNull());
    }
}
