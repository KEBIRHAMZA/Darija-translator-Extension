package com.example.darija.exception;

import org.springframework.http.HttpStatus;

/** HTTP 409: the username is already registered (case-insensitive). */
public class UsernameAlreadyExistsException extends ApiException {
    public UsernameAlreadyExistsException(String username) {
        super(HttpStatus.CONFLICT, "username '" + username + "' is already taken");
    }
}
