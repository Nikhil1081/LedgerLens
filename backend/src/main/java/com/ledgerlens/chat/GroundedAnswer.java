package com.ledgerlens.chat;

import java.util.List;

/**
 * @param grounded true when the answer cites at least one retrieved source, false when it cites none
 *                 (shown to the user as unverified) or when nothing relevant was found
 * @param found    false when the policies do not cover the question
 */
public record GroundedAnswer(String answer, boolean found, boolean grounded, List<Citation> citations, long latencyMs) {
}
