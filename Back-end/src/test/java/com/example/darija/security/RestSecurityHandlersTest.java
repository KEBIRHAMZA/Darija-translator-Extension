package com.example.darija.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.darija.exception.JsonErrorWriter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;

class RestSecurityHandlersTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final JsonErrorWriter writer = new JsonErrorWriter(mapper);

    @Test
    void entryPointReturnsJson401WithBasicChallenge() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/translate");
        request.setRequestURI("/api/translate");
        MockHttpServletResponse response = new MockHttpServletResponse();

        new RestAuthenticationEntryPoint(writer).commence(request, response, new BadCredentialsException("x"));

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getHeader("WWW-Authenticate")).isEqualTo("Basic realm=\"Darija Translator\"");
        assertThat(response.getContentType()).startsWith("application/json");
        JsonNode body = mapper.readTree(response.getContentAsString());
        assertThat(body.get("status").asInt()).isEqualTo(401);
        assertThat(body.get("error").asText()).isEqualTo("Unauthorized");
        assertThat(body.get("path").asText()).isEqualTo("/api/translate");
        assertThat(body.has("timestamp")).isTrue();
    }

    @Test
    void accessDeniedHandlerReturnsJson403() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/admin");
        request.setRequestURI("/api/admin");
        MockHttpServletResponse response = new MockHttpServletResponse();

        new RestAccessDeniedHandler(writer).handle(request, response, new AccessDeniedException("no"));

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(mapper.readTree(response.getContentAsString()).get("error").asText()).isEqualTo("Forbidden");
    }
}
