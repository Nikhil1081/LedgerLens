package com.ledgerlens.chat;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    // TODO: POST /api/chat -> retrieve policy chunks (pgvector), call Bedrock with a citation-required prompt,
    // return answer plus source page references.

    @GetMapping("/health")
    public List<String> health() {
        return List.of("ok");
    }
}
