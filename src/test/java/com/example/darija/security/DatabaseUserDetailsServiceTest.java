package com.example.darija.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.darija.user.User;
import com.example.darija.user.UserRepository;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

class DatabaseUserDetailsServiceTest {

    private final UserRepository repository = mock(UserRepository.class);
    private final DatabaseUserDetailsService service = new DatabaseUserDetailsService(repository);

    @Test
    void mapsStoredUserToUserDetails() {
        when(repository.findByUsername("root")).thenReturn(
                Optional.of(new User(1L, "root", "$2a$hash", "ADMIN,USER", true, Instant.now())));

        UserDetails details = service.loadUserByUsername("root");

        assertThat(details.getUsername()).isEqualTo("root");
        assertThat(details.getPassword()).isEqualTo("$2a$hash");
        assertThat(details.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_ADMIN", "ROLE_USER");
        assertThat(details.isEnabled()).isTrue();
    }

    @Test
    void disabledFlagIsHonoured() {
        when(repository.findByUsername("off")).thenReturn(
                Optional.of(new User(2L, "off", "h", "USER", false, Instant.now())));

        assertThat(service.loadUserByUsername("off").isEnabled()).isFalse();
    }

    @Test
    void unknownUserThrows() {
        when(repository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loadUserByUsername("ghost")).isInstanceOf(UsernameNotFoundException.class);
    }
}
