package com.example.darija.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request body of {@code POST /api/translate}.
 * The maximum text length is enforced by the service (HTTP 413), not by bean validation (HTTP 400).
 */
public record TranslationRequest(
        @NotBlank(message = "must not be blank") String text,
        @Size(max = 50, message = "must be at most 50 characters") String sourceLanguage,
        @Pattern(regexp = "(?i)arabic|latin", message = "must be 'arabic' or 'latin'") String script) {
}
