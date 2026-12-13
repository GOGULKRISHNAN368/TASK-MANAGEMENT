package com.example.taskmanagement.task.dto.request;

import com.example.taskmanagement.task.enums.TaskStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateStatusRequest(@NotNull(message = "Status is required") TaskStatus status) {
}
