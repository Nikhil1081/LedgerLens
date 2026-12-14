package com.ledgerlens.transactions;

import java.math.BigDecimal;

/** One PaySim-format row. isFraud is optional (present in labelled data, absent in live uploads). */
public record TransactionInput(
        int step,
        String type,
        BigDecimal amount,
        String nameOrig,
        BigDecimal oldBalanceOrig,
        BigDecimal newBalanceOrig,
        String nameDest,
        BigDecimal oldBalanceDest,
        BigDecimal newBalanceDest,
        Boolean isFraud) {
}
