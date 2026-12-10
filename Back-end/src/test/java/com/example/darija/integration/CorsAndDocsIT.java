package com.example.darija.integration;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class CorsAndDocsIT extends AbstractApiTest {

    private MockHttpServletRequestBuilder preflight(String origin) {
        return options("/api/translate")
                .header("Origin", origin)
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "authorization,content-type");
    }

    @Test
    void preflightFromReactAppIsAllowedWithoutCredentials() throws Exception {
        mvc.perform(preflight("http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    @Test
    void preflightFromChromeExtensionIsAllowed() throws Exception {
        mvc.perform(preflight("chrome-extension://abcdefghijklmnopabcdefghijklmnop"))
                .andExpect(status().isOk())
                .andExpect(header().exists("Access-Control-Allow-Origin"));
    }

    @Test
    void preflightFromUnknownOriginIsRejected() throws Exception {
        mvc.perform(preflight("https://evil.example")).andExpect(status().isForbidden());
    }

    @Test
    void errorResponsesAlsoCarryCorsHeaders() throws Exception {
        mvc.perform(get("/api/me").header("Origin", "http://localhost:5173"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    @Test
    void apiDocsRequireAuthenticationOutsideTheDevProfile() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isUnauthorized());
    }

    @Test
    void apiDocsDescribeTheEndpointsAndBasicAuthScheme() throws Exception {
        mvc.perform(get("/v3/api-docs").with(httpBasic(SEED_USER, SEED_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/translate'].post").exists())
                .andExpect(jsonPath("$.paths['/api/auth/register'].post").exists())
                .andExpect(jsonPath("$.paths['/api/me'].get").exists())
                .andExpect(jsonPath("$.components.securitySchemes.basicAuth.scheme").value("basic"))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("passwordHash"))));
    }
}
