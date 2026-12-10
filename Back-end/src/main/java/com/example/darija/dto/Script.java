package com.example.darija.dto;

import java.util.Locale;

/** Output script of the Darija translation. */
public enum Script {
    ARABIC, LATIN;

    /** Parses the request value; null or blank means {@link #ARABIC}. */
    public static Script fromRequest(String value) {
        if (value == null || value.isBlank()) {
            return ARABIC;
        }
        return switch (value.trim().toLowerCase(Locale.ROOT)) {
            case "latin" -> LATIN;
            case "arabic" -> ARABIC;
            default -> throw new IllegalArgumentException("Unsupported script: " + value);
        };
    }

    public String wireName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
