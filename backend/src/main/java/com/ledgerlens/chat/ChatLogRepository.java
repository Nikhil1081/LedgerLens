package com.ledgerlens.chat;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ChatLogRepository {

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public ChatLogRepository(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    public void record(String username, String question, GroundedAnswer answer) {
        jdbc.update("INSERT INTO chat_log (username, question, answer, grounded, sources, latency_ms) VALUES (?, ?, ?, ?, ?, ?)",
                username, question, answer.answer(), answer.grounded(), toJson(answer.citations()), answer.latencyMs());
    }

    public List<Map<String, Object>> recent(String username, int limit) {
        return jdbc.queryForList("""
                SELECT question, answer, grounded, latency_ms, created_at
                FROM chat_log WHERE username = ? ORDER BY created_at DESC LIMIT ?
                """, username, limit);
    }

    private String toJson(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            return "[]";
        }
    }
}
