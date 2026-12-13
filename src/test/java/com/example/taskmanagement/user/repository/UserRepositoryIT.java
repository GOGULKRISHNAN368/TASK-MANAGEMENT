package com.example.taskmanagement.user.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.taskmanagement.integration.AbstractMySqlIntegrationTest;
import com.example.taskmanagement.user.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class UserRepositoryIT extends AbstractMySqlIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    void persistsQueriesAndEnforcesUniqueEmailInMysql() {
        User saved = userRepository.saveAndFlush(new User("Arun", "repo-arun@example.com", "bcrypt-hash"));
        User other = userRepository.saveAndFlush(new User("Maya", "repo-maya@example.com", "bcrypt-hash"));

        assertThat(saved.getId()).isPositive();
        assertThat(userRepository.findByEmailIgnoreCase("REPO-ARUN@EXAMPLE.COM")).contains(saved);
        assertThat(userRepository.existsByEmailIgnoreCase("repo-arun@example.com")).isTrue();
        assertThat(userRepository.existsByEmailIgnoreCaseAndIdNot("repo-maya@example.com", saved.getId())).isTrue();
        assertThat(userRepository.existsByEmailIgnoreCaseAndIdNot("repo-arun@example.com", saved.getId())).isFalse();
        assertThat(other.getCreatedAt()).isNotNull();

        assertThatThrownBy(() -> userRepository.saveAndFlush(
                new User("Dup", "repo-arun@example.com", "bcrypt-hash")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
