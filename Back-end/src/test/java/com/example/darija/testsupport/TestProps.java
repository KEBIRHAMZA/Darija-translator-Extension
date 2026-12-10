package com.example.darija.testsupport;

import com.example.darija.config.AppProperties;
import java.util.List;

/** Builds {@link AppProperties} instances for plain unit tests. */
public final class TestProps {

    private TestProps() {
    }

    public static AppProperties.Gemini gemini(String apiKey) {
        return new AppProperties.Gemini(apiKey, "gemini-test", "https://generativelanguage.googleapis.com/v1beta",
                1000, 1000, 0);
    }

    public static AppProperties appProperties(int maxTextLength, int perMinute) {
        return new AppProperties(
                new AppProperties.Llm("stub", gemini("test-key"),
                        new AppProperties.Ollama("http://localhost:11434", "qwen2.5:3b", 1000)),
                new AppProperties.Security(true, new AppProperties.SeedUser("", "")),
                new AppProperties.Cors(List.of("http://localhost:5173")),
                new AppProperties.Limits(maxTextLength),
                new AppProperties.RateLimit(perMinute, perMinute));
    }

    public static AppProperties appProperties() {
        return appProperties(5000, 30);
    }
}
