package com.example.taskmanagement.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

import com.example.taskmanagement.integration.AbstractMySqlIntegrationTest;
import io.qameta.allure.restassured.AllureRestAssured;
import io.restassured.RestAssured;
import io.restassured.filter.cookie.CookieFilter;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TaskManagementApiIT extends AbstractMySqlIntegrationTest {

    @LocalServerPort
    private int port;

    @BeforeEach
    void configureRestAssured() {
        RestAssured.port = port;
        RestAssured.replaceFiltersWith(new AllureRestAssured()
                .configureHttpExchange(exchange -> exchange
                        .redactHeader("Authorization")
                        .redactHeader("X-XSRF-TOKEN")
                        .redactHeader("Cookie")
                        .redactHeader("Set-Cookie")
                        .redactCookie("JSESSIONID")
                        .redactCookie("XSRF-TOKEN")));
    }

    @AfterEach
    void resetRestAssured() {
        RestAssured.reset();
    }

    @Test
    void enforcesAuthAndCrudViaRestAssured() {
        given()
                .when().get("/api/users")
                .then()
                .statusCode(401)
                .header("X-Content-Type-Options", "nosniff")
                .header("X-Frame-Options", "DENY");

        CookieFilter cookies = new CookieFilter();
        Response csrf = given().filter(cookies).when().get("/api/auth/csrf");
        String token = csrf.jsonPath().getString("token");

        int userId = given()
                .filter(cookies)
                .header("X-XSRF-TOKEN", token)
                .contentType(ContentType.JSON)
                .body("""
                        {"name":"Rest User","email":"rest-user@example.com","password":"password123"}
                        """)
                .when().post("/api/auth/register")
                .then()
                .statusCode(201)
                .body("id", notNullValue())
                .extract().path("id");

        given()
                .filter(cookies)
                .header("X-XSRF-TOKEN", token)
                .contentType(ContentType.JSON)
                .body("""
                        {"email":"rest-user@example.com","password":"password123"}
                        """)
                .when().post("/api/auth/login")
                .then()
                .statusCode(200)
                .body("email", equalTo("rest-user@example.com"));

        int taskId = given()
                .filter(cookies)
                .header("X-XSRF-TOKEN", token)
                .contentType(ContentType.JSON)
                .body("""
                        {"title":"API Test","status":"PENDING","priority":"MEDIUM","userId":%d}
                        """.formatted(userId))
                .when().post("/api/tasks")
                .then()
                .statusCode(201)
                .body("title", equalTo("API Test"))
                .extract().path("id");

        given()
                .filter(cookies)
                .when().get("/api/tasks?status=PENDING&search=API")
                .then()
                .statusCode(200)
                .body("[0].id", equalTo(taskId));
    }
}
