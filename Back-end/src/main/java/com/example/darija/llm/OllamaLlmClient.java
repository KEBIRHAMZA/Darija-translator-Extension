package com.example.darija.llm;

import com.example.darija.config.AppProperties;
import com.example.darija.exception.LlmUpstreamException;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Optional provider for a local lightweight LLM served by Ollama (e.g. qwen2.5:3b).
 * Enabled with {@code app.llm.provider=ollama}.
 */
@Component
@ConditionalOnProperty(name = "app.llm.provider", havingValue = "ollama")
public class OllamaLlmClient implements LlmClient {

    private final AppProperties.Ollama config;
    private final RestClient restClient;

    @Autowired
    public OllamaLlmClient(AppProperties properties, RestClient.Builder builder) {
        this(properties.llm().ollama(), build(properties.llm().ollama(), builder));
    }

    OllamaLlmClient(AppProperties.Ollama config, RestClient restClient) {
        this.config = config;
        this.restClient = restClient;
    }

    private static RestClient build(AppProperties.Ollama config, RestClient.Builder builder) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(config.readTimeoutMs());
        return builder.baseUrl(config.baseUrl()).requestFactory(factory).build();
    }

    @Override
    public String generate(String systemPrompt, String userPrompt) {
        Map<String, Object> body = Map.of(
                "model", config.model(),
                "stream", false,
                "format", "json",
                "options", Map.of("temperature", 0.2),
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)));
        try {
            JsonNode response = restClient.post()
                    .uri("/api/chat")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            JsonNode content = response == null ? null : response.path("message").path("content");
            if (content == null || !content.isTextual() || content.asText().isBlank()) {
                throw new LlmUpstreamException("Ollama returned no content");
            }
            return content.asText();
        } catch (RestClientResponseException e) {
            throw new LlmUpstreamException("Ollama returned HTTP " + e.getStatusCode().value(), e);
        } catch (RestClientException e) {
            throw new LlmUpstreamException("Failed to call Ollama at the configured URL", e);
        }
    }

    @Override
    public String modelName() {
        return config.model();
    }
}
