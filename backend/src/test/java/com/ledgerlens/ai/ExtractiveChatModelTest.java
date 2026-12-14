package com.ledgerlens.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class ExtractiveChatModelTest {

    private final ExtractiveChatModel model = new ExtractiveChatModel();

    @Test
    void picksOverlappingSentenceAndCitesIt() {
        var prompt = new GroundedPrompt("What is the daily transfer limit for retail accounts?", List.of(
                new SourceExcerpt("S1", "p.pdf", 2, "Branches open at 9 am. Staff must wear badges."),
                new SourceExcerpt("S2", "p.pdf", 3, "The daily transfer limit for retail accounts is INR 2,00,000. Higher limits need approval.")));
        String answer = model.generate(prompt);
        assertThat(answer).contains("INR 2,00,000").contains("[S2]").doesNotContain("[S1]");
    }

    @Test
    void returnsNotFoundWhenNothingOverlaps() {
        var prompt = new GroundedPrompt("Who won the cricket match?", List.of(
                new SourceExcerpt("S1", "p.pdf", 1, "Dormant accounts are reviewed every quarter by operations.")));
        assertThat(model.generate(prompt)).isEqualTo(ChatModel.NOT_FOUND);
    }
}
