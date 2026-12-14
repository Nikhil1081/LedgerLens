package com.ledgerlens.chat;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final GroundedAnswerService answers;
    private final ChatLogRepository chatLog;

    public ChatController(GroundedAnswerService answers, ChatLogRepository chatLog) {
        this.answers = answers;
        this.chatLog = chatLog;
    }

    @GetMapping("/health")
    public List<String> health() {
        return List.of("ok");
    }

    /** Answers a policy question with page-level citations. Every question and answer is written to chat_log. */
    @PostMapping
    public GroundedAnswer ask(@Valid @RequestBody ChatRequest request, @AuthenticationPrincipal Jwt jwt) {
        String question = request.question().strip();
        GroundedAnswer answer = answers.answer(question, question);
        chatLog.record(jwt.getSubject(), question, answer);
        return answer;
    }

    @GetMapping("/history")
    public List<Map<String, Object>> history(@AuthenticationPrincipal Jwt jwt) {
        return chatLog.recent(jwt.getSubject(), 20);
    }

    public record ChatRequest(@NotBlank @Size(max = 1000) String question) {
    }
}
