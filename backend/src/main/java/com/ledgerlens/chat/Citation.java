package com.ledgerlens.chat;

import java.util.UUID;

public record Citation(String label, UUID documentId, String filename, int page, String snippet, double similarity) {
}
