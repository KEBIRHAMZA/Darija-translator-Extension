package com.example.darija.exception;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.darija.dto.TranslationRequest;
import jakarta.validation.Valid;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

class ApiExceptionHandlerTest {

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new Thrower())
            .setControllerAdvice(new ApiExceptionHandler())
            .build();

    @Test
    void mapsTextTooLongTo413() throws Exception {
        mvc.perform(get("/t/too-long"))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.status").value(413))
                .andExpect(jsonPath("$.error").value("Payload Too Large"))
                .andExpect(jsonPath("$.message").value("text must not exceed 10 characters"))
                .andExpect(jsonPath("$.path").value("/t/too-long"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void mapsConflictTo409() throws Exception {
        mvc.perform(get("/t/conflict")).andExpect(status().isConflict());
    }

    @Test
    void mapsRateLimitTo429WithRetryAfter() throws Exception {
        mvc.perform(get("/t/limited"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "42"));
    }

    @Test
    void mapsUpstreamFailureTo502() throws Exception {
        mvc.perform(get("/t/upstream"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message").value("LLM provider returned HTTP 503"));
    }

    @Test
    void unexpectedErrorsReturn500WithoutLeakingDetails() throws Exception {
        mvc.perform(get("/t/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("Unexpected server error"));
    }

    @Test
    void validationFailureReturns400WithFieldMessage() throws Exception {
        mvc.perform(post("/t/validate").contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("text must not be blank"));
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        mvc.perform(post("/t/validate").contentType(MediaType.APPLICATION_JSON).content("{nope"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed or missing JSON request body"));
    }

    @Test
    void wrongMethodReturns405() throws Exception {
        mvc.perform(get("/t/validate")).andExpect(status().isMethodNotAllowed());
    }

    @RestController
    static class Thrower {
        @GetMapping("/t/too-long")
        void tooLong() {
            throw new TextTooLongException(10);
        }

        @GetMapping("/t/conflict")
        void conflict() {
            throw new UsernameAlreadyExistsException("alice");
        }

        @GetMapping("/t/limited")
        void limited() {
            throw new RateLimitExceededException(42);
        }

        @GetMapping("/t/upstream")
        void upstream() {
            throw new LlmUpstreamException("LLM provider returned HTTP 503");
        }

        @GetMapping("/t/boom")
        void boom() {
            throw new IllegalStateException("secret internal detail");
        }

        @PostMapping("/t/validate")
        void validate(@Valid @RequestBody TranslationRequest request) {
        }
    }
}
