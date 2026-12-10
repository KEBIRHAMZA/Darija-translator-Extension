package com.example.darija.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Body of {@code POST /api/auth/register}. */
public record RegisterRequest(
        @NotBlank(message = "must not be blank")
        @Size(min = 3, max = 32, message = "must be between 3 and 32 characters")
        @Pattern(regexp = "[A-Za-z0-9_.-]*", message = "may only contain letters, digits, '_', '.' and '-'")
        String username,

        @NotBlank(message = "must not be blank")
        @Size(min = 8, max = 72, message = "must be between 8 and 72 characters")
        String password) {

    /** Never print the password, even by accident in a log statement. */
    @Override
    public String toString() {
        return "RegisterRequest[username=" + username + ", password=****]";
    }
}
