package com.example.darija.exception;

import org.springframework.http.HttpStatus;

/**
 * HTTP 502: the LLM provider failed or returned something unusable.
 * Messages must never contain secrets (API key) or raw user text.
 */
public class LlmUpstreamException extends ApiException {

    public LlmUpstreamException(String message) {
        super(HttpStatus.BAD_GATEWAY, message);
    }

    public LlmUpstreamException(String message, Throwable cause) {
        super(HttpStatus.BAD_GATEWAY, message, cause);
    }
}
