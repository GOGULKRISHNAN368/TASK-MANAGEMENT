package com.example.taskmanagement.user.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import com.example.taskmanagement.config.SecurityConfig;
import com.example.taskmanagement.exception.GlobalExceptionHandler;
import com.example.taskmanagement.user.dto.response.UserResponse;
import com.example.taskmanagement.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AuthController.class)
@Import({GlobalExceptionHandler.class, SecurityConfig.class})
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthenticationManager authenticationManager;

    @MockitoBean
    private UserService userService;

    @Test
    void returnsCsrfTokenWithoutAuth() throws Exception {
        mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void registersNewUserWithoutAuth() throws Exception {
        UserResponse created = new UserResponse(1L, "Arun", "arun@example.com", null, null);
        when(userService.create(any())).thenReturn(created);

        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Arun","email":"arun@example.com","password":"password1"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/users/1"))
                .andExpect(jsonPath("$.email").value("arun@example.com"));
    }

    @Test
    void logsInWithValidCredentialsAndRejectsInvalidCredentials() throws Exception {
        UserResponse user = new UserResponse(1L, "Arun", "arun@example.com", null, null);
        Authentication auth = new UsernamePasswordAuthenticationToken("arun@example.com", "password1");
        when(authenticationManager.authenticate(any())).thenReturn(auth);
        when(userService.findByEmail("arun@example.com")).thenReturn(user);

        mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"ARUN@EXAMPLE.COM","password":"password1"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value("arun@example.com"));

        verify(userService).findByEmail("arun@example.com");

        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"arun@example.com","password":"wrong"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    @WithMockUser(username = "arun@example.com")
    void returnsCurrentUserWhenAuthenticated() throws Exception {
        when(userService.findByEmail("arun@example.com"))
                .thenReturn(new UserResponse(1L, "Arun", "arun@example.com", null, null));

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Arun"));
    }

    @Test
    @WithMockUser(username = "ops-lead@company.com", roles = "ADMIN")
    void logsInAndReturnsCurrentUserForConfiguredAdmin() throws Exception {
        Authentication adminAuth = new UsernamePasswordAuthenticationToken(
                "ops-lead@company.com",
                "unused",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        when(authenticationManager.authenticate(any())).thenReturn(adminAuth);

        mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"ops-lead@company.com","password":"Strong!Admin#Pass987"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(0))
                .andExpect(jsonPath("$.name").value("Administrator"))
                .andExpect(jsonPath("$.email").value("ops-lead@company.com"));

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(0))
                .andExpect(jsonPath("$.name").value("Administrator"))
                .andExpect(jsonPath("$.email").value("ops-lead@company.com"));
    }

    @Test
    void rejectsCurrentUserWhenUnauthenticated() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }
}
