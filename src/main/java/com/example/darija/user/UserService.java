package com.example.darija.user;

import com.example.darija.exception.BadRequestException;
import com.example.darija.exception.UsernameAlreadyExistsException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** Registration and seeding of users. Passwords are only ever stored as BCrypt hashes. */
@Service
public class UserService {

    static final String ROLE_USER = "USER";
    static final String ROLE_ADMIN_AND_USER = "ADMIN,USER";
    /** BCrypt only uses the first 72 bytes of the password. */
    private static final int BCRYPT_MAX_BYTES = 72;

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository repository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository repository, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    /** Self-registration: always creates a plain USER. */
    public User register(String username, String rawPassword) {
        return create(username, rawPassword, ROLE_USER);
    }

    /**
     * Creates the initial administrator (roles ADMIN and USER) unless the user already exists.
     *
     * @return true if the user was created
     */
    public boolean seed(String username, String rawPassword) {
        if (repository.existsByUsername(username)) {
            return false;
        }
        create(username, rawPassword, ROLE_ADMIN_AND_USER);
        log.info("Seeded initial user '{}' with roles {}", username, ROLE_ADMIN_AND_USER);
        return true;
    }

    private User create(String username, String rawPassword, String roles) {
        if (rawPassword.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            throw new BadRequestException("password must be at most 72 bytes when UTF-8 encoded");
        }
        if (repository.existsByUsername(username)) {
            throw new UsernameAlreadyExistsException(username);
        }
        User user = new User(null, username, passwordEncoder.encode(rawPassword), roles, true, Instant.now());
        try {
            return repository.save(user);
        } catch (DataAccessException e) {
            // Lost a race with a concurrent registration of the same name.
            if (repository.existsByUsername(username)) {
                throw new UsernameAlreadyExistsException(username);
            }
            throw e;
        }
    }
}
