package com.ledgerlens.ai;

/** A retrieved policy chunk shown to the model under a citation label such as "S1". */
public record SourceExcerpt(String label, String filename, int page, String content) {
}
