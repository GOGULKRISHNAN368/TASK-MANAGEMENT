package com.example.taskmanagement.validation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import com.example.taskmanagement.task.dto.request.CreateTaskRequest;
import com.example.taskmanagement.task.dto.request.UpdatePriorityRequest;
import com.example.taskmanagement.task.dto.request.UpdateStatusRequest;
import com.example.taskmanagement.task.dto.request.UpdateTaskRequest;
import com.example.taskmanagement.task.enums.TaskPriority;
import com.example.taskmanagement.task.enums.TaskStatus;
import com.example.taskmanagement.user.dto.request.CreateUserRequest;
import com.example.taskmanagement.user.dto.request.LoginRequest;
import com.example.taskmanagement.user.dto.request.UpdateUserRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class DtoValidationTest {

    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    void validatesUserDtos() {
        assertThat(validator.validate(new CreateUserRequest("Arun", "arun@example.com", "password1"))).isEmpty();
        assertThat(validator.validate(new CreateUserRequest("", "bad", "short"))).hasSize(3);

        assertThat(validator.validate(new UpdateUserRequest("Arun", "arun@example.com", null))).isEmpty();
        assertThat(validator.validate(new UpdateUserRequest("", "bad", "short"))).hasSize(3);

        assertThat(validator.validate(new LoginRequest("arun@example.com", "password1"))).isEmpty();
        assertThat(validator.validate(new LoginRequest("bad", ""))).hasSize(2);
    }

    @Test
    void validatesTaskDtos() {
        LocalDate due = LocalDate.of(2026, 12, 31);
        assertThat(validator.validate(new CreateTaskRequest("Title", "Desc", TaskStatus.PENDING, TaskPriority.HIGH, due, 1L))).isEmpty();
        assertThat(validator.validate(new CreateTaskRequest("", null, null, null, null, 0L))).hasSize(4);

        assertThat(validator.validate(new UpdateTaskRequest("Title", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.LOW, due, 1L))).isEmpty();
        assertThat(validator.validate(new UpdateTaskRequest("", null, null, null, null, -1L))).hasSize(4);

        assertThat(validator.validate(new UpdateStatusRequest(TaskStatus.COMPLETED))).isEmpty();
        assertThat(validator.validate(new UpdateStatusRequest(null))).hasSize(1);

        assertThat(validator.validate(new UpdatePriorityRequest(TaskPriority.MEDIUM))).isEmpty();
        assertThat(validator.validate(new UpdatePriorityRequest(null))).hasSize(1);
    }
}
