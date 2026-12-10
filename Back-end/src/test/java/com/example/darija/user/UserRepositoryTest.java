package com.example.darija.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.darija.testsupport.SqliteTestDb;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.dao.DataAccessException;

class UserRepositoryTest {

    @TempDir
    Path tmp;

    UserRepository repository;

    @BeforeEach
    void setUp() {
        repository = new UserRepository(SqliteTestDb.create(tmp));
    }

    private static User user(String name, String roles, boolean enabled) {
        return new User(null, name, "$2a$10$hash", roles, enabled, Instant.parse("2025-01-01T12:00:00Z"));
    }

    @Test
    void savesAndFindsUser() {
        User saved = repository.save(user("alice", "USER", true));

        assertThat(saved.id()).isNotNull();
        User found = repository.findByUsername("alice").orElseThrow();
        assertThat(found.passwordHash()).isEqualTo("$2a$10$hash");
        assertThat(found.roleList()).containsExactly("USER");
        assertThat(found.enabled()).isTrue();
        assertThat(found.createdAt()).isEqualTo(Instant.parse("2025-01-01T12:00:00Z"));
    }

    @Test
    void usernameLookupIsCaseInsensitive() {
        repository.save(user("Alice", "USER", true));

        assertThat(repository.findByUsername("aLiCe")).isPresent();
        assertThat(repository.existsByUsername("ALICE")).isTrue();
    }

    @Test
    void duplicateUsernameIsRejectedRegardlessOfCase() {
        repository.save(user("bob", "USER", true));

        assertThatThrownBy(() -> repository.save(user("BOB", "USER", true))).isInstanceOf(DataAccessException.class);
    }

    @Test
    void unknownUserIsEmpty() {
        assertThat(repository.findByUsername("nobody")).isEmpty();
        assertThat(repository.existsByUsername("nobody")).isFalse();
    }

    @Test
    void countsUsers() {
        assertThat(repository.count()).isZero();
        repository.save(user("a1", "USER", true));
        repository.save(user("b2", "ADMIN,USER", true));
        assertThat(repository.count()).isEqualTo(2);
    }

    @Test
    void storesEnabledFlagAndMultipleRoles() {
        repository.save(user("carol", "ADMIN,USER", false));

        User carol = repository.findByUsername("carol").orElseThrow();
        assertThat(carol.enabled()).isFalse();
        assertThat(carol.roleList()).containsExactly("ADMIN", "USER");
    }

    @Test
    void toStringDoesNotExposeThePasswordHash() {
        assertThat(user("dave", "USER", true).toString()).doesNotContain("$2a$");
    }
}
