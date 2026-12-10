package com.example.darija.controller;

import com.example.darija.dto.TranslationRequest;
import com.example.darija.dto.TranslationResponse;
import com.example.darija.service.RateLimiter;
import com.example.darija.service.TranslationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** REST resource exposing the translation business method. Kept thin: all logic is in the service. */
@RestController
@RequestMapping("/api")
@Tag(name = "Translation")
public class TranslatorResource {

    private static final Logger log = LoggerFactory.getLogger(TranslatorResource.class);

    private final TranslationService translationService;
    private final RateLimiter rateLimiter;

    public TranslatorResource(TranslationService translationService, RateLimiter rateLimiter) {
        this.translationService = translationService;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/translate")
    @Operation(summary = "Translate text into Moroccan Arabic (Darija)",
            description = "Requires HTTP Basic credentials with role USER. Rate limited per user.")
    @PreAuthorize("hasRole('USER')")
    public TranslationResponse translate(@Valid @RequestBody TranslationRequest request,
                                         Authentication authentication) {
        rateLimiter.check("translate:" + authentication.getName());
        TranslationResponse response = translationService.translate(request);
        // Metadata only: the user's text is never logged at INFO.
        log.info("translate user={} textLength={} script={} detected={} latencyMs={}",
                authentication.getName(), request.text().length(), response.script(),
                response.detectedSourceLanguage(), response.latencyMs());
        return response;
    }
}
