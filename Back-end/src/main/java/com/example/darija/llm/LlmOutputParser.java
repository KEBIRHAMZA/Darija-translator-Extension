package com.example.darija.llm;

import com.example.darija.exception.LlmUpstreamException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

/** Defensively parses the JSON object the model was asked to return. */
@Component
public class LlmOutputParser {

    public record ParsedTranslation(String detectedSourceLanguage, String translation) {
    }

    private final ObjectMapper objectMapper;

    public LlmOutputParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /** @throws LlmUpstreamException (HTTP 502) if the output is not the expected JSON */
    public ParsedTranslation parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw invalid();
        }
        String json = extractJsonObject(raw);
        try {
            JsonNode node = objectMapper.readTree(json);
            if (node == null || !node.isObject()) {
                throw invalid();
            }
            String translation = text(node, "translation");
            if (translation == null || translation.isBlank()) {
                throw invalid();
            }
            String detected = text(node, "detectedSourceLanguage");
            return new ParsedTranslation(
                    detected == null || detected.isBlank() ? "Unknown" : detected.trim(),
                    translation.strip());
        } catch (JsonProcessingException e) {
            throw new LlmUpstreamException("The LLM returned an invalid response", e);
        }
    }

    /** Tolerates markdown fences or leading/trailing prose around the JSON object. */
    private static String extractJsonObject(String raw) {
        int start = raw.indexOf('{');
        int end = raw.lastIndexOf('}');
        return start >= 0 && end > start ? raw.substring(start, end + 1) : raw.trim();
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value != null && value.isTextual() ? value.asText() : null;
    }

    private static LlmUpstreamException invalid() {
        return new LlmUpstreamException("The LLM returned an invalid response");
    }
}
