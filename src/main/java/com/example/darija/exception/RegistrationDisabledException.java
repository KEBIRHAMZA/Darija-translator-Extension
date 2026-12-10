package com.example.darija.exception;

import org.springframework.http.HttpStatus;

/** HTTP 403: self-registration is switched off ({@code app.security.registration-enabled=false}). */
public class RegistrationDisabledException extends ApiException {
    public RegistrationDisabledException() {
        super(HttpStatus.FORBIDDEN, "registration is disabled on this server");
    }
}
