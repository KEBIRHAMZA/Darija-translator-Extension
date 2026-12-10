package com.example.darija.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.darija.exception.BadRequestException;
import com.example.darija.exception.UsernameAlreadyExistsException;
import com.example.darija.testsupport.SqliteTestDb;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class UserServiceTest {

    @TempDir
    Path tmp;

    PasswordEncoder encoder = new BCryptPasswordEncoder();
    UserRepository repository;
    UserService service;

    @BeforeEach
    void setUp() {
        repository = new UserRepository(SqliteTestDb.create(tmp));
        service = new UserService(repository, encoder);
    }

    @Test
    void registerStoresBcryptHashAndUserRole() {
        User user = service.register("alice", "S3cretPass!");

        assertThat(user.roleList()).containsExactly("USER");
        assertThat(user.enabled()).isTrue();
        assertThat(user.passwordHash()).startsWith("$2").isNotEqualTo("S3cretPass!");
        assertThat(encoder.matches("S3cretPass!", user.passwordHash())).isTrue();
    }

    @Test
    void duplicateUsernameIsRejectedCaseInsensitively() {
        service.register("alice", "S3cretPass!");

        assertThatThrownBy(() -> service.register("ALICE", "Another#Pass1"))
                .isInstanceOf(UsernameAlreadyExistsException.class);
    }

    @Test
    void passwordsLongerThan72BytesAreRejected() {
        assertThatThrownBy(() -> service.register("bob", "é".repeat(40)))
                .isInstanceOf(BadRequestException.class);
        assertThat(repository.existsByUsername("bob")).isFalse();
    }

    @Test
    void seedCreatesAdminWithUserRoleOnce() {
        assertThat(service.seed("student", "changeme")).isTrue();
        assertThat(repository.findByUsername("student").orElseThrow().roleList()).containsExactly("ADMIN", "USER");

        assertThat(service.seed("student", "different")).isFalse();
        assertThat(repository.count()).isEqualTo(1);
        assertThat(encoder.matches("changeme", repository.findByUsername("student").orElseThrow().passwordHash()))
                .isTrue();
    }
}
