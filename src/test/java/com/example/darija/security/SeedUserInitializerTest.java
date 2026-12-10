package com.example.darija.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.darija.config.AppProperties;
import com.example.darija.testsupport.SqliteTestDb;
import com.example.darija.user.UserRepository;
import com.example.darija.user.UserService;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class SeedUserInitializerTest {

    @TempDir
    Path tmp;

    UserRepository repository;
    UserService userService;

    @BeforeEach
    void setUp() {
        repository = new UserRepository(SqliteTestDb.create(tmp));
        userService = new UserService(repository, new BCryptPasswordEncoder());
    }

    private static AppProperties props(String username, String password) {
        return new AppProperties(null,
                new AppProperties.Security(true, new AppProperties.SeedUser(username, password)),
                new AppProperties.Cors(List.of()), new AppProperties.Limits(5000), new AppProperties.RateLimit(30, 10));
    }

    @Test
    void seedsAdminWhenConfigured() {
        new SeedUserInitializer(userService, props("student", "changeme")).run(null);

        assertThat(repository.findByUsername("student").orElseThrow().roleList()).containsExactly("ADMIN", "USER");
    }

    @Test
    void skipsWhenVariablesAreNotSet() {
        new SeedUserInitializer(userService, props("", "")).run(null);
        new SeedUserInitializer(userService, props("student", "")).run(null);

        assertThat(repository.count()).isZero();
    }

    @Test
    void isIdempotentAcrossRestarts() {
        SeedUserInitializer initializer = new SeedUserInitializer(userService, props("student", "changeme"));
        initializer.run(null);
        initializer.run(null);

        assertThat(repository.count()).isEqualTo(1);
    }
}
