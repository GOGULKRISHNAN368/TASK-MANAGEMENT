package com.example.taskmanagement.task.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock
    private TaskRepository taskRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private TaskMapper taskMapper;
    @InjectMocks
    private TaskService service;

    private User user;
    private Task task;
    private TaskResponse response;

    @BeforeEach
    void setUp() {
        user = new User("Arun", "arun@example.com", "hash");
        LocalDate dueDate = LocalDate.of(2026, 12, 20);
        task = new Task("Test", "desc", TaskStatus.PENDING, TaskPriority.MEDIUM, dueDate, user);
        response = new TaskResponse(1L, "Test", "desc", TaskStatus.PENDING, TaskPriority.MEDIUM, dueDate, 1L, "Arun", null, null);
    }

    @Test
    void createsTaskForExistingUser() {
        CreateTaskRequest request = new CreateTaskRequest(" Test ", " desc ", TaskStatus.PENDING, TaskPriority.MEDIUM, response.dueDate(), 1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(taskMapper.toEntity(request, user)).thenReturn(task);
        when(taskRepository.save(task)).thenReturn(task);
        when(taskMapper.toResponse(task)).thenReturn(response);

        assertThat(service.create(request)).isEqualTo(response);
        verify(taskRepository).save(task);
    }

    @Test
    void rejectsTaskForMissingUser() {
        when(userRepository.findById(1L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.create(new CreateTaskRequest("Test", null, TaskStatus.PENDING, TaskPriority.LOW, null, 1L)))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(taskRepository, never()).save(any());
    }

    @Test
    void findsAllWithEveryFilterCombination() {
        when(taskRepository.findAll()).thenReturn(List.of(task));
        when(taskMapper.toResponse(task)).thenReturn(response);

        assertThat(service.findAll(null, null, null, null, null)).containsExactly(response);
        assertThat(service.findAll(null, null, null, null, " ")).containsExactly(response);

        when(taskRepository.findWithFilters(any(), any(), any(), any(), any())).thenReturn(List.of(task));
        assertThat(service.findAll(TaskStatus.PENDING, null, null, null, null)).containsExactly(response);
        assertThat(service.findAll(null, 1L, null, null, null)).containsExactly(response);
        assertThat(service.findAll(null, null, TaskPriority.HIGH, null, null)).containsExactly(response);
        assertThat(service.findAll(null, null, null, response.dueDate(), null)).containsExactly(response);
        assertThat(service.findAll(null, null, null, null, " test ")).containsExactly(response);
    }

    @Test
    void findsAndRejectsMissingTask() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task));
        when(taskMapper.toResponse(task)).thenReturn(response);
        assertThat(service.findById(1L)).isEqualTo(response);

        when(taskRepository.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.findById(9L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updatesTaskWithNullBlankAndPresentDescription() {
        User other = new User("Maya", "maya@example.com", "hash");
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task));
        when(userRepository.findById(2L)).thenReturn(Optional.of(other));
        when(taskRepository.save(task)).thenReturn(task);
        when(taskMapper.toResponse(task)).thenReturn(response);

        service.update(1L, new UpdateTaskRequest(" Updated ", "", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, null, 2L));
        assertThat(task.getTitle()).isEqualTo("Updated");
        assertThat(task.getDescription()).isNull();
        assertThat(task.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
        assertThat(task.getPriority()).isEqualTo(TaskPriority.HIGH);
        assertThat(task.getUser()).isEqualTo(other);

        service.update(1L, new UpdateTaskRequest("Updated 2", null, TaskStatus.PENDING, TaskPriority.LOW, null, 2L));
        assertThat(task.getDescription()).isNull();

        service.update(1L, new UpdateTaskRequest("Updated 3", " details ", TaskStatus.COMPLETED, TaskPriority.MEDIUM, null, 2L));
        assertThat(task.getDescription()).isEqualTo("details");
    }

    @Test
    void rejectsUpdateWhenTaskOrNewUserIsMissing() {
        when(taskRepository.findById(1L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.update(1L, new UpdateTaskRequest("x", null, TaskStatus.PENDING, TaskPriority.LOW, null, 2L)))
                .isInstanceOf(ResourceNotFoundException.class);

        when(taskRepository.findById(1L)).thenReturn(Optional.of(task));
        when(userRepository.findById(2L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.update(1L, new UpdateTaskRequest("x", null, TaskStatus.PENDING, TaskPriority.LOW, null, 2L)))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(taskRepository, never()).save(any());
    }

    @Test
    void changesStatusAndPriority() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task));
        when(taskRepository.save(task)).thenReturn(task);
        when(taskMapper.toResponse(task)).thenReturn(response);

        service.updateStatus(1L, new UpdateStatusRequest(TaskStatus.COMPLETED));
        service.updatePriority(1L, new UpdatePriorityRequest(TaskPriority.HIGH));
        assertThat(task.getStatus()).isEqualTo(TaskStatus.COMPLETED);
        assertThat(task.getPriority()).isEqualTo(TaskPriority.HIGH);
    }

    @Test
    void deletesTaskAndRejectsMissingTask() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task));
        service.delete(1L);
        verify(taskRepository).deleteById(1L);

        when(taskRepository.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.delete(9L)).isInstanceOf(ResourceNotFoundException.class);
    }
}
