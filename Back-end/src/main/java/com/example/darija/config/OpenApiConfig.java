package com.example.darija.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** OpenAPI metadata with an HTTP Basic scheme so Swagger UI's "Authorize" button works. */
@Configuration
public class OpenApiConfig {

    static final String BASIC_AUTH = "basicAuth";

    @Bean
    public OpenAPI darijaOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Darija Translator API")
                        .version("1.0")
                        .description("Translates text into Moroccan Arabic (Darija) with an LLM. "
                                + "Protected endpoints use HTTP Basic authentication."))
                .components(new Components().addSecuritySchemes(BASIC_AUTH,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("basic")))
                .addSecurityItem(new SecurityRequirement().addList(BASIC_AUTH));
    }
}
