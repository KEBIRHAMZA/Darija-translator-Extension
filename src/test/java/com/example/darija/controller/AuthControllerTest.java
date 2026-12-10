package com.example.darija.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.darija.config.AppProperties;
import com.example.darija.dto.RegisterRequest;
import com.example.darija.exception.ApiExceptionHandler;
import com.example.darija.exception.UsernameAlreadyExistsException;
import com.example.darija.testsupport.TestProps;
import com.example.darija.user.User;
import com.example.darija.user.UserService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AuthControllerTest {

    private final UserService userService = mock(UserService.class);

    private MockMvc mvc(boolean registrationEnabled) {
        AppProperties base = TestProps.appProperties();
        AppProperties props = new AppProperties(base.llm(),
                new AppProperties.Security(registrationEnabled, base.security().seedUser()),
                base.cors(), base.limits(), base.rateLimit());
        return MockMvcBuilders.standaloneSetup(new AuthController(userService, props, new com.example.darija.service.RateLimiter(props)))
                .setControllerAdvice(new ApiExceptionHandler()).build();
    }

    private static String body(String username, String password) {
        return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
    }

    @Test
    void registerReturns201WithoutSecrets() throws Exception {
        when(userService.register("alice", "S3cretPass!"))
                .thenReturn(new User(1L, "alice", "$2a$hash", "USER", true, Instant.now()));

        mvc(true).perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body("alice", "S3cretPass!")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.roles[0]").value("USER"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void invalidInputReturns400() throws Exception {
        MockMvc mvc = mvc(true);
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body("ab", "S3cretPass!")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("username must be between 3 and 32 characters"));
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body("bad name", "S3cretPass!")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body("alice", "short")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("password must be between 8 and 72 characters"));
        verify(userService, never()).register(anyString(), anyString());
    }

    @Test
    void duplicateReturns409() throws Exception {
        when(userService.register("alice", "S3cretPass!")).thenThrow(new UsernameAlreadyExistsException("alice"));

        mvc(true).perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body("alice", "S3cretPass!")))
                .andExpect(status().isConflict());
    }

    @Test
    void disabledRegistrationReturns403() throws Exception {
        mvc(false).perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body("alice", "S3cretPass!")))
                .andExpect(status().isForbidden());
        verify(userService, never()).register(anyString(), anyString());
    }

    @Test
    void requestToStringMasksPassword() {
        assertThat(new RegisterRequest("alice", "S3cretPass!").toString()).doesNotContain("S3cretPass!");
    }
}
