package com.example.darija.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.darija.testsupport.TestProps;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

class CorsConfigurationTest {

    private CorsConfiguration configFor(String origin, java.util.List<String> allowed) {
        var base = TestProps.appProperties();
        var props = new com.example.darija.config.AppProperties(base.llm(), base.security(),
                new com.example.darija.config.AppProperties.Cors(allowed), base.limits(), base.rateLimit());
        CorsConfigurationSource source = new SecurityConfig().corsConfigurationSource(props);
        return source.getCorsConfiguration(new MockHttpServletRequest("POST", "/api/translate"));
    }

    @Test
    void allowsConfiguredWebOriginAndChromeExtensions() {
        CorsConfiguration config = configFor("x", java.util.List.of("http://localhost:5173", "chrome-extension://*"));

        assertThat(config.checkOrigin("http://localhost:5173")).isEqualTo("http://localhost:5173");
        assertThat(config.checkOrigin("chrome-extension://abcdefghijklmnop")).isNotNull();
    }

    @Test
    void rejectsOtherOrigins() {
        CorsConfiguration config = configFor("x", java.util.List.of("http://localhost:5173", "chrome-extension://*"));

        assertThat(config.checkOrigin("https://evil.example")).isNull();
    }

    @Test
    void allowsAuthorizationHeaderWithoutCredentialsMode() {
        CorsConfiguration config = configFor("x", java.util.List.of("http://localhost:5173"));

        assertThat(config.getAllowedHeaders()).contains("Authorization", "Content-Type");
        assertThat(config.getAllowCredentials()).isFalse();
    }
}
