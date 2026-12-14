package com.ledgerlens.transactions;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.ledgerlens.chat.GroundedAnswer;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService service;
    private final TransactionBatchRepository batches;
    private final ScoredTransactionRepository transactions;

    public TransactionController(TransactionService service, TransactionBatchRepository batches,
                                 ScoredTransactionRepository transactions) {
        this.service = service;
        this.batches = batches;
        this.transactions = transactions;
    }

    /** Upload a PaySim-format CSV; every row is scored and stored. */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<TransactionBatch> upload(@RequestParam("file") MultipartFile file,
                                                   @AuthenticationPrincipal Jwt jwt) throws IOException {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("Upload a non-empty CSV file");
        }
        String name = file.getOriginalFilename() == null ? "transactions.csv" : file.getOriginalFilename();
        try (Reader reader = new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8)) {
            return ResponseEntity.status(HttpStatus.CREATED).body(service.ingest(name, reader, jwt.getSubject()));
        }
    }

    @GetMapping("/batches")
    public List<TransactionBatch> batches() {
        return batches.findTop20ByOrderByCreatedAtDesc();
    }

    @GetMapping("/batches/{batchId}")
    public List<ScoredTransaction> list(@PathVariable UUID batchId,
                                        @RequestParam(defaultValue = "true") boolean flaggedOnly,
                                        @RequestParam(defaultValue = "50") int limit) {
        PageRequest page = PageRequest.of(0, Math.min(Math.max(limit, 1), 500));
        return flaggedOnly
                ? transactions.findByBatchIdAndFlaggedTrueOrderByAnomalyScoreDesc(batchId, page)
                : transactions.findByBatchIdOrderByAnomalyScoreDesc(batchId, page);
    }

    /** Explains why a transaction was flagged, citing the relevant policy pages. */
    @PostMapping("/{id}/explain")
    public GroundedAnswer explain(@PathVariable long id) throws JsonProcessingException {
        return service.explain(id);
    }
}
