package com.example.taskmanagement.user.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import com.example.taskmanagement.config.SecurityConfig;
import com.example.taskmanagement.exception.DuplicateEmailException;
import com.example.taskmanagement.exception.GlobalExceptionHandler;
import com.example.taskmanagement.exception.ResourceNotFoundException;
import com.example.taskmanagement.user.dto.response.UserResponse;
import com.example.taskmanagement.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(UserController.class)
@Import({GlobalExceptionHandler.class, SecurityConfig.class})
@WithMockUser
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @Test
    void createsUserAndReturnsLocation() throws Exception {
        when(userService.create(any())).thenReturn(new UserResponse(1L, "Arun", "arun@example.com", null, null));
        mockMvc.perform(post("/api/users").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"Arun","email":"arun@example.com","password":"password1"}
                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/users/1"))
                .andExpect(jsonPath("$.email").value("arun@example.com"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void validatesCreateRequestBeforeCallingService() throws Exception {
        mockMvc.perform(post("/api/users").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"","email":"bad","password":"short"}
                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists());
        verify(userService, never()).create(any());
    }

    @Test
    void readsListsAndIndividualUsers() throws Exception {
        UserResponse user = new UserResponse(1L, "Arun", "arun@example.com", null, null);
        when(userService.findAll()).thenReturn(List.of(user));
        when(userService.findById(1L)).thenReturn(user);
        mockMvc.perform(get("/api/users")).andExpect(status().isOk()).andExpect(jsonPath("$[0].name").value("Arun"));
        mockMvc.perform(get("/api/users/1")).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void updatesAndDeletesUser() throws Exception {
        when(userService.update(any(), any())).thenReturn(new UserResponse(1L, "New", "new@example.com", null, null));
        mockMvc.perform(put("/api/users/1").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"New","email":"new@example.com"}
                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New"));
        mockMvc.perform(delete("/api/users/1").with(csrf())).andExpect(status().isNoContent());
    }

    @Test
    void mapsNotFoundDuplicateMalformedAndUnsupportedMethodErrors() throws Exception {
        when(userService.findById(99L)).thenThrow(new ResourceNotFoundException("User not found with ID: 99"));
        mockMvc.perform(get("/api/users/99")).andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
        when(userService.create(any())).thenThrow(new DuplicateEmailException("a@example.com"));
        mockMvc.perform(post("/api/users").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"A","email":"a@example.com","password":"password1"}
                """))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/users").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("not-json"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/users").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isMethodNotAllowed());
    }
}
