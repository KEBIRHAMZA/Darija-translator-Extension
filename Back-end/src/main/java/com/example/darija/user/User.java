package com.example.darija.user;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/**
 * A row of the {@code users} table. {@code roles} is a comma separated list such as {@code "ADMIN,USER"}.
 */
public record User(Long id, String username, String passwordHash, String roles, boolean enabled, Instant createdAt) {

    public List<String> roleList() {
        return Arrays.stream(roles.split(","))
                .map(String::trim)
                .filter(role -> !role.isEmpty())
                .toList();
    }

    @Override
    public String toString() {
        return "User[id=" + id + ", username=" + username + ", roles=" + roles + ", enabled=" + enabled + "]";
    }
}
