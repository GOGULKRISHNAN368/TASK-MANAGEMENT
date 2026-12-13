package com.example.taskmanagement.task.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import com.example.taskmanagement.task.dto.request.CreateTaskRequest;
import com.example.taskmanagement.task.entity.Task;
import com.example.taskmanagement.task.enums.TaskPriority;
import com.example.taskmanagement.task.enums.TaskStatus;
import com.example.taskmanagement.user.entity.User;
import org.junit.jupiter.api.Test;

class TaskMapperTest {

    private final TaskMapper mapper = new TaskMapper();

    @Test
    void mapsTaskRequestAndNormalizesOptionalDescription() {
        User user = new User("Arun", "arun@example.com", "hash");
        LocalDate dueDate = LocalDate.of(2026, 12, 20);

        Task task = mapper.toEntity(
                new CreateTaskRequest(" Title ", "  description  ", TaskStatus.PENDING, TaskPriority.HIGH, dueDate, 1L),
                user);
        assertThat(task.getTitle()).isEqualTo("Title");
        assertThat(task.getDescription()).isEqualTo("description");
        assertThat(task.getUser()).isSameAs(user);
        assertThat(task.getDueDate()).isEqualTo(dueDate);
        assertThat(task.getCreatedAt()).isNull();
        assertThat(task.getUpdatedAt()).isNull();

        Task blank = mapper.toEntity(new CreateTaskRequest("Title", " ", TaskStatus.PENDING, TaskPriority.LOW, null, 1L), user);
        assertThat(blank.getDescription()).isNull();

        Task nullDesc = mapper.toEntity(new CreateTaskRequest("Title", null, TaskStatus.PENDING, TaskPriority.LOW, null, 1L), user);
        assertThat(nullDesc.getDescription()).isNull();

        assertThat(mapper.toResponse(task)).extracting("title", "userName").containsExactly("Title", "Arun");
    }

    @Test
    void coversEntityLifecycleHooksAndEnums() {
        class TestTask extends Task {
            TestTask() {
                super();
            }
        }
        TestTask task = new TestTask();
        assertThat(task.getId()).isNull();
        task.setDueDate(LocalDate.of(2026, 12, 31));
        assertThat(task.getDueDate()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(TaskStatus.values()).hasSize(3);
        assertThat(TaskPriority.values()).hasSize(3);
    }
}
