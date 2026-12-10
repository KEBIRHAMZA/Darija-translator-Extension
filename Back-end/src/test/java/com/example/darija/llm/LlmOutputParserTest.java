package com.example.darija.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.darija.exception.LlmUpstreamException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class LlmOutputParserTest {

    private final LlmOutputParser parser = new LlmOutputParser(new ObjectMapper());

    @Test
    void parsesWellFormedJson() {
        var result = parser.parse("{\"detectedSourceLanguage\":\"English\",\"translation\":\"السلام\"}");
        assertThat(result.detectedSourceLanguage()).isEqualTo("English");
        assertThat(result.translation()).isEqualTo("السلام");
    }

    @Test
    void toleratesMarkdownFences() {
        var result = parser.parse("```json\n{\"detectedSourceLanguage\":\"French\",\"translation\":\"labas\"}\n```");
        assertThat(result.translation()).isEqualTo("labas");
    }

    @Test
    void toleratesSurroundingProse() {
        var result = parser.parse("Here you go: {\"translation\":\"ok\"} hope it helps");
        assertThat(result.translation()).isEqualTo("ok");
    }

    @Test
    void missingLanguageBecomesUnknown() {
        assertThat(parser.parse("{\"translation\":\"ok\"}").detectedSourceLanguage()).isEqualTo("Unknown");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "not json at all", "{broken", "[1,2,3]", "{\"translation\":\"\"}",
            "{\"translation\":null}", "{\"translation\":42}", "{\"detectedSourceLanguage\":\"English\"}", "\"text\""})
    void malformedOutputIsAnUpstreamError(String raw) {
        assertThatThrownBy(() -> parser.parse(raw))
                .isInstanceOf(LlmUpstreamException.class)
                .hasMessageContaining("invalid response");
    }
}
