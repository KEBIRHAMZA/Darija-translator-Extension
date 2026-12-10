package com.example.darija.controller;

import com.example.darija.dto.HealthResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public liveness probe used by Docker and monitoring. */
@RestController
@RequestMapping("/api")
@Tag(name = "Health")
public class HealthController {

    @GetMapping("/health")
    @SecurityRequirements()
    @Operation(summary = "Public liveness probe")
    public HealthResponse health() {
        return new HealthResponse("UP");
    }
}
