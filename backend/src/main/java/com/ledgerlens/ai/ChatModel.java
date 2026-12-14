package com.ledgerlens.ai;

public interface ChatModel {

    /** Sentinel the model must return when the sources do not answer the question. */
    String NOT_FOUND = "NOT_FOUND";

    String generate(GroundedPrompt prompt);
}
