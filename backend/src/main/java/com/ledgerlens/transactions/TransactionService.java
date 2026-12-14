package com.ledgerlens.transactions;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ledgerlens.chat.GroundedAnswer;
import com.ledgerlens.chat.GroundedAnswerService;
import com.ledgerlens.config.LedgerLensProperties;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransactionService {

    private final AnomalyScorer scorer;
    private final TransactionBatchRepository batches;
    private final ScoredTransactionRepository transactions;
    private final GroundedAnswerService answers;
    private final ObjectMapper mapper;
    private final LedgerLensProperties.Anomaly config;

    public TransactionService(AnomalyScorer scorer, TransactionBatchRepository batches,
                              ScoredTransactionRepository transactions, GroundedAnswerService answers,
                              ObjectMapper mapper, LedgerLensProperties props) {
        this.scorer = scorer;
        this.batches = batches;
        this.transactions = transactions;
        this.answers = answers;
        this.mapper = mapper;
        this.config = props.anomaly();
    }

    @Transactional
    public TransactionBatch ingest(String filename, Reader csv, String username) throws IOException {
        List<TransactionInput> rows = PaySimCsvParser.parse(csv, config.maxRowsPerUpload());
        UUID batchId = UUID.randomUUID();
        List<ScoredTransaction> scored = new ArrayList<>(rows.size());
        int flagged = 0;
        for (int from = 0; from < rows.size(); from += config.batchSize()) {
            List<TransactionInput> slice = rows.subList(from, Math.min(rows.size(), from + config.batchSize()));
            List<AnomalyResult> results = scorer.score(slice);
            for (int i = 0; i < slice.size(); i++) {
                boolean isFlagged = results.get(i).score() >= config.flagThreshold();
                flagged += isFlagged ? 1 : 0;
                scored.add(new ScoredTransaction(batchId, slice.get(i), results.get(i), isFlagged));
            }
        }
        TransactionBatch batch = batches.save(new TransactionBatch(batchId, filename, rows.size(), flagged, scorer.name(), username));
        transactions.saveAll(scored);
        return batch;
    }

    /**
     * Explains a flag by searching the policies for the rules that the reason codes touch, then asking the model to
     * connect the transaction to those rules with citations. Cached on the row after the first call.
     */
    @Transactional
    public GroundedAnswer explain(long transactionId) throws JsonProcessingException {
        ScoredTransaction t = transactions.findById(transactionId)
                .orElseThrow(() -> new NoSuchElementException("Transaction not found"));
        if (t.getExplanation() != null) {
            return mapper.readValue(t.getExplanation(), GroundedAnswer.class);
        }
        Set<ReasonCode> reasons = t.getReasons().stream().map(ReasonCode::fromCode)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (reasons.isEmpty()) {
            reasons.add(ReasonCode.MODEL_OUTLIER);
        }
        String retrievalQuery = reasons.stream().map(ReasonCode::policyQuery).collect(Collectors.joining(" "))
                + " " + t.getType().replace('_', ' ').toLowerCase();
        String question = """
                A %s of %s from account %s (balance %s -> %s) to %s (balance %s -> %s) received anomaly score %.2f.
                Signals: %s.
                Which policy rules apply to this transaction, and what review or reporting steps do they require?"""
                .formatted(t.getType(), t.getAmount(), t.getNameOrig(), t.getOldBalanceOrig(), t.getNewBalanceOrig(),
                        t.getNameDest(), t.getOldBalanceDest(), t.getNewBalanceDest(), t.getAnomalyScore(),
                        reasons.stream().map(ReasonCode::description).collect(Collectors.joining("; ")));
        GroundedAnswer answer = answers.answer(retrievalQuery, question);
        if (answer.found()) {
            t.setExplanation(mapper.writeValueAsString(answer));
        }
        return answer;
    }
}
