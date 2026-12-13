package com.example.taskmanagement.task.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import com.example.taskmanagement.task.enums.TaskPriority;
import com.example.taskmanagement.task.enums.TaskStatus;
import com.example.taskmanagement.user.entity.User;
import org.junit.jupiter.api.Test;

class TaskEntityTest {

    @Test
    void setsAuditTimestampsOnLifecycleCallbacks() {
        User user = new User("Arun", "arun@example.com", "hash");
        Task task = new Task("Title", "Desc", TaskStatus.PENDING, TaskPriority.MEDIUM, LocalDate.now(), user);
        task.onCreate();
        assertThat(task.getCreatedAt()).isNotNull();
        assertThat(task.getUpdatedAt()).isNotNull();

        task.onUpdate();
        assertThat(task.getUpdatedAt()).isAfterOrEqualTo(task.getCreatedAt());
    }
}
