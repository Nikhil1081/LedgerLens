package com.ledgerlens.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ledgerlens.ai.ChatModel;
import com.ledgerlens.retrieval.RetrievalService;
import com.ledgerlens.retrieval.RetrievedChunk;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class GroundedAnswerServiceTest {

    private final RetrievalService retrieval = mock(RetrievalService.class);
    private final ChatModel model = mock(ChatModel.class);
    private final GroundedAnswerService service = new GroundedAnswerService(retrieval, model);
    private final UUID doc = UUID.randomUUID();

    private List<RetrievedChunk> twoChunks() {
        return List.of(new RetrievedChunk(1, doc, "policy.pdf", 3, "Limit is INR 2,00,000.", 0.81),
                new RetrievedChunk(2, doc, "policy.pdf", 7, "Approvals by branch manager.", 0.55));
    }

    @Test
    void doesNotCallModelWhenNothingRetrieved() {
        when(retrieval.retrieve(anyString())).thenReturn(List.of());
        GroundedAnswer a = service.answer("q", "q");
        assertThat(a.found()).isFalse();
        assertThat(a.citations()).isEmpty();
        verify(model, never()).generate(any());
    }

    @Test
    void mapsCitedLabelsToPagesAndDropsUnknownLabels() {
        when(retrieval.retrieve(anyString())).thenReturn(twoChunks());
        when(model.generate(any())).thenReturn("The limit is INR 2,00,000 [S1] [S9].");
        GroundedAnswer a = service.answer("q", "q");
        assertThat(a.found()).isTrue();
        assertThat(a.grounded()).isTrue();
        assertThat(a.citations()).singleElement().satisfies(c -> {
            assertThat(c.label()).isEqualTo("S1");
            assertThat(c.page()).isEqualTo(3);
            assertThat(c.filename()).isEqualTo("policy.pdf");
        });
    }

    @Test
    void notFoundSentinelBecomesRefusal() {
        when(retrieval.retrieve(anyString())).thenReturn(twoChunks());
        when(model.generate(any())).thenReturn("NOT_FOUND");
        GroundedAnswer a = service.answer("q", "q");
        assertThat(a.found()).isFalse();
        assertThat(a.answer()).isEqualTo(GroundedAnswerService.NOT_FOUND_MESSAGE);
    }

    @Test
    void uncitedAnswerIsMarkedUngroundedAndShowsConsultedSources() {
        when(retrieval.retrieve(anyString())).thenReturn(twoChunks());
        when(model.generate(any())).thenReturn("The limit is two lakh.");
        GroundedAnswer a = service.answer("q", "q");
        assertThat(a.found()).isTrue();
        assertThat(a.grounded()).isFalse();
        assertThat(a.citations()).hasSize(2);
    }
}
