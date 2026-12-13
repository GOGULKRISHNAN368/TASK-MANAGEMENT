package com.example.taskmanagement.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.Optional;

import com.example.taskmanagement.user.entity.User;
import com.example.taskmanagement.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

    private static final PasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();
    private static final String STRONG_HASH = PASSWORD_ENCODER.encode("Strong!Admin#Pass987");

    @Mock
    private UserRepository userRepository;

    @Test
    void loadsNormalizedUserDetails() {
        CustomUserDetailsService service = new CustomUserDetailsService(
                userRepository, PASSWORD_ENCODER, new MockEnvironment(), "", "");
        User user = new User("Arun", "arun@example.com", "$2a$10$hash");
        when(userRepository.findByEmailIgnoreCase("arun@example.com")).thenReturn(Optional.of(user));

        UserDetails details = service.loadUserByUsername(" ARUN@EXAMPLE.COM ");

        assertThat(details.getUsername()).isEqualTo("arun@example.com");
        assertThat(details.getPassword()).isEqualTo("$2a$10$hash");
        assertThat(details.getAuthorities()).extracting("authority").containsExactly("ROLE_USER");
    }

    @Test
    void throwsWhenUserNotFoundOrEmailNull() {
        CustomUserDetailsService service = new CustomUserDetailsService(
                userRepository, PASSWORD_ENCODER, new MockEnvironment(), "", null);
        when(userRepository.findByEmailIgnoreCase("")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.loadUserByUsername(null))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void loadsConfiguredAdminUserAndFallsBackToDatabaseUsers() {
        MockEnvironment prodEnv = new MockEnvironment().withProperty("dummy", "1");
        prodEnv.setActiveProfiles("prod");
        CustomUserDetailsService service = new CustomUserDetailsService(
                userRepository, PASSWORD_ENCODER, prodEnv, "ops-lead@company.com", STRONG_HASH);

        UserDetails adminDetails = service.loadUserByUsername(" OPS-LEAD@COMPANY.COM ");
        assertThat(adminDetails.getUsername()).isEqualTo("ops-lead@company.com");
        assertThat(adminDetails.getPassword()).isEqualTo(STRONG_HASH);
        assertThat(adminDetails.getAuthorities()).extracting("authority").containsExactly("ROLE_ADMIN");

        User regularUser = new User("Meera", "meera@example.com", "$2a$10$userhash");
        when(userRepository.findByEmailIgnoreCase("meera@example.com")).thenReturn(Optional.of(regularUser));
        UserDetails regularDetails = service.loadUserByUsername("meera@example.com");
        assertThat(regularDetails.getAuthorities()).extracting("authority").containsExactly("ROLE_USER");
    }

    @Test
    void rejectsMissingMismatchedOrInsecureAdminCredentials() {
        MockEnvironment prodEnv = new MockEnvironment();
        prodEnv.setActiveProfiles("prod");
        assertThatThrownBy(() -> new CustomUserDetailsService(
                userRepository, PASSWORD_ENCODER, prodEnv, "", STRONG_HASH))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("must be configured when prod profile is active");

        assertThatThrownBy(() -> new CustomUserDetailsService(
                userRepository, PASSWORD_ENCODER, prodEnv, "ops-lead@company.com", ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("must be configured when prod profile is active");

        MockEnvironment localEnv = new MockEnvironment();
        assertThatThrownBy(() -> new CustomUserDetailsService(
                userRepository, PASSWORD_ENCODER, localEnv, "ops-lead@company.com", ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("configured together");

        assertThatThrownBy(() -> new CustomUserDetailsService(
                userRepository, PASSWORD_ENCODER, localEnv, "", STRONG_HASH))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("configured together");

        assertThatThrownBy(() -> new CustomUserDetailsService(
                userRepository, PASSWORD_ENCODER, localEnv, "admin@example.com", STRONG_HASH))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Insecure default APP_ADMIN_USERNAME");

        assertThatThrownBy(() -> new CustomUserDetailsService(
                userRepository, PASSWORD_ENCODER, localEnv, "ops-lead@company.com", "plaintext-secret"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("valid BCrypt hash");

        String weakHash = PASSWORD_ENCODER.encode("admin123");
        assertThatThrownBy(() -> new CustomUserDetailsService(
                userRepository, PASSWORD_ENCODER, localEnv, "ops-lead@company.com", weakHash))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Insecure default password");
    }
}
