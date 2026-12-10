package com.example.darija.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ScriptTest {

    @Test
    void defaultsToArabic() {
        assertThat(Script.fromRequest(null)).isEqualTo(Script.ARABIC);
        assertThat(Script.fromRequest("  ")).isEqualTo(Script.ARABIC);
    }

    @Test
    void parsesCaseInsensitively() {
        assertThat(Script.fromRequest("LATIN")).isEqualTo(Script.LATIN);
        assertThat(Script.fromRequest(" Arabic ")).isEqualTo(Script.ARABIC);
        assertThat(Script.LATIN.wireName()).isEqualTo("latin");
    }

    @Test
    void rejectsUnknownValues() {
        assertThatThrownBy(() -> Script.fromRequest("klingon")).isInstanceOf(IllegalArgumentException.class);
    }
}
