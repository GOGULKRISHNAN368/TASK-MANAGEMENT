package com.example.taskmanagement.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import com.example.taskmanagement.task.dto.request.CreateTaskRequest;
import com.example.taskmanagement.task.dto.request.UpdatePriorityRequest;
import com.example.taskmanagement.task.dto.request.UpdateStatusRequest;
import com.example.taskmanagement.task.dto.response.TaskResponse;
import com.example.taskmanagement.task.enums.TaskPriority;
import com.example.taskmanagement.task.enums.TaskStatus;
import com.example.taskmanagement.user.dto.request.CreateUserRequest;
import com.example.taskmanagement.user.dto.request.LoginRequest;
import com.example.taskmanagement.user.dto.response.UserResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TaskManagementIntegrationIT extends AbstractMySqlIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void runsFullLifecycleWithMysqlFlywayAndSecurity() throws Exception {
        HttpClient client = HttpClient.newBuilder()
                .cookieHandler(new CookieManager())
                .build();
        String baseUrl = "http://localhost:" + port;

        HttpResponse<String> health = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/actuator/health")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(health.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(health.body()).get("status").asText()).isEqualTo("UP");

        HttpResponse<String> csrfResp = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/auth/csrf")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(csrfResp.statusCode()).isEqualTo(200);
        JsonNode csrfJson = objectMapper.readTree(csrfResp.body());
        String csrfToken = csrfJson.get("token").asText();

        HttpResponse<String> registerResp = sendJson(client, "POST", baseUrl + "/api/auth/register", csrfToken,
                new CreateUserRequest("Integration User", "it-user@example.com", "password123"));
        assertThat(registerResp.statusCode()).isEqualTo(201);
        long userId = objectMapper.readValue(registerResp.body(), UserResponse.class).id();

        HttpResponse<String> loginResp = sendJson(client, "POST", baseUrl + "/api/auth/login", csrfToken,
                new LoginRequest("it-user@example.com", "password123"));
        assertThat(loginResp.statusCode()).isEqualTo(200);

        HttpResponse<String> taskResp = sendJson(client, "POST", baseUrl + "/api/tasks", csrfToken,
                new CreateTaskRequest("Verify IT", "With MySQL", TaskStatus.PENDING, TaskPriority.HIGH, null, userId));
        assertThat(taskResp.statusCode()).isEqualTo(201);
        long taskId = objectMapper.readValue(taskResp.body(), TaskResponse.class).id();

        HttpResponse<String> deleteUserConflict = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/users/" + userId))
                        .header("X-XSRF-TOKEN", csrfToken)
                        .DELETE()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(deleteUserConflict.statusCode()).isEqualTo(409);

        HttpResponse<String> statusPatch = sendJson(client, "PATCH", baseUrl + "/api/tasks/" + taskId + "/status",
                csrfToken, new UpdateStatusRequest(TaskStatus.COMPLETED));
        assertThat(statusPatch.statusCode()).isEqualTo(200);

        HttpResponse<String> priorityPatch = sendJson(client, "PATCH", baseUrl + "/api/tasks/" + taskId + "/priority",
                csrfToken, new UpdatePriorityRequest(TaskPriority.LOW));
        assertThat(priorityPatch.statusCode()).isEqualTo(200);

        HttpResponse<String> deleteTask = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/tasks/" + taskId))
                        .header("X-XSRF-TOKEN", csrfToken)
                        .DELETE()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(deleteTask.statusCode()).isEqualTo(204);

        HttpResponse<String> deleteUser = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/users/" + userId))
                        .header("X-XSRF-TOKEN", csrfToken)
                        .DELETE()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(deleteUser.statusCode()).isEqualTo(204);
    }

    private HttpResponse<String> sendJson(HttpClient client, String method, String url, String csrfToken, Object payload)
            throws Exception {
        String body = objectMapper.writeValueAsString(payload);
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", "application/json")
                .header("X-XSRF-TOKEN", csrfToken)
                .method(method, HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
