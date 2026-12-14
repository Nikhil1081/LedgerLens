package com.ledgerlens.documents;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private static final byte[] PDF_MAGIC = "%PDF-".getBytes();

    private final PolicyDocumentRepository documents;
    private final DocumentStorage storage;

    public DocumentController(PolicyDocumentRepository documents, DocumentStorage storage) {
        this.documents = documents;
        this.storage = storage;
    }

    @GetMapping
    public List<PolicyDocument> list() {
        return documents.findAllByOrderByCreatedAtDesc();
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> upload(@RequestParam("file") MultipartFile file,
                                                      @AuthenticationPrincipal Jwt jwt) throws IOException {
        if (file.isEmpty() || !isPdf(file)) {
            throw new IllegalArgumentException("Upload a non-empty PDF file");
        }
        UUID id = UUID.randomUUID();
        String filename = sanitize(file.getOriginalFilename());
        String key = "policies/" + id + "/" + filename;
        // Row first, object second: the Lambda looks the row up by storage key when the S3 event fires.
        PolicyDocument doc = documents.save(new PolicyDocument(id, filename, key, jwt.getSubject()));
        try (InputStream in = file.getInputStream()) {
            storage.put(key, in, file.getSize(), MediaType.APPLICATION_PDF_VALUE);
        } catch (IOException | RuntimeException e) {
            documents.delete(doc);
            throw e;
        }
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of(
                "id", id, "filename", filename, "status", doc.getStatus(), "message", storage.ingestionHint()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<Void> delete(@PathVariable UUID id) throws IOException {
        PolicyDocument doc = documents.findById(id).orElseThrow(() -> new NoSuchElementException("Document not found"));
        documents.delete(doc); // chunks cascade
        storage.delete(doc.getStorageKey());
        return ResponseEntity.noContent().build();
    }

    private static boolean isPdf(MultipartFile file) throws IOException {
        try (InputStream in = file.getInputStream()) {
            return Arrays.equals(in.readNBytes(PDF_MAGIC.length), PDF_MAGIC);
        }
    }

    static String sanitize(String original) {
        String name = original == null ? "policy.pdf" : original.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[^A-Za-z0-9._-]", "_");
        if (name.isBlank() || name.startsWith(".")) {
            name = "policy" + name;
        }
        if (!name.toLowerCase().endsWith(".pdf")) {
            name = name + ".pdf";
        }
        return name.length() > 200 ? name.substring(name.length() - 200) : name;
    }
}
