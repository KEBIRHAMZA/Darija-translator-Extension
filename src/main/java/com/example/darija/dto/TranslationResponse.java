package com.example.darija.dto;

/** Response body of {@code POST /api/translate}. This JSON contract is relied on by clients. */
public record TranslationResponse(
        String originalText,
        String detectedSourceLanguage,
        String targetLanguage,
        String script,
        String translation,
        String model,
        long latencyMs) {
}
