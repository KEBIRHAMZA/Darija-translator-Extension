package com.example.darija.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Typed view of the {@code app.*} configuration tree (see application.yml).
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(Llm llm, Security security, Cors cors, Limits limits, RateLimit rateLimit) {

    /** LLM provider selection ({@code gemini} or {@code ollama}) and provider settings. */
    public record Llm(String provider, Gemini gemini, Ollama ollama) {
    }

    public record Gemini(String apiKey, String model, String baseUrl,
                         int connectTimeoutMs, int readTimeoutMs, long retryBackoffMs) {
        @Override
        public String toString() {
            return "Gemini[model=" + model + ", baseUrl=" + baseUrl + ", apiKey=****]";
        }
    }

    public record Ollama(String baseUrl, String model, int readTimeoutMs) {
    }

    public record Security(boolean registrationEnabled, SeedUser seedUser) {
    }

    public record SeedUser(String username, String password) {
        @Override
        public String toString() {
            return "SeedUser[username=" + username + ", password=****]";
        }
    }

    public record Cors(List<String> allowedOrigins) {
    }

    public record Limits(int maxTextLength) {
    }

    public record RateLimit(int perMinute, int registerPerMinute) {
    }
}
