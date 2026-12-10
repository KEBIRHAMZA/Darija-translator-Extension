package com.example.darija.testsupport;

import com.example.darija.llm.LlmClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Test double activated with {@code app.llm.provider=stub}: integration tests never reach the network.
 * Found by component scanning because test classes share the application's base package.
 */
@Component
@ConditionalOnProperty(name = "app.llm.provider", havingValue = "stub")
public class StubLlmClient implements LlmClient {

    public static final String DEFAULT_RESPONSE =
            "{\"detectedSourceLanguage\":\"English\",\"translation\":\"السلام، كيداير؟\"}";

    private volatile String response = DEFAULT_RESPONSE;
    private volatile RuntimeException failure;
    private volatile String lastSystemPrompt;
    private volatile String lastUserPrompt;

    @Override
    public String generate(String systemPrompt, String userPrompt) {
        this.lastSystemPrompt = systemPrompt;
        this.lastUserPrompt = userPrompt;
        if (failure != null) {
            throw failure;
        }
        return response;
    }

    @Override
    public String modelName() {
        return "stub-model";
    }

    public void respondWith(String raw) {
        this.response = raw;
        this.failure = null;
    }

    public void failWith(RuntimeException exception) {
        this.failure = exception;
    }

    public void reset() {
        this.response = DEFAULT_RESPONSE;
        this.failure = null;
        this.lastSystemPrompt = null;
        this.lastUserPrompt = null;
    }

    public String lastSystemPrompt() {
        return lastSystemPrompt;
    }

    public String lastUserPrompt() {
        return lastUserPrompt;
    }
}
