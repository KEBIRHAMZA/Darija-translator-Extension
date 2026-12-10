package com.example.darija.service;

import com.example.darija.config.AppProperties;
import com.example.darija.dto.Script;
import com.example.darija.dto.TranslationRequest;
import com.example.darija.dto.TranslationResponse;
import com.example.darija.exception.BadRequestException;
import com.example.darija.exception.TextTooLongException;
import com.example.darija.llm.LlmClient;
import com.example.darija.llm.LlmOutputParser;
import com.example.darija.llm.PromptFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Orchestrates prompt building, the LLM call and parsing of its answer. */
@Service
public class TranslationService {

    static final String TARGET_LANGUAGE = "Moroccan Arabic (Darija)";
    private static final Logger log = LoggerFactory.getLogger(TranslationService.class);

    private final LlmClient llmClient;
    private final PromptFactory promptFactory;
    private final LlmOutputParser parser;
    private final AppProperties properties;

    public TranslationService(LlmClient llmClient, PromptFactory promptFactory,
                              LlmOutputParser parser, AppProperties properties) {
        this.llmClient = llmClient;
        this.promptFactory = promptFactory;
        this.parser = parser;
        this.properties = properties;
    }

    public TranslationResponse translate(TranslationRequest request) {
        String text = request.text();
        int max = properties.limits().maxTextLength();
        if (text.length() > max) {
            throw new TextTooLongException(max);
        }
        Script script = parseScript(request.script());
        String source = request.sourceLanguage() == null || request.sourceLanguage().isBlank()
                ? "auto" : request.sourceLanguage().trim();

        long start = System.nanoTime();
        String raw = llmClient.generate(promptFactory.systemPrompt(script), promptFactory.userPrompt(text, source));
        LlmOutputParser.ParsedTranslation parsed = parser.parse(raw);
        long latencyMs = (System.nanoTime() - start) / 1_000_000;

        log.debug("Translation done: chars={}, script={}, latencyMs={}", text.length(), script, latencyMs);
        return new TranslationResponse(text, parsed.detectedSourceLanguage(), TARGET_LANGUAGE,
                script.wireName(), parsed.translation(), llmClient.modelName(), latencyMs);
    }

    private static Script parseScript(String value) {
        try {
            return Script.fromRequest(value);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("script must be 'arabic' or 'latin'");
        }
    }
}
