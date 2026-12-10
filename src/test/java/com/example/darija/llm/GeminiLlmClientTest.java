package com.example.darija.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.example.darija.config.AppProperties;
import com.example.darija.exception.LlmUpstreamException;
import com.example.darija.testsupport.TestProps;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GeminiLlmClientTest {

    private static final String OK_BODY =
            "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"{\\\"translation\\\":\\\"salam\\\"}\"}]}}]}";

    private final RestClient.Builder builder =
            RestClient.builder().baseUrl("https://generativelanguage.googleapis.com/v1beta");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

    private GeminiLlmClient client(String apiKey) {
        AppProperties.Gemini config = TestProps.gemini(apiKey);
        return new GeminiLlmClient(config, builder.build());
    }

    @Test
    void sendsKeyInHeaderAndReturnsModelText() {
        server.expect(requestTo(endsWith("/models/gemini-test:generateContent")))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "secret-key"))
                .andExpect(jsonPath("$.generationConfig.responseMimeType").value("application/json"))
                .andExpect(jsonPath("$.systemInstruction.parts[0].text").value("SYS"))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value("USER"))
                .andRespond(withSuccess(OK_BODY, MediaType.APPLICATION_JSON));

        String text = client("secret-key").generate("SYS", "USER");

        assertThat(text).isEqualTo("{\"translation\":\"salam\"}");
        server.verify();
    }

    @Test
    void failsFastWhenApiKeyMissing() {
        assertThatThrownBy(() -> client("").generate("s", "u"))
                .isInstanceOf(LlmUpstreamException.class)
                .hasMessageContaining("not configured");
    }

    @Test
    void emptyCandidatesIsAnUpstreamError() {
        server.expect(requestTo(endsWith(":generateContent")))
                .andRespond(withSuccess("{\"candidates\":[]}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client("k").generate("s", "u")).isInstanceOf(LlmUpstreamException.class);
    }

    @Test
    void clientErrorIsMappedWithoutLeakingKey() {
        server.expect(requestTo(endsWith(":generateContent"))).andRespond(withStatus(HttpStatus.BAD_REQUEST));

        assertThatThrownBy(() -> client("super-secret").generate("s", "u"))
                .isInstanceOf(LlmUpstreamException.class)
                .hasMessage("LLM provider returned HTTP 400")
                .satisfies(e -> assertThat(e.getMessage()).doesNotContain("super-secret"));
    }

    @Test
    void retriesOnceOnServerErrorThenSucceeds() {
        server.expect(requestTo(endsWith(":generateContent"))).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        server.expect(requestTo(endsWith(":generateContent")))
                .andRespond(withSuccess(OK_BODY, MediaType.APPLICATION_JSON));

        assertThat(client("k").generate("s", "u")).contains("salam");
        server.verify();
    }

    @Test
    void retriesOnceOnRateLimitThenGivesUp() {
        server.expect(requestTo(endsWith(":generateContent"))).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        server.expect(requestTo(endsWith(":generateContent"))).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        assertThatThrownBy(() -> client("k").generate("s", "u"))
                .isInstanceOf(LlmUpstreamException.class)
                .hasMessage("LLM provider returned HTTP 429");
        server.verify();
    }

    @Test
    void doesNotRetryOtherClientErrors() {
        // A single expectation: a second request would fail the test.
        server.expect(requestTo(endsWith(":generateContent"))).andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThatThrownBy(() -> client("k").generate("s", "u")).isInstanceOf(LlmUpstreamException.class);
        server.verify();
    }
}
