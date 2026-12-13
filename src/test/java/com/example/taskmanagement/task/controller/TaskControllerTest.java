package com.example.taskmanagement.task.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import com.example.taskmanagement.config.SecurityConfig;
import com.example.taskmanagement.exception.GlobalExceptionHandler;
import com.example.taskmanagement.exception.ResourceNotFoundException;
import com.example.taskmanagement.task.dto.response.TaskResponse;
import com.example.taskmanagement.task.enums.TaskPriority;
import com.example.taskmanagement.task.enums.TaskStatus;
import com.example.taskmanagement.task.service.TaskService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TaskController.class)
@Import({GlobalExceptionHandler.class, SecurityConfig.class})
@WithMockUser
class TaskControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TaskService taskService;

    private TaskResponse response() {
        return new TaskResponse(1L, "Test", "desc", TaskStatus.PENDING, TaskPriority.HIGH, null, 1L, "Arun", null, null);
    }

    @Test
    void createsAndListsTasksWithFilters() throws Exception {
        when(taskService.create(any())).thenReturn(response());
        when(taskService.findAll(any(), any(), any(), any(), any())).thenReturn(List.of(response()));
        mockMvc.perform(post("/api/tasks").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"Test","description":"desc","status":"PENDING","priority":"HIGH","userId":1}
                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userName").value("Arun"));
        mockMvc.perform(get("/api/tasks?status=PENDING&priority=HIGH&userId=1&dueDate=2026-12-20&search=test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Test"));
    }

    @Test
    void rejectsInvalidTaskInput() throws Exception {
        mockMvc.perform(post("/api/tasks").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"","status":"INVALID","priority":"HIGH","userId":0}
                """))
                .andExpect(status().isBadRequest());
        verify(taskService, never()).create(any());
        mockMvc.perform(get("/api/tasks?status=INVALID")).andExpect(status().isBadRequest());
    }

    @Test
    void updatesPatchesReadsAndDeletesTask() throws Exception {
        when(taskService.findById(1L)).thenReturn(response());
        when(taskService.update(any(), any())).thenReturn(response());
        when(taskService.updateStatus(any(), any())).thenReturn(response());
        when(taskService.updatePriority(any(), any())).thenReturn(response());
        mockMvc.perform(get("/api/tasks/1")).andExpect(status().isOk());
        mockMvc.perform(put("/api/tasks/1").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"Updated","status":"IN_PROGRESS","priority":"LOW","userId":1}
                """))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/tasks/1/status").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/tasks/1/priority").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"priority\":\"HIGH\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/tasks/1").with(csrf())).andExpect(status().isNoContent());
    }

    @Test
    void mapsNotFoundAndMalformedErrors() throws Exception {
        when(taskService.findById(9L)).thenThrow(new ResourceNotFoundException("Task not found with ID: 9"));
        mockMvc.perform(get("/api/tasks/9"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Task not found with ID: 9"));
        mockMvc.perform(patch("/api/tasks/1/status").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":null}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/tasks/1/priority").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"priority\":\"UNKNOWN\"}"))
                .andExpect(status().isBadRequest());
        verify(taskService, never()).updatePriority(any(), any());
    }
}
