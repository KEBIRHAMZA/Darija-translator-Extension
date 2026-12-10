package com.example.darija.security;

import com.example.darija.config.AppProperties;
import com.example.darija.user.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Creates the initial admin from {@code app.security.seed-user.*} at startup if it does not exist yet.
 * When username or password is empty (the default outside the dev profile) nothing is seeded.
 */
@Component
public class SeedUserInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedUserInitializer.class);

    private final UserService userService;
    private final AppProperties.SeedUser seedUser;

    public SeedUserInitializer(UserService userService, AppProperties properties) {
        this.userService = userService;
        this.seedUser = properties.security().seedUser();
    }

    @Override
    public void run(ApplicationArguments args) {
        if (seedUser == null || isBlank(seedUser.username()) || isBlank(seedUser.password())) {
            log.info("No seed user configured (APP_USER / APP_PASSWORD not set): skipping seeding");
            return;
        }
        userService.seed(seedUser.username().trim(), seedUser.password());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
