package com.ledgerlens.chat;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CitationParserTest {

    @Test
    void extractsSingleAndGroupedLabelsInOrder() {
        String answer = "Limit is 2 lakh [S2]. Needs approval [S1, S3]. Repeated [S2].";
        assertThat(CitationParser.labels(answer)).containsExactly("S2", "S1", "S3");
    }

    @Test
    void ignoresOtherBrackets() {
        assertThat(CitationParser.labels("See [note] and [1] and [s1]")).isEmpty();
    }
}
