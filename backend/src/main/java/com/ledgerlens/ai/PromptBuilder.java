package com.ledgerlens.ai;

/** Renders the citation-required prompt sent to the LLM. */
public final class PromptBuilder {

    public static final String SYSTEM = """
            You are LedgerLens, an assistant for bank operations and compliance staff.
            Answer ONLY from the numbered policy excerpts provided. Do not use outside knowledge.
            Every sentence that states a fact must end with one or more citations in the form [S1], [S2].
            Quote limits, amounts and time periods exactly as written in the excerpts.
            If the excerpts do not contain the answer, reply with exactly: NOT_FOUND
            Keep the answer under 150 words.""";

    private PromptBuilder() {
    }

    public static String userMessage(GroundedPrompt prompt) {
        StringBuilder sb = new StringBuilder("Policy excerpts:\n\n");
        for (SourceExcerpt s : prompt.sources()) {
            sb.append('[').append(s.label()).append("] (")
                    .append(s.filename()).append(", page ").append(s.page()).append(")\n")
                    .append(s.content().strip()).append("\n\n");
        }
        sb.append("Question: ").append(prompt.question().strip());
        return sb.toString();
    }
}
