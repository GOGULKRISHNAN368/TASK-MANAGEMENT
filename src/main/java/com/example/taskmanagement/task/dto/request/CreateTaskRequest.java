package com.example.taskmanagement.task.dto.request;

import java.time.LocalDate;

import com.example.taskmanagement.task.enums.TaskPriority;
import com.example.taskmanagement.task.enums.TaskStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateTaskRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 150, message = "Title must be at most 150 characters")
        String title,
        @Size(max = 5000, message = "Description must be at most 5000 characters")
        String description,
        @NotNull(message = "Status is required")
        TaskStatus status,
        @NotNull(message = "Priority is required")
        TaskPriority priority,
        LocalDate dueDate,
        @NotNull(message = "Assigned user is required")
        @Positive(message = "Assigned user must be positive")
        Long userId) {
}
