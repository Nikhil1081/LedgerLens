package com.ledgerlens.transactions;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Parses PaySim-format CSV (header row required, columns in any order). */
public final class PaySimCsvParser {

    static final Set<String> TYPES = Set.of("CASH_IN", "CASH_OUT", "DEBIT", "PAYMENT", "TRANSFER");
    private static final List<String> REQUIRED = List.of("step", "type", "amount", "nameOrig", "oldbalanceOrg",
            "newbalanceOrig", "nameDest", "oldbalanceDest", "newbalanceDest");

    private PaySimCsvParser() {
    }

    public static List<TransactionInput> parse(Reader source, int maxRows) throws IOException {
        BufferedReader reader = new BufferedReader(source);
        String header = reader.readLine();
        if (header == null) {
            throw new IllegalArgumentException("CSV is empty");
        }
        Map<String, Integer> col = new HashMap<>();
        String[] names = header.replace("﻿", "").split(",");
        for (int i = 0; i < names.length; i++) {
            col.put(names[i].strip(), i);
        }
        for (String required : REQUIRED) {
            if (!col.containsKey(required)) {
                throw new IllegalArgumentException("Missing column '" + required + "'. Expected PaySim headers: " + REQUIRED);
            }
        }
        Integer fraudCol = col.get("isFraud");

        List<TransactionInput> rows = new ArrayList<>();
        String line;
        int lineNo = 1;
        while ((line = reader.readLine()) != null) {
            lineNo++;
            if (line.isBlank()) {
                continue;
            }
            if (rows.size() >= maxRows) {
                throw new IllegalArgumentException("Too many rows; the limit per upload is " + maxRows);
            }
            String[] f = line.split(",", -1);
            try {
                String type = f[col.get("type")].strip().toUpperCase(Locale.ROOT);
                if (!TYPES.contains(type)) {
                    throw new IllegalArgumentException("unknown type '" + type + "'");
                }
                rows.add(new TransactionInput(
                        Integer.parseInt(f[col.get("step")].strip()),
                        type,
                        money(f[col.get("amount")]),
                        f[col.get("nameOrig")].strip(),
                        money(f[col.get("oldbalanceOrg")]),
                        money(f[col.get("newbalanceOrig")]),
                        f[col.get("nameDest")].strip(),
                        money(f[col.get("oldbalanceDest")]),
                        money(f[col.get("newbalanceDest")]),
                        fraudCol == null || f[fraudCol].isBlank() ? null : "1".equals(f[fraudCol].strip())));
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("Line " + lineNo + ": " + e.getMessage(), e);
            }
        }
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("CSV has a header but no rows");
        }
        return rows;
    }

    private static BigDecimal money(String raw) {
        BigDecimal v = new BigDecimal(raw.strip());
        if (v.signum() < 0) {
            throw new IllegalArgumentException("negative amount or balance");
        }
        return v.setScale(2, java.math.RoundingMode.HALF_UP);
    }
}
