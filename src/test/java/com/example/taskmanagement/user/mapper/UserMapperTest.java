package com.example.taskmanagement.user.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.taskmanagement.user.dto.request.CreateUserRequest;
import com.example.taskmanagement.user.entity.User;
import org.junit.jupiter.api.Test;

class UserMapperTest {

    private final UserMapper mapper = new UserMapper();

    @Test
    void mapsUserRequestsAndExcludesPassword() {
        User user = mapper.toEntity(new CreateUserRequest(" Arun ", " ARUN@example.com ", "secret123"), "hash");
        assertThat(user.getName()).isEqualTo("Arun");
        assertThat(user.getEmail()).isEqualTo("arun@example.com");
        assertThat(user.getPassword()).isEqualTo("hash");
        assertThat(user.getTasks()).isEmpty();
        assertThat(mapper.toResponse(user)).extracting("name", "email").containsExactly("Arun", "arun@example.com");
    }

    @Test
    void supportsEntityLifecycleAndAccessors() {
        class TestUser extends User {
            TestUser() {
                super();
            }
        }
        TestUser empty = new TestUser();
        assertThat(empty.getId()).isNull();
        empty.setName("Maya");
        empty.setEmail("maya@example.com");
        empty.setPassword("pw");
        assertThat(empty.getName()).isEqualTo("Maya");
        assertThat(empty.getUpdatedAt()).isNull();
    }
}
