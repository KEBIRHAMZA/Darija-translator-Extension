package com.example.darija.llm;

import com.example.darija.config.AppProperties;
import com.example.darija.exception.LlmUpstreamException;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/** Calls the Gemini REST API ({@code models/{model}:generateContent}) in JSON response mode. */
@Component
@ConditionalOnProperty(name = "app.llm.provider", havingValue = "gemini", matchIfMissing = true)
public class GeminiLlmClient implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiLlmClient.class);
    /** One initial call plus one retry. */
    private static final int MAX_ATTEMPTS = 2;

    private final AppProperties.Gemini config;
    private final RestClient restClient;

    @Autowired
    public GeminiLlmClient(AppProperties properties, RestClient.Builder builder) {
        this(properties.llm().gemini(), buildRestClient(properties.llm().gemini(), builder));
    }

    GeminiLlmClient(AppProperties.Gemini config, RestClient restClient) {
        this.config = config;
        this.restClient = restClient;
    }

    private static RestClient buildRestClient(AppProperties.Gemini config, RestClient.Builder builder) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(config.connectTimeoutMs());
        factory.setReadTimeout(config.readTimeoutMs());
        return builder.baseUrl(config.baseUrl()).requestFactory(factory).build();
    }

    @Override
    public String generate(String systemPrompt, String userPrompt) {
        if (config.apiKey() == null || config.apiKey().isBlank()) {
            throw new LlmUpstreamException("LLM API key is not configured on the server");
        }
        Map<String, Object> body = Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", systemPrompt))),
                "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", userPrompt)))),
                "generationConfig", Map.of("temperature", 0.2, "responseMimeType", "application/json"));
        for (int attempt = 1; ; attempt++) {
            try {
                JsonNode response = restClient.post()
                        .uri("/models/{model}:generateContent", config.model())
                        .header("x-goog-api-key", config.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(body)
                        .retrieve()
                        .body(JsonNode.class);
                return extractText(response);
            } catch (RestClientResponseException e) {
                int code = e.getStatusCode().value();
                boolean retryable = code == 429 || code >= 500;
                if (retryable && attempt < MAX_ATTEMPTS) {
                    log.warn("Gemini returned HTTP {} (attempt {}/{}), retrying", code, attempt, MAX_ATTEMPTS);
                    backoff(attempt);
                    continue;
                }
                throw new LlmUpstreamException("LLM provider returned HTTP " + code, e);
            } catch (ResourceAccessException e) {
                if (attempt < MAX_ATTEMPTS) {
                    log.warn("Gemini unreachable or timed out (attempt {}/{}), retrying", attempt, MAX_ATTEMPTS);
                    backoff(attempt);
                    continue;
                }
                throw new LlmUpstreamException("LLM provider is unreachable or timed out", e);
            } catch (RestClientException e) {
                throw new LlmUpstreamException("Failed to call the LLM provider", e);
            }
        }
    }

    private void backoff(int attempt) {
        long delay = config.retryBackoffMs() * attempt;
        if (delay <= 0) {
            return;
        }
        try {
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmUpstreamException("Interrupted while waiting to retry the LLM call", e);
        }
    }

    @Override
    public String modelName() {
        return config.model();
    }

    static String extractText(JsonNode response) {
        JsonNode parts = response == null
                ? null
                : response.path("candidates").path(0).path("content").path("parts");
        if (parts == null || !parts.isArray() || parts.isEmpty()) {
            throw new LlmUpstreamException("LLM provider returned no content");
        }
        StringBuilder text = new StringBuilder();
        for (JsonNode part : parts) {
            if (part.hasNonNull("text")) {
                text.append(part.get("text").asText());
            }
        }
        if (text.isEmpty()) {
            throw new LlmUpstreamException("LLM provider returned no content");
        }
        return text.toString();
    }
}
