package com.example.taskmanagement.user.service;

import java.util.List;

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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class UserService {

    private static final Logger LOGGER = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, TaskRepository taskRepository,
                       UserMapper userMapper, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.taskRepository = taskRepository;
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
    }

    public UserResponse create(CreateUserRequest request) {
        String email = normalizeEmail(request.email());
        ensureEmailAvailable(email);
        User user = userMapper.toEntity(request, passwordEncoder.encode(request.password()));
        user.setEmail(email);
        UserResponse saved = userMapper.toResponse(userRepository.save(user));
        LOGGER.info("Created user id={}", saved.id());
        return saved;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {
        return userRepository.findAll().stream().map(userMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse findById(Long id) {
        return userMapper.toResponse(getUser(id));
    }

    @Transactional(readOnly = true)
    public UserResponse findByEmail(String email) {
        String normalized = normalizeEmail(email);
        User user = userRepository.findByEmailIgnoreCase(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + normalized));
        return userMapper.toResponse(user);
    }

    public UserResponse update(Long id, UpdateUserRequest request) {
        User user = getUser(id);
        String email = normalizeEmail(request.email());
        if (!email.equals(user.getEmail()) && userRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new DuplicateEmailException(email);
        }
        user.setName(request.name().trim());
        user.setEmail(email);
        if (request.password() != null && !request.password().isBlank()) {
            user.setPassword(passwordEncoder.encode(request.password()));
        }
        UserResponse updated = userMapper.toResponse(userRepository.save(user));
        LOGGER.info("Updated user id={}", updated.id());
        return updated;
    }

    public void delete(Long id) {
        getUser(id);
        if (taskRepository.existsByUserId(id)) {
            throw new ResourceConflictException("Cannot delete user " + id + " while tasks are assigned to them");
        }
        userRepository.deleteById(id);
        LOGGER.info("Deleted user id={}", id);
    }

    private User getUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + id));
    }

    private void ensureEmailAvailable(String email) {
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateEmailException(email);
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }
}
