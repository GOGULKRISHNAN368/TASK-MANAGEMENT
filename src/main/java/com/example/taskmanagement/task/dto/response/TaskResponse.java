package com.example.taskmanagement.task.dto.response;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.example.taskmanagement.task.enums.TaskPriority;
import com.example.taskmanagement.task.enums.TaskStatus;

public record TaskResponse(Long id, String title, String description,
                           TaskStatus status, TaskPriority priority, LocalDate dueDate,
                           Long userId, String userName,
                           LocalDateTime createdAt, LocalDateTime updatedAt) {
}
