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

// Starts the complete Spring Boot application with a real HTTP server.
// RANDOM_PORT assigns an available port to avoid port conflicts.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)

// Inherits the MySQL Testcontainers configuration.
// Uses an isolated test database instead of the production database.
class TaskManagementIntegrationIT extends AbstractMySqlIntegrationTest {

        // Injects the actual port on which the test server is running.
        @LocalServerPort
        private int port;

        // Injects ObjectMapper to convert Java objects into JSON
        // and JSON responses into Java objects.
        @Autowired
        private ObjectMapper objectMapper;

        // Tests the complete application lifecycle, including
        // authentication, task management and database operations.
        @Test
        void runsFullLifecycleWithMysqlFlywayAndSecurity() throws Exception {

                // Creates an HTTP client to send real requests to Spring Boot.
                // CookieManager stores and sends session cookies automatically.
                // This allows the client to maintain its login session.
                HttpClient client = HttpClient.newBuilder()
                                .cookieHandler(new CookieManager())
                                .build();

                // Constructs the base URL using the randomly assigned port.
                String baseUrl = "http://localhost:" + port;

                // =====================================================
                // STEP 1: CHECK APPLICATION HEALTH
                // =====================================================

                // Sends a GET request to the Spring Boot Actuator health endpoint.
                // Verifies whether the application is running properly.
                HttpResponse<String> health = client.send(
                                HttpRequest.newBuilder(
                                                URI.create(baseUrl + "/actuator/health"))
                                                .GET()
                                                .build(),
                                HttpResponse.BodyHandlers.ofString());

                // Verifies that the HTTP request is successful.
                // Expected HTTP status: 200 OK.
                assertThat(health.statusCode()).isEqualTo(200);

                // Converts the JSON response into a JSON tree.
                // Extracts the status field and verifies that it is UP.
                assertThat(objectMapper.readTree(health.body())
                                .get("status").asText()).isEqualTo("UP");

                // =====================================================
                // STEP 2: FETCH CSRF TOKEN
                // =====================================================

                // Sends a GET request to obtain a real CSRF token
                // from the application's security endpoint.
                HttpResponse<String> csrfResp = client.send(
                                HttpRequest.newBuilder(
                                                URI.create(baseUrl + "/api/auth/csrf"))
                                                .GET()
                                                .build(),
                                HttpResponse.BodyHandlers.ofString());

                // Verifies that the CSRF token request is successful.
                assertThat(csrfResp.statusCode()).isEqualTo(200);

                // Converts the JSON response into a JsonNode object.
                JsonNode csrfJson = objectMapper.readTree(csrfResp.body());

                // Extracts the CSRF token from the JSON response.
                // This token is used in subsequent data-modifying requests.
                String csrfToken = csrfJson.get("token").asText();

                // =====================================================
                // STEP 3: REGISTER A NEW USER
                // =====================================================

                // Sends a POST request to register a new user.
                // CreateUserRequest contains the name, email and password.
                // The actual registration logic executes and stores the user
                // in the isolated MySQL test database.
                HttpResponse<String> registerResp = sendJson(
                                client,
                                "POST",
                                baseUrl + "/api/auth/register",
                                csrfToken,
                                new CreateUserRequest(
                                                "Integration User",
                                                "it-user@example.com",
                                                "password123"));

                // Verifies that the user was successfully created.
                // Expected HTTP status: 201 Created.
                assertThat(registerResp.statusCode()).isEqualTo(201);

                // Converts the registration JSON response into UserResponse.
                // Extracts the generated user ID for subsequent operations.
                long userId = objectMapper.readValue(
                                registerResp.body(),
                                UserResponse.class).id();

                // =====================================================
                // STEP 4: LOGIN THE REGISTERED USER
                // =====================================================

                // Sends a POST request with the registered email and password.
                // Tests the application's actual authentication mechanism.
                // CookieManager maintains the authenticated session.
                HttpResponse<String> loginResp = sendJson(
                                client,
                                "POST",
                                baseUrl + "/api/auth/login",
                                csrfToken,
                                new LoginRequest(
                                                "it-user@example.com",
                                                "password123"));

                // Verifies that login is successful.
                // Expected HTTP status: 200 OK.
                assertThat(loginResp.statusCode()).isEqualTo(200);

                // =====================================================
                // STEP 5: CREATE A TASK
                // =====================================================

                // Sends a POST request to create a new task.
                // Assigns the task to the previously registered user.
                // Initial status: PENDING.
                // Initial priority: HIGH.
                // Due date: null.
                HttpResponse<String> taskResp = sendJson(
                                client,
                                "POST",
                                baseUrl + "/api/tasks",
                                csrfToken,
                                new CreateTaskRequest(
                                                "Verify IT",
                                                "With MySQL",
                                                TaskStatus.PENDING,
                                                TaskPriority.HIGH,
                                                null,
                                                userId));

                // Verifies that the task was successfully created.
                // Expected HTTP status: 201 Created.
                assertThat(taskResp.statusCode()).isEqualTo(201);

                // Converts the task JSON response into TaskResponse.
                // Extracts the generated task ID for update and delete operations.
                long taskId = objectMapper.readValue(
                                taskResp.body(),
                                TaskResponse.class).id();

                // =====================================================
                // STEP 6: ATTEMPT TO DELETE A USER WITH AN ASSIGNED TASK
                // =====================================================

                // Sends a DELETE request to remove the registered user.
                // Includes the CSRF token in the request header.
                // The user still has an assigned task, so deletion
                // is expected to be rejected by the business logic.
                HttpResponse<String> deleteUserConflict = client.send(
                                HttpRequest.newBuilder(
                                                URI.create(baseUrl + "/api/users/" + userId))
                                                .header("X-XSRF-TOKEN", csrfToken)
                                                .DELETE()
                                                .build(),
                                HttpResponse.BodyHandlers.ofString());

                // Verifies that the application prevents user deletion
                // while the user has an assigned task.
                // Expected HTTP status: 409 Conflict.
                assertThat(deleteUserConflict.statusCode()).isEqualTo(409);

                // =====================================================
                // STEP 7: UPDATE TASK STATUS
                // =====================================================

                // Sends a PATCH request to update the task status.
                // Changes the status from PENDING to COMPLETED.
                HttpResponse<String> statusPatch = sendJson(
                                client,
                                "PATCH",
                                baseUrl + "/api/tasks/" + taskId + "/status",
                                csrfToken,
                                new UpdateStatusRequest(TaskStatus.COMPLETED));

                // Verifies that the status update request is successful.
                // Expected HTTP status: 200 OK.
                assertThat(statusPatch.statusCode()).isEqualTo(200);

                // =====================================================
                // STEP 8: UPDATE TASK PRIORITY
                // =====================================================

                // Sends a PATCH request to update the task priority.
                // Changes the priority from HIGH to LOW.
                HttpResponse<String> priorityPatch = sendJson(
                                client,
                                "PATCH",
                                baseUrl + "/api/tasks/" + taskId + "/priority",
                                csrfToken,
                                new UpdatePriorityRequest(TaskPriority.LOW));

                // Verifies that the priority update request is successful.
                // Expected HTTP status: 200 OK.
                assertThat(priorityPatch.statusCode()).isEqualTo(200);

                // =====================================================
                // STEP 9: DELETE THE TASK
                // =====================================================

                // Sends a DELETE request using the previously generated task ID.
                // Includes the CSRF token for security validation.
                // Removes the task associated with the registered user.
                HttpResponse<String> deleteTask = client.send(
                                HttpRequest.newBuilder(
                                                URI.create(baseUrl + "/api/tasks/" + taskId))
                                                .header("X-XSRF-TOKEN", csrfToken)
                                                .DELETE()
                                                .build(),
                                HttpResponse.BodyHandlers.ofString());

                // Verifies that the task deletion request is successful.
                // Expected HTTP status: 204 No Content.
                assertThat(deleteTask.statusCode()).isEqualTo(204);

                // =====================================================
                // STEP 10: DELETE THE USER
                // =====================================================

                // Sends a DELETE request to remove the registered user.
                // Since the associated task has already been deleted,
                // the application should now allow user deletion.
                HttpResponse<String> deleteUser = client.send(
                                HttpRequest.newBuilder(
                                                URI.create(baseUrl + "/api/users/" + userId))
                                                .header("X-XSRF-TOKEN", csrfToken)
                                                .DELETE()
                                                .build(),
                                HttpResponse.BodyHandlers.ofString());

                // Verifies that the user deletion request is successful.
                // Expected HTTP status: 204 No Content.
                assertThat(deleteUser.statusCode()).isEqualTo(204);
        }

        // =====================================================
        // REUSABLE HELPER METHOD FOR SENDING JSON REQUESTS
        // =====================================================

        // This method avoids repeating HTTP request-building code.
        // It accepts the following parameters:
        //
        // client - HTTP client used to send the request.
        // method - HTTP method such as POST, PUT or PATCH.
        // url - API endpoint URL.
        // csrfToken - Token required for CSRF security validation.
        // payload - Java object containing the request data.
        //
        // Returns the actual HTTP response received from the server.
        private HttpResponse<String> sendJson(
                        HttpClient client,
                        String method,
                        String url,
                        String csrfToken,
                        Object payload) throws Exception {

                // Converts the Java request object into a JSON string.
                String body = objectMapper.writeValueAsString(payload);

                // Builds an HTTP request using the given endpoint URL.
                HttpRequest request = HttpRequest.newBuilder(URI.create(url))

                                // Informs the server that the request body contains JSON.
                                .header("Content-Type", "application/json")

                                // Adds the CSRF token for Spring Security validation.
                                .header("X-XSRF-TOKEN", csrfToken)

                                // Specifies the HTTP method and attaches the JSON body.
                                .method(method, HttpRequest.BodyPublishers.ofString(body))

                                // Completes the HTTP request construction.
                                .build();

                // Sends the HTTP request to the running Spring Boot server.
                // Receives the response body as a String.
                // Returns the response to the calling test method.
                return client.send(
                                request,
                                HttpResponse.BodyHandlers.ofString());
        }
}