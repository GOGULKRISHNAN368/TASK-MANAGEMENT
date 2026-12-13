package com.example.taskmanagement.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import com.example.taskmanagement.exception.DuplicateEmailException;
import com.example.taskmanagement.exception.ResourceConflictException;
import com.example.taskmanagement.exception.ResourceNotFoundException;
import com.example.taskmanagement.task.repository.TaskRepository;
import com.example.taskmanagement.user.dto.request.CreateUserRequest;
import com.example.taskmanagement.user.dto.request.UpdateUserRequest;
import com.example.taskmanagement.user.dto.response.UserResponse;
import com.example.taskmanagement.user.entity.User;
import com.example.taskmanagement.user.mapper.UserMapper;
import com.example.taskmanagement.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private TaskRepository taskRepository;
    @Mock
    private UserMapper userMapper;
    @Mock
    private PasswordEncoder passwordEncoder;
    @InjectMocks
    private UserService service;

    private User user;
    private UserResponse response;

    @BeforeEach
    void setUp() {
        user = new User("Arun", "arun@example.com", "hash");
        response = new UserResponse(1L, "Arun", "arun@example.com", null, null);
    }

    @Test
    void createsUserWithNormalizedEmailAndEncodedPassword() {
        CreateUserRequest request = new CreateUserRequest("Arun", " ARUN@EXAMPLE.COM ", "password1");
        User mappedUser = new User("Arun", "arun@example.com", "bcrypt-hash");
        when(userRepository.existsByEmailIgnoreCase("arun@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password1")).thenReturn("bcrypt-hash");
        when(userMapper.toEntity(request, "bcrypt-hash")).thenReturn(mappedUser);
        when(userRepository.save(mappedUser)).thenReturn(mappedUser);
        when(userMapper.toResponse(mappedUser)).thenReturn(response);

        assertThat(service.create(request)).isEqualTo(response);
        assertThat(mappedUser.getEmail()).isEqualTo("arun@example.com");
        assertThat(mappedUser.getPassword()).isEqualTo("bcrypt-hash");
        verify(passwordEncoder).encode("password1");
        verify(userRepository).save(mappedUser);
    }

    @Test
    void rejectsDuplicateEmailWithoutSaving() {
        CreateUserRequest request = new CreateUserRequest("Arun", "ARUN@example.com", "password1");
        when(userRepository.existsByEmailIgnoreCase("arun@example.com")).thenReturn(true);
        assertThatThrownBy(() -> service.create(request)).isInstanceOf(DuplicateEmailException.class);
        verify(userRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void findsAllAndFindsByIdAndEmail() {
        when(userRepository.findAll()).thenReturn(List.of(user));
        when(userMapper.toResponse(user)).thenReturn(response);
        assertThat(service.findAll()).containsExactly(response);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        assertThat(service.findById(1L)).isEqualTo(response);

        when(userRepository.findByEmailIgnoreCase("arun@example.com")).thenReturn(Optional.of(user));
        assertThat(service.findByEmail(" ARUN@example.com ")).isEqualTo(response);
    }

    @Test
    void rejectsMissingUserLookupByIdAndEmail() {
        when(userRepository.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.findById(9L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("9");

        when(userRepository.findByEmailIgnoreCase("missing@example.com")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.findByEmail("missing@example.com"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updatesUserAndRetainsPasswordWhenPasswordIsBlankOrNull() {
        UpdateUserRequest blankPassword = new UpdateUserRequest("New Name", "ARUN@example.com", " ");
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);
        when(userMapper.toResponse(user)).thenReturn(response);

        assertThat(service.update(1L, blankPassword)).isEqualTo(response);
        assertThat(user.getName()).isEqualTo("New Name");
        assertThat(user.getPassword()).isEqualTo("hash");

        UpdateUserRequest nullPassword = new UpdateUserRequest("Another Name", "arun@example.com", null);
        service.update(1L, nullPassword);
        assertThat(user.getName()).isEqualTo("Another Name");
        verify(userRepository, never()).existsByEmailIgnoreCaseAndIdNot(any(), any());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void updatesEmailAndPasswordWhenChanged() {
        UpdateUserRequest request = new UpdateUserRequest("New Name", "new@example.com", "newpass1");
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.existsByEmailIgnoreCaseAndIdNot("new@example.com", 1L)).thenReturn(false);
        when(passwordEncoder.encode("newpass1")).thenReturn("new-hash");
        when(userRepository.save(user)).thenReturn(user);
        when(userMapper.toResponse(user)).thenReturn(response);

        service.update(1L, request);
        assertThat(user.getEmail()).isEqualTo("new@example.com");
        assertThat(user.getPassword()).isEqualTo("new-hash");
    }

    @Test
    void rejectsEmailOwnedByAnotherUser() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.existsByEmailIgnoreCaseAndIdNot(eq("other@example.com"), eq(1L))).thenReturn(true);
        assertThatThrownBy(() -> service.update(1L, new UpdateUserRequest("Arun", "other@example.com", null)))
                .isInstanceOf(DuplicateEmailException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void rejectsUpdateOfMissingUser() {
        when(userRepository.findById(1L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.update(1L, new UpdateUserRequest("Arun", "a@example.com", null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deletesUserWithoutTasks() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(taskRepository.existsByUserId(1L)).thenReturn(false);
        service.delete(1L);
        verify(userRepository).deleteById(1L);
    }

    @Test
    void rejectsDeleteWhenTasksExist() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(taskRepository.existsByUserId(1L)).thenReturn(true);
        assertThatThrownBy(() -> service.delete(1L)).isInstanceOf(ResourceConflictException.class);
        verify(userRepository, never()).deleteById(any());
    }

    @Test
    void rejectsDeleteOfMissingUser() {
        when(userRepository.findById(1L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.delete(1L)).isInstanceOf(ResourceNotFoundException.class);
    }
}
