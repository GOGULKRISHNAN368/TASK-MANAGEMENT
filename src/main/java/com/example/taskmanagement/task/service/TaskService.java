package com.example.taskmanagement.task.service;

import java.time.LocalDate;
import java.util.List;

import com.example.taskmanagement.exception.ResourceNotFoundException;
import com.example.taskmanagement.task.dto.request.CreateTaskRequest;
import com.example.taskmanagement.task.dto.request.UpdatePriorityRequest;
import com.example.taskmanagement.task.dto.request.UpdateStatusRequest;
import com.example.taskmanagement.task.dto.request.UpdateTaskRequest;
import com.example.taskmanagement.task.dto.response.TaskResponse;
import com.example.taskmanagement.task.entity.Task;
import com.example.taskmanagement.task.enums.TaskPriority;
import com.example.taskmanagement.task.enums.TaskStatus;
import com.example.taskmanagement.task.mapper.TaskMapper;
import com.example.taskmanagement.task.repository.TaskRepository;
import com.example.taskmanagement.user.entity.User;
import com.example.taskmanagement.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TaskService {

    private static final Logger LOGGER = LoggerFactory.getLogger(TaskService.class);

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final TaskMapper taskMapper;

    public TaskService(TaskRepository taskRepository, UserRepository userRepository, TaskMapper taskMapper) {
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.taskMapper = taskMapper;
    }

    public TaskResponse create(CreateTaskRequest request) {
        User user = getUser(request.userId());
        TaskResponse created = taskMapper.toResponse(taskRepository.save(taskMapper.toEntity(request, user)));
        LOGGER.info("Created task id={} for userId={}", created.id(), request.userId());
        return created;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> findAll(TaskStatus status, Long userId, TaskPriority priority,
                                      LocalDate dueDate, String search) {
        String normalizedSearch = search == null || search.isBlank() ? null : search.trim();
        List<Task> tasks = status == null && userId == null && priority == null
                && dueDate == null && normalizedSearch == null
                ? taskRepository.findAll()
                : taskRepository.findWithFilters(status, userId, priority, dueDate, normalizedSearch);
        return tasks.stream().map(taskMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public TaskResponse findById(Long id) {
        return taskMapper.toResponse(getTask(id));
    }

    public TaskResponse update(Long id, UpdateTaskRequest request) {
        Task task = getTask(id);
        task.setTitle(request.title().trim());
        task.setDescription(normalizeDescription(request.description()));
        task.setStatus(request.status());
        task.setPriority(request.priority());
        task.setDueDate(request.dueDate());
        task.setUser(getUser(request.userId()));
        TaskResponse updated = taskMapper.toResponse(taskRepository.save(task));
        LOGGER.info("Updated task id={}", updated.id());
        return updated;
    }

    public TaskResponse updateStatus(Long id, UpdateStatusRequest request) {
        Task task = getTask(id);
        task.setStatus(request.status());
        TaskResponse updated = taskMapper.toResponse(taskRepository.save(task));
        LOGGER.info("Updated task id={} status={}", updated.id(), request.status());
        return updated;
    }

    public TaskResponse updatePriority(Long id, UpdatePriorityRequest request) {
        Task task = getTask(id);
        task.setPriority(request.priority());
        TaskResponse updated = taskMapper.toResponse(taskRepository.save(task));
        LOGGER.info("Updated task id={} priority={}", updated.id(), request.priority());
        return updated;
    }

    public void delete(Long id) {
        getTask(id);
        taskRepository.deleteById(id);
        LOGGER.info("Deleted task id={}", id);
    }

    private Task getTask(Long id) {
        return taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with ID: " + id));
    }

    private User getUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + id));
    }

    private String normalizeDescription(String description) {
        return description == null || description.isBlank() ? null : description.trim();
    }
}
