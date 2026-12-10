package com.example.darija.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.darija.user.User;
import com.example.darija.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class AuthRegistrationIT extends AbstractApiTest {

    @Autowired
    UserRepository userRepository;

    private ResultActions register(String username, String password) throws Exception {
        return mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"));
    }

    @Test
    void registrationIsPublicAndCreatesAPlainUser() throws Exception {
        register("alice.1", "S3cretPass!")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("alice.1"))
                .andExpect(jsonPath("$.roles", contains("USER")))
                .andExpect(jsonPath("$.password").doesNotExist());

        User stored = userRepository.findByUsername("alice.1").orElseThrow();
        assertThat(stored.passwordHash()).startsWith("$2").doesNotContain("S3cretPass!");
        assertThat(stored.roleList()).containsExactly("USER");
    }

    @Test
    void registeredUserCanLoginAndTranslate() throws Exception {
        register("bob_2", "An0ther#Pass").andExpect(status().isCreated());

        mvc.perform(get("/api/me").with(httpBasic("bob_2", "An0ther#Pass")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("bob_2"));
        mvc.perform(post("/api/translate").with(httpBasic("bob_2", "An0ther#Pass"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"Good morning\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.translation").exists());
        mvc.perform(get("/api/me").with(httpBasic("bob_2", "wrong-pass-123")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void duplicateUsernameReturns409EvenWithDifferentCase() throws Exception {
        register("carol", "S3cretPass!").andExpect(status().isCreated());

        register("CAROL", "S3cretPass!")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void invalidUsernameReturns400() throws Exception {
        register("ab", "S3cretPass!").andExpect(status().isBadRequest());
        register("has space", "S3cretPass!").andExpect(status().isBadRequest());
        register("x".repeat(33), "S3cretPass!").andExpect(status().isBadRequest());
        register("semi;colon", "S3cretPass!").andExpect(status().isBadRequest());
    }

    @Test
    void invalidPasswordReturns400() throws Exception {
        register("dave", "short").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("password must be between 8 and 72 characters"));
        register("dave", "p".repeat(73)).andExpect(status().isBadRequest());
        assertThat(userRepository.existsByUsername("dave")).isFalse();
    }

    @Test
    void selfRegistrationCannotRequestAdminRole() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"mallory\",\"password\":\"S3cretPass!\",\"roles\":[\"ADMIN\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roles", contains("USER")));
    }

    @Test
    void seedUserIsAdminAndUser() {
        User seeded = userRepository.findByUsername(SEED_USER).orElseThrow();
        assertThat(seeded.roleList()).containsExactlyInAnyOrder("ADMIN", "USER");
        assertThat(seeded.passwordHash()).startsWith("$2").doesNotContain(SEED_PASSWORD);
    }
}
