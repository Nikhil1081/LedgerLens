package com.ledgerlens.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class PromptBuilderTest {

    @Test
    void numbersSourcesWithFileAndPage() {
        String msg = PromptBuilder.userMessage(new GroundedPrompt("What is X?",
                List.of(new SourceExcerpt("S1", "kyc.pdf", 4, "  X is 5.  "))));
        assertThat(msg).contains("[S1] (kyc.pdf, page 4)\nX is 5.").endsWith("Question: What is X?");
        assertThat(PromptBuilder.SYSTEM).contains("NOT_FOUND").contains("[S1]");
    }
}
