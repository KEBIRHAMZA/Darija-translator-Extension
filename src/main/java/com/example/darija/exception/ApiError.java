package com.example.darija.exception;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.http.HttpStatus;

/** The single JSON error format returned by every failing endpoint. */
public record ApiError(String timestamp, int status, String error, String message, String path) {

    public static ApiError of(HttpStatus status, String message, String path) {
        return new ApiError(
                Instant.now().truncatedTo(ChronoUnit.SECONDS).toString(),
                status.value(),
                status.getReasonPhrase(),
                message,
                path);
    }
}
