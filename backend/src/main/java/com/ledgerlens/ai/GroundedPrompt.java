package com.ledgerlens.ai;

import java.util.List;

/**
 * Input to a {@link ChatModel}: the user's question (or a task description) plus the numbered sources the
 * answer must be grounded in.
 */
public record GroundedPrompt(String question, List<SourceExcerpt> sources) {
}
