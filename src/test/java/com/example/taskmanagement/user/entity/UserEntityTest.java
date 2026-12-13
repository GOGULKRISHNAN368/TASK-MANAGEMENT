package com.example.taskmanagement.user.entity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class UserEntityTest {

    @Test
    void setsAuditTimestampsOnLifecycleCallbacks() {
        User user = new User("Arun", "arun@example.com", "hash");
        user.onCreate();
        assertThat(user.getCreatedAt()).isNotNull();
        assertThat(user.getUpdatedAt()).isNotNull();

        user.onUpdate();
        assertThat(user.getUpdatedAt()).isAfterOrEqualTo(user.getCreatedAt());
    }
}
