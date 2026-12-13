package com.example.taskmanagement.task.mapper;

import com.example.taskmanagement.task.dto.request.CreateTaskRequest;
import com.example.taskmanagement.task.dto.response.TaskResponse;
import com.example.taskmanagement.task.entity.Task;
import com.example.taskmanagement.user.entity.User;
import org.springframework.stereotype.Component;

@Component
public class TaskMapper {

    public Task toEntity(CreateTaskRequest request, User user) {
        return new Task(request.title().trim(), normalizeDescription(request.description()),
                request.status(), request.priority(), request.dueDate(), user);
    }

    public TaskResponse toResponse(Task task) {
        User user = task.getUser();
        return new TaskResponse(task.getId(), task.getTitle(), task.getDescription(), task.getStatus(),
                task.getPriority(), task.getDueDate(), user.getId(), user.getName(),
                task.getCreatedAt(), task.getUpdatedAt());
    }

    private String normalizeDescription(String description) {
        return description == null || description.isBlank() ? null : description.trim();
    }
}
