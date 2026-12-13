package com.example.taskmanagement.task.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import com.example.taskmanagement.integration.AbstractMySqlIntegrationTest;
import com.example.taskmanagement.task.entity.Task;
import com.example.taskmanagement.task.enums.TaskPriority;
import com.example.taskmanagement.task.enums.TaskStatus;
import com.example.taskmanagement.user.entity.User;
import com.example.taskmanagement.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class TaskRepositoryIT extends AbstractMySqlIntegrationTest {

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void persistsAndFiltersTasksAgainstMysql() {
        User user = userRepository.saveAndFlush(new User("Task Owner", "task-owner@example.com", "bcrypt-hash"));
        LocalDate dueDate = LocalDate.of(2026, 12, 25);
        Task task = taskRepository.saveAndFlush(
                new Task("Deploy API", "Run Flyway migrations", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, dueDate, user));

        assertThat(taskRepository.existsByUserId(user.getId())).isTrue();
        assertThat(taskRepository.findByUserId(user.getId())).containsExactly(task);
        assertThat(taskRepository.findByStatus(TaskStatus.IN_PROGRESS)).contains(task);
        assertThat(taskRepository.findByPriority(TaskPriority.HIGH)).contains(task);
        assertThat(taskRepository.findByDueDate(dueDate)).contains(task);
        assertThat(taskRepository.findByTitleContainingIgnoreCase("deploy")).contains(task);
        assertThat(taskRepository.findWithFilters(
                TaskStatus.IN_PROGRESS, user.getId(), TaskPriority.HIGH, dueDate, "flyway"))
                .containsExactly(task);
    }
}
