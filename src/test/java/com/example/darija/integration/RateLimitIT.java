package com.example.darija.integration;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = {"app.rate-limit.per-minute=2", "app.rate-limit.register-per-minute=2"})
class RateLimitIT extends AbstractApiTest {

    @Test
    void translateReturns429AfterTheLimitIsReached() throws Exception {
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/translate").with(httpBasic(SEED_USER, SEED_PASSWORD))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"hi\"}"))
                    .andExpect(status().isOk());
        }

        mvc.perform(post("/api/translate").with(httpBasic(SEED_USER, SEED_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"hi\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.error").value("Too Many Requests"));
    }

    @Test
    void registrationIsRateLimitedPerIp() throws Exception {
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"limited" + i + "\",\"password\":\"S3cretPass!\"}"))
                    .andExpect(status().isCreated());
        }

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"limited9\",\"password\":\"S3cretPass!\"}"))
                .andExpect(status().isTooManyRequests());
    }
}
