package com.example.darija.user;

import java.time.Instant;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** JdbcTemplate based access to the {@code users} table (usernames are case-insensitive). */
@Repository
public class UserRepository {

    private static final RowMapper<User> MAPPER = (rs, rowNum) -> new User(
            rs.getLong("id"),
            rs.getString("username"),
            rs.getString("password_hash"),
            rs.getString("roles"),
            rs.getInt("enabled") == 1,
            Instant.parse(rs.getString("created_at")));

    private final JdbcTemplate jdbc;

    public UserRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<User> findByUsername(String username) {
        return jdbc.query(
                "SELECT id, username, password_hash, roles, enabled, created_at FROM users WHERE username = ?",
                MAPPER, username).stream().findFirst();
    }

    public boolean existsByUsername(String username) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE username = ?", Integer.class, username);
        return count != null && count > 0;
    }

    /** Inserts the user and returns it with its generated id. */
    public User save(User user) {
        jdbc.update(
                "INSERT INTO users (username, password_hash, roles, enabled, created_at) VALUES (?, ?, ?, ?, ?)",
                user.username(), user.passwordHash(), user.roles(), user.enabled() ? 1 : 0,
                user.createdAt().toString());
        return findByUsername(user.username()).orElseThrow();
    }

    public long count() {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM users", Long.class);
        return count == null ? 0 : count;
    }
}
