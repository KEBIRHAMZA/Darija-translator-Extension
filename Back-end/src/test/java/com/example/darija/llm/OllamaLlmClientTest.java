package com.example.darija.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.example.darija.config.AppProperties;
import com.example.darija.exception.LlmUpstreamException;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class OllamaLlmClientTest {

    private final RestClient.Builder builder = RestClient.builder().baseUrl("http://localhost:11434");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final OllamaLlmClient client = new OllamaLlmClient(
            new AppProperties.Ollama("http://localhost:11434", "qwen2.5:3b", 1000), builder.build());

    @Test
    void callsChatEndpointAndReturnsContent() {
        server.expect(requestTo(endsWith("/api/chat")))
                .andExpect(jsonPath("$.model").value("qwen2.5:3b"))
                .andExpect(jsonPath("$.stream").value(false))
                .andExpect(jsonPath("$.format").value("json"))
                .andExpect(jsonPath("$.messages[0].role").value("system"))
                .andExpect(jsonPath("$.messages[1].content").value("USER"))
                .andRespond(withSuccess("{\"message\":{\"role\":\"assistant\",\"content\":\"{\\\"translation\\\":\\\"ok\\\"}\"}}",
                        MediaType.APPLICATION_JSON));

        assertThat(client.generate("SYS", "USER")).isEqualTo("{\"translation\":\"ok\"}");
        assertThat(client.modelName()).isEqualTo("qwen2.5:3b");
        server.verify();
    }

    @Test
    void serverErrorBecomesUpstreamException() {
        server.expect(requestTo(endsWith("/api/chat"))).andRespond(withServerError());

        assertThatThrownBy(() -> client.generate("s", "u"))
                .isInstanceOf(LlmUpstreamException.class).hasMessage("Ollama returned HTTP 500");
    }

    @Test
    void emptyContentBecomesUpstreamException() {
        server.expect(requestTo(endsWith("/api/chat")))
                .andRespond(withSuccess("{\"message\":{\"content\":\"\"}}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.generate("s", "u")).isInstanceOf(LlmUpstreamException.class);
    }
}
