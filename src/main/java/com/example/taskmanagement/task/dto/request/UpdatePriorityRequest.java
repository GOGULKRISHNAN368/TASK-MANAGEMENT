package com.example.taskmanagement.task.dto.request;

import com.example.taskmanagement.task.enums.TaskPriority;
import jakarta.validation.constraints.NotNull;

public record UpdatePriorityRequest(@NotNull(message = "Priority is required") TaskPriority priority) {
}
