package com.example.darija.controller;

import com.example.darija.config.AppProperties;
import com.example.darija.dto.RegisterRequest;
import com.example.darija.dto.UserResponse;
import com.example.darija.exception.RegistrationDisabledException;
import com.example.darija.service.RateLimiter;
import com.example.darija.user.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Public registration and the authenticated "who am I" endpoint. */
@RestController
@RequestMapping("/api")
@Tag(name = "Authentication")
public class AuthController {

    private final UserService userService;
    private final AppProperties properties;
    private final RateLimiter rateLimiter;

    public AuthController(UserService userService, AppProperties properties, RateLimiter rateLimiter) {
        this.userService = userService;
        this.properties = properties;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/auth/register")
    @SecurityRequirements()
    @Operation(summary = "Register a new user (public, role USER)")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request, HttpServletRequest http) {
        if (!properties.security().registrationEnabled()) {
            throw new RegistrationDisabledException();
        }
        rateLimiter.check("register:" + http.getRemoteAddr(), properties.rateLimit().registerPerMinute());
        return UserResponse.from(userService.register(request.username(), request.password()));
    }

    /** Lets clients verify credentials at login time. */
    @GetMapping("/me")
    @Operation(summary = "Return the authenticated user (use it to verify credentials)")
    public UserResponse me(Authentication authentication) {
        List<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .map(role -> role.startsWith("ROLE_") ? role.substring("ROLE_".length()) : role)
                .sorted()
                .toList();
        return new UserResponse(authentication.getName(), roles);
    }
}
