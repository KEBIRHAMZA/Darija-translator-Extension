package com.example.darija.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class AppPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(Config.class);

    @Test
    void bindsDefaultsFromApplicationYml() {
        runner.run(ctx -> {
            AppProperties props = ctx.getBean(AppProperties.class);
            assertThat(props.llm().provider()).isEqualTo("gemini");
            assertThat(props.llm().gemini().model()).isEqualTo("gemini-3.5-flash-lite");
            assertThat(props.llm().ollama().model()).isEqualTo("qwen2.5:3b");
            assertThat(props.limits().maxTextLength()).isEqualTo(5000);
            assertThat(props.rateLimit().perMinute()).isEqualTo(30);
            assertThat(props.security().registrationEnabled()).isTrue();
            assertThat(props.cors().allowedOrigins())
                    .containsExactly("http://localhost:5173", "chrome-extension://*");
        });
    }

    @Test
    void overridesAreApplied() {
        runner.withPropertyValues("app.limits.max-text-length=10", "app.llm.gemini.model=other")
                .run(ctx -> {
                    AppProperties props = ctx.getBean(AppProperties.class);
                    assertThat(props.limits().maxTextLength()).isEqualTo(10);
                    assertThat(props.llm().gemini().model()).isEqualTo("other");
                });
    }

    @Test
    void secretsAreMaskedInToString() {
        runner.withPropertyValues("app.llm.gemini.api-key=super-secret", "app.security.seed-user.password=pw123")
                .run(ctx -> {
                    AppProperties props = ctx.getBean(AppProperties.class);
                    assertThat(props.toString()).doesNotContain("super-secret").doesNotContain("pw123");
                });
    }

    @EnableConfigurationProperties(AppProperties.class)
    static class Config {
    }
}
