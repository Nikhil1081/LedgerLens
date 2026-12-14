package com.ledgerlens.transactions;

import java.util.Arrays;

/**
 * Human-readable reasons attached to a score. The same codes are produced by ml/serving/inference.py.
 * Each carries the wording used to search the policies when explaining a flag.
 */
public enum ReasonCode {
    ACCOUNT_DRAINED("Transaction empties the originating account",
            "account emptied empties entire balance withdrawn transferred out suspicious activity"),
    LARGE_AMOUNT("Amount is unusually large compared with normal activity",
            "high value large transaction threshold reporting enhanced due diligence"),
    BALANCE_MISMATCH("Balances before and after do not reconcile with the amount",
            "balance discrepancy reconciliation ledger mismatch investigation"),
    DEST_BALANCE_UNCHANGED("Recipient balance does not reflect the incoming funds",
            "beneficiary account mule recipient funds not credited suspicious transfer"),
    HIGH_RISK_TYPE("Transfer or cash-out, the types most associated with fraud",
            "transfer cash out fraud risk monitoring"),
    MODEL_OUTLIER("Statistical outlier according to the anomaly model",
            "unusual transaction pattern monitoring alert review");

    private final String description;
    private final String policyQuery;

    ReasonCode(String description, String policyQuery) {
        this.description = description;
        this.policyQuery = policyQuery;
    }

    public String description() {
        return description;
    }

    public String policyQuery() {
        return policyQuery;
    }

    public static ReasonCode fromCode(String code) {
        return Arrays.stream(values()).filter(r -> r.name().equals(code)).findFirst().orElse(MODEL_OUTLIER);
    }
}
