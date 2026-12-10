package com.example.darija.exception;

import org.springframework.http.HttpStatus;

/** HTTP 413: the text exceeds {@code app.limits.max-text-length}. */
public class TextTooLongException extends ApiException {
    public TextTooLongException(int maxLength) {
        super(HttpStatus.PAYLOAD_TOO_LARGE, "text must not exceed " + maxLength + " characters");
    }
}
