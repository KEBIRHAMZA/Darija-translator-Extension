package com.example.darija.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.darija.dto.TranslationRequest;
import com.example.darija.dto.TranslationResponse;
import com.example.darija.exception.BadRequestException;
import com.example.darija.exception.LlmUpstreamException;
import com.example.darija.exception.TextTooLongException;
import com.example.darija.llm.LlmClient;
import com.example.darija.llm.LlmOutputParser;
import com.example.darija.llm.PromptFactory;
import com.example.darija.testsupport.TestProps;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TranslationServiceTest {

    private static final String GOOD_OUTPUT = "{\"detectedSourceLanguage\":\"English\",\"translation\":\"السلام، كيداير؟\"}";

    @Mock
    LlmClient llmClient;

    TranslationService service;

    @BeforeEach
    void setUp() {
        service = new TranslationService(llmClient, new PromptFactory(),
                new LlmOutputParser(new ObjectMapper()), TestProps.appProperties(50, 30));
    }

    @Test
    void returnsParsedTranslation() {
        when(llmClient.generate(anyString(), anyString())).thenReturn(GOOD_OUTPUT);
        when(llmClient.modelName()).thenReturn("test-model");

        TranslationResponse response = service.translate(new TranslationRequest("Hello, how are you?", null, null));

        assertThat(response.originalText()).isEqualTo("Hello, how are you?");
        assertThat(response.detectedSourceLanguage()).isEqualTo("English");
        assertThat(response.targetLanguage()).isEqualTo("Moroccan Arabic (Darija)");
        assertThat(response.script()).isEqualTo("arabic");
        assertThat(response.translation()).isEqualTo("السلام، كيداير؟");
        assertThat(response.model()).isEqualTo("test-model");
        assertThat(response.latencyMs()).isGreaterThanOrEqualTo(0);
    }

    @Test
    void passesScriptAndSourceLanguageIntoPrompts() {
        when(llmClient.generate(anyString(), anyString())).thenReturn(GOOD_OUTPUT);

        TranslationResponse response = service.translate(new TranslationRequest("Bonjour", "fr", "LATIN"));

        assertThat(response.script()).isEqualTo("latin");
        verify(llmClient).generate(org.mockito.ArgumentMatchers.contains("Latin letters"),
                org.mockito.ArgumentMatchers.contains("Source language: fr"));
    }

    @Test
    void rejectsTextOverTheConfiguredLimitWithoutCallingTheLlm() {
        TranslationRequest request = new TranslationRequest("x".repeat(51), null, null);

        assertThatThrownBy(() -> service.translate(request)).isInstanceOf(TextTooLongException.class);
        verifyNoInteractions(llmClient);
    }

    @Test
    void acceptsTextExactlyAtTheLimit() {
        when(llmClient.generate(anyString(), anyString())).thenReturn(GOOD_OUTPUT);
        assertThat(service.translate(new TranslationRequest("x".repeat(50), null, null))).isNotNull();
    }

    @Test
    void rejectsUnknownScript() {
        assertThatThrownBy(() -> service.translate(new TranslationRequest("hi", null, "cyrillic")))
                .isInstanceOf(BadRequestException.class);
        verify(llmClient, never()).generate(anyString(), anyString());
    }

    @Test
    void malformedModelOutputBecomesUpstreamError() {
        when(llmClient.generate(anyString(), anyString())).thenReturn("Sorry, I cannot do that.");

        assertThatThrownBy(() -> service.translate(new TranslationRequest("hi", null, null)))
                .isInstanceOf(LlmUpstreamException.class);
    }

    @Test
    void clientFailuresPropagate() {
        when(llmClient.generate(anyString(), anyString())).thenThrow(new LlmUpstreamException("down"));

        assertThatThrownBy(() -> service.translate(new TranslationRequest("hi", null, null)))
                .isInstanceOf(LlmUpstreamException.class).hasMessage("down");
    }
}
