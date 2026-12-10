package com.example.darija.llm;

/** Provider-neutral abstraction over a chat/completion LLM. */
public interface LlmClient {

    /**
     * Sends a system prompt and a user prompt and returns the raw model text.
     *
     * @throws com.example.darija.exception.LlmUpstreamException if the provider fails
     */
    String generate(String systemPrompt, String userPrompt);

    /** Model identifier echoed back to API clients. */
    default String modelName() {
        return "unknown";
    }
}
