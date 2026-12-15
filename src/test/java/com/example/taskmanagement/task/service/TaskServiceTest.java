package com.example.taskmanagement.task.service;

// AssertJ methods for checking test results and exceptions
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Mockito methods for mocking and verifying method calls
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

// Enables Mockito support in JUnit 5
@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    // Creates a fake TaskRepository without database interaction
    @Mock
    private TaskRepository taskRepository;

    // Creates a fake UserRepository without database interaction
    @Mock
    private UserRepository userRepository;

    // Creates a fake mapper without actual DTO conversion
    @Mock
    private TaskMapper taskMapper;

    // Creates the real TaskService and injects the mocked dependencies
    @InjectMocks
    private TaskService service;

    // Declaring objects used as test data
    private User user;
    private Task task;
    private TaskResponse response;

    // Executes before every test method
    // Creates fresh test data for each test
    @BeforeEach
    void setUp() {

        // Creates a sample user
        user = new User(
                "Arun",
                "arun@example.com",
                "hash");

        // Creates a fixed due date: 20 December 2026
        LocalDate dueDate = LocalDate.of(2026, 12, 20);

        // Creates a sample task object
        task = new Task(
                "Test",
                "desc",
                TaskStatus.PENDING,
                TaskPriority.MEDIUM,
                dueDate,
                user);

        // Creates the expected response DTO
        response = new TaskResponse(
                1L,
                "Test",
                "desc",
                TaskStatus.PENDING,
                TaskPriority.MEDIUM,
                dueDate,
                1L,
                "Arun",
                null,
                null);
    }

    // =========================================================
    // TEST 1: CREATE TASK FOR AN EXISTING USER
    // =========================================================

    // Checks whether the service creates a task
    // when the assigned user exists
    @Test
    void createsTaskForExistingUser() {

        // Creates the input request for task creation
        CreateTaskRequest request = new CreateTaskRequest(
                " Test ",
                " desc ",
                TaskStatus.PENDING,
                TaskPriority.MEDIUM,
                response.dueDate(),
                1L);

        // Simulates that user ID 1 exists
        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        // Returns the predefined task instead of
        // performing actual DTO-to-entity conversion
        when(taskMapper.toEntity(request, user))
                .thenReturn(task);

        // Simulates saving the task without using a database
        when(taskRepository.save(task))
                .thenReturn(task);

        // Returns the predefined response instead of
        // performing actual entity-to-DTO conversion
        when(taskMapper.toResponse(task))
                .thenReturn(response);

        // Executes the real create() service method
        // Checks whether the actual response matches
        // the expected response
        assertThat(service.create(request))
                .isEqualTo(response);

        // Verifies that save(task) was called exactly once
        verify(taskRepository).save(task);
    }

    // =========================================================
    // TEST 2: REJECT TASK CREATION FOR A MISSING USER
    // =========================================================

    // Checks whether task creation is rejected
    // when the assigned user does not exist
    @Test
    void rejectsTaskForMissingUser() {

        // Simulates that user ID 1 does not exist
        when(userRepository.findById(1L))
                .thenReturn(Optional.empty());

        // Executes the real create() method
        // Captures the exception thrown by the service
        // Checks whether it is ResourceNotFoundException
        assertThatThrownBy(() -> service.create(
                new CreateTaskRequest(
                        "Test",
                        null,
                        TaskStatus.PENDING,
                        TaskPriority.LOW,
                        null,
                        1L)))
                .isInstanceOf(ResourceNotFoundException.class);

        // Verifies that the save method was never called
        // any() represents any task argument
        verify(taskRepository, never()).save(any());
    }

    // =========================================================
    // TEST 3: RETRIEVE TASKS WITH DIFFERENT FILTER INPUTS
    // =========================================================

    // Checks how the service handles absent filters
    // and individual filter parameters
    @Test
    void findsAllWithEveryFilterCombination() {

        // Returns a list containing one dummy task
        // whenever the repository findAll() method is called
        when(taskRepository.findAll())
                .thenReturn(List.of(task));

        // Returns the predefined response for the task
        when(taskMapper.toResponse(task))
                .thenReturn(response);

        // Tests retrieving tasks without any filters
        // All null means no filtering is requested
        assertThat(service.findAll(
                null,
                null,
                null,
                null,
                null)).containsExactly(response);

        // Tests retrieving tasks with a blank search value
        // A blank search should be treated as no search filter
        assertThat(service.findAll(
                null,
                null,
                null,
                null,
                " ")).containsExactly(response);

        // Returns the dummy task for any filter arguments
        // No actual database filtering happens
        when(taskRepository.findWithFilters(
                any(),
                any(),
                any(),
                any(),
                any())).thenReturn(List.of(task));

        // Tests the status filter
        assertThat(service.findAll(
                TaskStatus.PENDING,
                null,
                null,
                null,
                null)).containsExactly(response);

        // Tests the user ID filter
        assertThat(service.findAll(
                null,
                1L,
                null,
                null,
                null)).containsExactly(response);

        // Tests the priority filter
        assertThat(service.findAll(
                null,
                null,
                TaskPriority.HIGH,
                null,
                null)).containsExactly(response);

        // Tests the due date filter
        assertThat(service.findAll(
                null,
                null,
                null,
                response.dueDate(),
                null)).containsExactly(response);

        // Tests the search keyword filter
        // The search input contains leading and trailing spaces
        assertThat(service.findAll(
                null,
                null,
                null,
                null,
                " test ")).containsExactly(response);
    }

    // =========================================================
    // TEST 4: FIND EXISTING AND MISSING TASKS
    // =========================================================

    // Checks whether the service returns an existing task
    // and throws an exception for a missing task
    @Test
    void findsAndRejectsMissingTask() {

        // Simulates that task ID 1 exists
        when(taskRepository.findById(1L))
                .thenReturn(Optional.of(task));

        // Returns the expected response DTO
        when(taskMapper.toResponse(task))
                .thenReturn(response);

        // Executes the real findById() service method
        // Checks whether it returns the expected response
        assertThat(service.findById(1L))
                .isEqualTo(response);

        // Simulates that task ID 9 does not exist
        when(taskRepository.findById(9L))
                .thenReturn(Optional.empty());

        // Checks whether searching for missing task ID 9
        // throws ResourceNotFoundException
        assertThatThrownBy(() -> service.findById(9L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // =========================================================
    // TEST 5: UPDATE TASK WITH DIFFERENT DESCRIPTIONS
    // =========================================================

    // Checks whether the service correctly updates task fields
    // and handles blank, null and non-blank descriptions
    @Test
    void updatesTaskWithNullBlankAndPresentDescription() {

        // Creates another user for task reassignment
        User other = new User(
                "Maya",
                "maya@example.com",
                "hash");

        // Simulates that task ID 1 exists
        when(taskRepository.findById(1L))
                .thenReturn(Optional.of(task));

        // Simulates that user ID 2 exists
        when(userRepository.findById(2L))
                .thenReturn(Optional.of(other));

        // Simulates saving the updated task
        when(taskRepository.save(task))
                .thenReturn(task);

        // Returns the predefined response DTO
        when(taskMapper.toResponse(task))
                .thenReturn(response);

        // SCENARIO 1: Update with an empty description

        // Executes the real update method
        // Updates title, description, status, priority and user
        service.update(
                1L,
                new UpdateTaskRequest(
                        " Updated ",
                        "",
                        TaskStatus.IN_PROGRESS,
                        TaskPriority.HIGH,
                        null,
                        2L));

        // Checks whether extra spaces in the title are removed
        assertThat(task.getTitle())
                .isEqualTo("Updated");

        // Checks whether an empty description becomes null
        assertThat(task.getDescription())
                .isNull();

        // Checks whether the task status was updated
        assertThat(task.getStatus())
                .isEqualTo(TaskStatus.IN_PROGRESS);

        // Checks whether the task priority was updated
        assertThat(task.getPriority())
                .isEqualTo(TaskPriority.HIGH);

        // Checks whether the task was assigned to Maya
        assertThat(task.getUser())
                .isEqualTo(other);

        // SCENARIO 2: Update with a null description

        service.update(
                1L,
                new UpdateTaskRequest(
                        "Updated 2",
                        null,
                        TaskStatus.PENDING,
                        TaskPriority.LOW,
                        null,
                        2L));

        // Checks whether the description remains null
        assertThat(task.getDescription())
                .isNull();

        // SCENARIO 3: Update with a valid description

        service.update(
                1L,
                new UpdateTaskRequest(
                        "Updated 3",
                        " details ",
                        TaskStatus.COMPLETED,
                        TaskPriority.MEDIUM,
                        null,
                        2L));

        // Checks whether unnecessary spaces are removed
        // from the description
        assertThat(task.getDescription())
                .isEqualTo("details");
    }

    // =========================================================
    // TEST 6: REJECT UPDATE FOR MISSING TASK OR USER
    // =========================================================

    // Checks whether the service rejects an update
    // when the task or newly assigned user does not exist
    @Test
    void rejectsUpdateWhenTaskOrNewUserIsMissing() {

        // SCENARIO 1: Task does not exist

        // Simulates that task ID 1 does not exist
        when(taskRepository.findById(1L))
                .thenReturn(Optional.empty());

        // Executes the update method
        // Checks whether the expected exception is thrown
        assertThatThrownBy(() -> service.update(
                1L,
                new UpdateTaskRequest(
                        "x",
                        null,
                        TaskStatus.PENDING,
                        TaskPriority.LOW,
                        null,
                        2L)))
                .isInstanceOf(ResourceNotFoundException.class);

        // SCENARIO 2: Task exists but the new user does not exist

        // Simulates that task ID 1 now exists
        when(taskRepository.findById(1L))
                .thenReturn(Optional.of(task));

        // Simulates that user ID 2 does not exist
        when(userRepository.findById(2L))
                .thenReturn(Optional.empty());

        // Checks whether assigning the task to a missing user
        // throws ResourceNotFoundException
        assertThatThrownBy(() -> service.update(
                1L,
                new UpdateTaskRequest(
                        "x",
                        null,
                        TaskStatus.PENDING,
                        TaskPriority.LOW,
                        null,
                        2L)))
                .isInstanceOf(ResourceNotFoundException.class);

        // Verifies that neither invalid update attempted
        // to save a task
        verify(taskRepository, never()).save(any());
    }

    // =========================================================
    // TEST 7: UPDATE TASK STATUS AND PRIORITY
    // =========================================================

    // Checks whether the service correctly modifies
    // the status and priority of an existing task
    @Test
    void changesStatusAndPriority() {

        // Simulates that task ID 1 exists
        when(taskRepository.findById(1L))
                .thenReturn(Optional.of(task));

        // Simulates saving the updated task
        when(taskRepository.save(task))
                .thenReturn(task);

        // Returns the predefined response DTO
        when(taskMapper.toResponse(task))
                .thenReturn(response);

        // Executes the real updateStatus() service method
        // Changes status from PENDING to COMPLETED
        service.updateStatus(
                1L,
                new UpdateStatusRequest(TaskStatus.COMPLETED));

        // Executes the real updatePriority() service method
        // Changes priority from MEDIUM to HIGH
        service.updatePriority(
                1L,
                new UpdatePriorityRequest(TaskPriority.HIGH));

        // Checks whether the actual task status was changed
        assertThat(task.getStatus())
                .isEqualTo(TaskStatus.COMPLETED);

        // Checks whether the actual task priority was changed
        assertThat(task.getPriority())
                .isEqualTo(TaskPriority.HIGH);
    }

    // =========================================================
    // TEST 8: DELETE EXISTING AND MISSING TASKS
    // =========================================================

    // Checks whether the service deletes an existing task
    // and rejects deletion of a missing task
    @Test
    void deletesTaskAndRejectsMissingTask() {

        // SCENARIO 1: Delete an existing task

        // Simulates that task ID 1 exists
        when(taskRepository.findById(1L))
                .thenReturn(Optional.of(task));

        // Executes the real delete() service method
        service.delete(1L);

        // Verifies that the repository deleteById() method
        // was called exactly once with task ID 1
        // No actual database deletion happens
        verify(taskRepository).deleteById(1L);

        // SCENARIO 2: Attempt to delete a missing task

        // Simulates that task ID 9 does not exist
        when(taskRepository.findById(9L))
                .thenReturn(Optional.empty());

        // Executes the real delete() service method
        // Checks whether deleting a missing task
        // throws ResourceNotFoundException
        assertThatThrownBy(() -> service.delete(9L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}