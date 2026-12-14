package com.ledgerlens.retrieval;

import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** pgvector similarity search over policy chunks. Plain JDBC because JPA has no vector type. */
@Repository
public class PolicyChunkRepository {

    private static final String SEARCH_SQL = """
            SELECT c.id, c.document_id, d.filename, c.page, c.content,
                   1 - (c.embedding <=> CAST(? AS vector)) AS similarity
            FROM policy_chunks c
            JOIN policy_documents d ON d.id = c.document_id
            WHERE d.status = 'READY'
            ORDER BY c.embedding <=> CAST(? AS vector)
            LIMIT ?
            """;

    private final JdbcTemplate jdbc;

    public PolicyChunkRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<RetrievedChunk> findNearest(float[] embedding, int limit) {
        String vector = toVectorLiteral(embedding);
        return jdbc.query(SEARCH_SQL, (rs, i) -> new RetrievedChunk(
                rs.getLong("id"),
                rs.getObject("document_id", UUID.class),
                rs.getString("filename"),
                rs.getInt("page"),
                rs.getString("content"),
                rs.getDouble("similarity")), vector, vector, limit);
    }

    /** Used by tests and by local tooling to insert chunks without the Python ingestion path. */
    public void insert(UUID documentId, int page, int chunkIndex, String content, float[] embedding) {
        jdbc.update("""
                INSERT INTO policy_chunks (document_id, page, chunk_index, content, embedding)
                VALUES (?, ?, ?, ?, CAST(? AS vector))
                """, documentId, page, chunkIndex, content, toVectorLiteral(embedding));
    }

    public static String toVectorLiteral(float[] v) {
        StringBuilder sb = new StringBuilder(v.length * 10).append('[');
        for (int i = 0; i < v.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(v[i]);
        }
        return sb.append(']').toString();
    }
}
