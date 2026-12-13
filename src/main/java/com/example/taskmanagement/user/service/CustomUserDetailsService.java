package com.example.taskmanagement.user.service;

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import com.example.taskmanagement.user.entity.User;
import com.example.taskmanagement.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private static final Pattern BCRYPT_HASH_PATTERN =
            Pattern.compile("^\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}$");

    private static final Set<String> INSECURE_ADMIN_USERNAMES = Set.of(
            "admin", "administrator", "root", "user", "test", "default",
            "change-me", "changeme", "admin@example.com", "admin@localhost");

    private static final List<String> INSECURE_DEFAULT_PASSWORDS = List.of(
            "admin", "admin123", "password", "password123", "123456",
            "12345678", "changeme", "change-me", "change-me-admin", "secret");

    private final UserRepository userRepository;
    private final String adminUsername;
    private final String adminPasswordHash;

    public CustomUserDetailsService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            Environment environment,
            @Value("${app.admin.username:}") String adminUsername,
            @Value("${app.admin.password-hash:}") String adminPasswordHash) {
        this.userRepository = userRepository;
        this.adminUsername = trimToEmpty(adminUsername).toLowerCase();
        this.adminPasswordHash = trimToEmpty(adminPasswordHash);
        validateAdminCredentials(environment, passwordEncoder);
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        String normalized = trimToEmpty(email).toLowerCase();
        if (!adminUsername.isEmpty() && normalized.equals(adminUsername)) {
            return org.springframework.security.core.userdetails.User.withUsername(adminUsername)
                    .password(adminPasswordHash)
                    .roles("ADMIN")
                    .build();
        }

        User user = userRepository.findByEmailIgnoreCase(normalized)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with email: " + normalized));

        return org.springframework.security.core.userdetails.User.withUsername(user.getEmail())
                .password(user.getPassword())
                .roles("USER")
                .build();
    }

    private void validateAdminCredentials(Environment environment, PasswordEncoder passwordEncoder) {
        boolean prodActive = environment.acceptsProfiles(Profiles.of("prod"));
        if (prodActive && (adminUsername.isEmpty() || adminPasswordHash.isEmpty())) {
            throw new IllegalStateException(
                    "APP_ADMIN_USERNAME and APP_ADMIN_PASSWORD_HASH must be configured when prod profile is active");
        }
        if (adminUsername.isEmpty() != adminPasswordHash.isEmpty()) {
            throw new IllegalStateException(
                    "APP_ADMIN_USERNAME and APP_ADMIN_PASSWORD_HASH must both be configured together");
        }
        if (!adminUsername.isEmpty()) {
            if (INSECURE_ADMIN_USERNAMES.contains(adminUsername)) {
                throw new IllegalStateException("Insecure default APP_ADMIN_USERNAME is not allowed");
            }
            if (!BCRYPT_HASH_PATTERN.matcher(adminPasswordHash).matches()) {
                throw new IllegalStateException("APP_ADMIN_PASSWORD_HASH must be a valid BCrypt hash");
            }
            for (String weakPassword : INSECURE_DEFAULT_PASSWORDS) {
                if (passwordEncoder.matches(weakPassword, adminPasswordHash)) {
                    throw new IllegalStateException(
                            "Insecure default password is not allowed for APP_ADMIN_PASSWORD_HASH");
                }
            }
        }
    }

    private static String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
